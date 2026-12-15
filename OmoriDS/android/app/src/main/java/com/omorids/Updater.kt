package com.omorids

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * In-app updates from GitHub Releases (like the Skyrim app): checks the latest release of
 * [REPO], downloads its .apk, makes sure it's really OmoriDS signed with the same key as the
 * installed app, then hands it to Android's installer (the user confirms).
 */
object Updater {
    const val REPO = "Plus-Cloud/OmoriDS"
    private const val TAG = "OmoriUpdater"
    private const val CHECK_EVERY_MS = 6 * 60 * 60 * 1000L

    enum class State { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, NEEDS_PERMISSION, INSTALLING, FAILED }

    class Release(val version: String, val notes: String, val apkUrl: String, val apkSize: Long, val page: String)

    @Volatile var state = State.IDLE; private set
    @Volatile var release: Release? = null; private set
    @Volatile private var message = ""
    @Volatile private var progress = 0f
    @Volatile private var lastCheck = 0L
    private var job: Job? = null
    @Volatile var listener: (() -> Unit)? = null

    private fun changed() { listener?.invoke() }

    fun snapshot(): JSONObject = JSONObject()
        .put("state", state.name.lowercase())
        .put("version", release?.version ?: JSONObject.NULL)
        .put("notes", release?.notes ?: "")
        .put("message", message)
        .put("progress", progress.toDouble())
        .put("current", BuildConfig.VERSION_NAME)

    /** Quiet check (at most every few hours) unless [manual]. */
    fun check(ctx: Context, manual: Boolean = false) {
        if (state == State.CHECKING || state == State.DOWNLOADING || state == State.INSTALLING) return
        if (!manual && System.currentTimeMillis() - lastCheck < CHECK_EVERY_MS) return
        if (!Net.online(ctx)) {
            if (manual) { state = State.FAILED; message = "No internet connection."; changed() }
            return
        }
        val prev = state
        state = State.CHECKING
        message = ""
        if (manual) changed()
        job = Steam.scope.launch {
            try {
                val r = fetchLatest()
                lastCheck = System.currentTimeMillis()
                if (r != null && newer(r.version, BuildConfig.VERSION_NAME)) {
                    release = r
                    state = State.AVAILABLE
                } else {
                    state = State.UP_TO_DATE
                }
            } catch (e: Exception) {
                Log.w(TAG, "update check failed: ${e.javaClass.simpleName}")
                state = if (manual) State.FAILED else prev.takeIf { it == State.AVAILABLE } ?: State.IDLE
                message = "Couldn't check for updates."
            }
            changed()
        }
    }

    private fun fetchLatest(): Release? {
        val conn = (URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "OmoriDS-Updater")
        }
        try {
            if (conn.responseCode == 404) return null       // no releases yet
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            val o = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null
            val assets = o.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val url = a.optString("browser_download_url")
                if (a.optString("name").endsWith(".apk", true) && url.startsWith("https://github.com/")) {
                    return Release(
                        version = o.optString("tag_name").removePrefix("v").removePrefix("V"),
                        notes = o.optString("body").take(2000),
                        apkUrl = url,
                        apkSize = a.optLong("size"),
                        page = o.optString("html_url"),
                    )
                }
            }
            return null
        } finally {
            conn.disconnect()
        }
    }

    /** "1.2.10" > "1.2.9"; anything after a '-' (like "-beta") is ignored. */
    fun newer(remote: String, local: String): Boolean {
        fun parts(v: String) = v.substringBefore('-').split('.').map { it.trim().toIntOrNull() ?: 0 }
        val a = parts(remote); val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun apkFile(ctx: Context) = File(File(ctx.cacheDir, "update").apply { mkdirs() }, "OmoriDS-update.apk")

    /** Downloads and installs the available update (asks for "install unknown apps" first if needed). */
    fun install(activity: Activity) {
        val r = release ?: return
        if (state == State.DOWNLOADING || state == State.INSTALLING) return
        if (!activity.packageManager.canRequestPackageInstalls()) {
            state = State.NEEDS_PERMISSION
            message = "Allow OmoriDS to install updates, then come back."
            changed()
            runCatching {
                activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")))
            }
            return
        }
        val ctx = activity.applicationContext
        state = State.DOWNLOADING
        progress = 0f
        message = ""
        changed()
        job = Steam.scope.launch {
            try {
                val apk = apkFile(ctx)
                download(r, apk)
                checkApk(ctx, apk)
                state = State.INSTALLING
                changed()
                startInstall(ctx, apk)
            } catch (e: CancellationException) {
                state = State.AVAILABLE
            } catch (e: Exception) {
                Log.w(TAG, "update failed: ${e.javaClass.simpleName}: ${e.message}")
                state = State.FAILED
                message = e.message?.takeIf { e is UpdateError } ?: "The update didn't download. Try again."
            }
            changed()
        }
    }

    /** Back from the "install unknown apps" screen. */
    fun onResume(activity: Activity) {
        if (state == State.NEEDS_PERMISSION && activity.packageManager.canRequestPackageInstalls()) {
            state = State.AVAILABLE
            install(activity)
        }
    }

    private class UpdateError(msg: String) : Exception(msg)

    private fun download(r: Release, out: File) {
        var url = URL(r.apkUrl)
        var conn: HttpURLConnection
        var redirects = 0
        while (true) {
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "OmoriDS-Updater")
            }
            val code = conn.responseCode
            if (code in 300..399 && redirects++ < 5) {
                val next = URL(url, conn.getHeaderField("Location"))
                conn.disconnect()
                if (next.protocol != "https") throw UpdateError("Update download was redirected somewhere unsafe.")
                url = next
                continue
            }
            if (code != 200) { conn.disconnect(); throw IllegalStateException("HTTP $code") }
            break
        }
        try {
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: r.apkSize
            val tmp = File(out.parentFile, out.name + ".part")
            conn.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) { progress = done.toFloat() / total; changed() }
                    }
                }
            }
            out.delete()
            if (!tmp.renameTo(out)) throw IllegalStateException("rename failed")
        } finally {
            conn.disconnect()
        }
    }

    /** It must be OmoriDS, newer, and signed with the same key as this install. */
    private fun checkApk(ctx: Context, apk: File) {
        val pm = ctx.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        @Suppress("DEPRECATION")
        val newInfo = pm.getPackageArchiveInfo(apk.path, flags)
            ?: throw UpdateError("The update file is damaged. Try again.")
        if (newInfo.packageName != ctx.packageName) throw UpdateError("That download isn't OmoriDS. Not installing it.")
        @Suppress("DEPRECATION")
        val cur = pm.getPackageInfo(ctx.packageName, flags)
        if (newInfo.longVersionCode <= cur.longVersionCode) throw UpdateError("That update isn't newer than this version.")
        val newSigs = newInfo.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        val curSigs = cur.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        if (newSigs.isEmpty() || newSigs != curSigs) throw UpdateError("The update isn't signed by OmoriDS. Not installing it.")
    }

    private fun startInstall(ctx: Context, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { s ->
            apk.inputStream().use { input ->
                s.openWrite("OmoriDS.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    s.fsync(out)
                }
            }
            val pi = PendingIntent.getBroadcast(ctx, id,
                Intent(ctx, InstallReceiver::class.java).setPackage(ctx.packageName),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            s.commit(pi.intentSender)
        }
    }

    internal fun installResult(ctx: Context, status: Int, msg: String?) {
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> { state = State.IDLE; apkFile(ctx).delete() }
            PackageInstaller.STATUS_FAILURE_ABORTED -> { state = State.AVAILABLE; message = "" }
            PackageInstaller.STATUS_PENDING_USER_ACTION -> return
            else -> { state = State.FAILED; message = "Android didn't install the update" + (msg?.let { ": $it" } ?: ".") }
        }
        changed()
    }
}

/** Gets PackageInstaller's answer: asks the user to confirm, or reports the result. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            if (confirm != null) runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        Updater.installResult(context, status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
    }
}

/** "REPORT A BUG": opens a new GitHub issue with a short template and the app/device versions
 *  (nothing personal: no Steam account, no saves). */
object BugReport {
    fun open(activity: Activity) {
        val body = """
            **What happened?**


            **What did you expect to happen?**


            **How can we make it happen again?** (steps, where in the game)


            ---
            OmoriDS ${BuildConfig.VERSION_NAME} · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE}
        """.trimIndent()
        val url = "https://github.com/${Updater.REPO}/issues/new?body=" + Uri.encode(body)
        activity.runOnUiThread {
            runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
