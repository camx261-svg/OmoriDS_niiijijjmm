package com.omorids

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import `in`.dragonbra.javasteam.depotdownloader.DepotDownloader
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

/**
 * The launcher (top screen): first-time setup (copy your OMORI folder, or download it with
 * Steam), PLAY, Steam sign-in + achievements, mods and app updates.
 * Page: assets/ds/launcher/. The bottom screen shows the OMORI logo meanwhile.
 */
class LauncherActivity : Activity() {

    private var web: WebView? = null
    private lateinit var pad: Pad
    @Volatile private var preparingMods = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        GameSession.refresh(this)
        Steam.start(this)

        // Never inspectable in release builds (the sign-in form lives in this page).
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        val wv = WebView(this)
        web = wv
        pad = Pad { js -> wv.evaluateJavascript(js, null) }
        wv.setBackgroundColor(Color.BLACK)
        wv.defaultFocusHighlightEnabled = false
        wv.overScrollMode = android.view.View.OVER_SCROLL_NEVER
        @Suppress("DEPRECATION") window.statusBarColor = Color.BLACK
        @Suppress("DEPRECATION") window.navigationBarColor = Color.BLACK
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false   // menu sounds
            cacheMode = WebSettings.LOAD_NO_CACHE
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(false)
        }
        wv.addJavascriptInterface(Bridge(), "__dsLauncher")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                GameSession.server(this@LauncherActivity).handle(request)
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                if (BuildConfig.DEBUG) Log.i(TAG, "${m.message()} (${m.sourceId()?.substringAfterLast('/')}:${m.lineNumber()})")
                return true
            }
        }
        setContentView(wv)
        hideSystemBars()
        wv.loadUrl("https://${GameServer.HOST}/__ds/launcher/index.html")
        wv.postDelayed({ BottomScreen.open(this) }, 800)
    }

    override fun onResume() {
        super.onResume()
        web?.onResume()
        Steam.listener = { evt -> js("window.onNative&&onNative($evt)") }
        Updater.listener = { js("window.onNative&&onNative({type:'refresh'})") }
        GameSession.refresh(this)
        Steam.ensureKey(this)
        Steam.reconnect()
        Updater.onResume(this)
        Updater.check(this)
        web?.evaluateJavascript("window.refresh&&refresh()", null)
    }

    override fun onPause() {
        super.onPause()
        Steam.listener = null
        Updater.listener = null
        web?.onPause()
    }

    override fun onDestroy() {
        web?.destroy()
        web = null
        super.onDestroy()
    }

    private fun js(code: String) = runOnUiThread { web?.evaluateJavascript(code, null) }

    private fun hideSystemBars() {
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars() else pad.reset()
    }

    // Controller drives the page (it reads window.__dsPad like the game does). Keyboard keys
    // (e.g. typing the key) still go to the page normally.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val isPadKey = KeyEvent.isGamepadButton(event.keyCode) || event.keyCode in DPAD_KEYS ||
            (event.keyCode == KeyEvent.KEYCODE_BACK)
        if (isPadKey && pad.onKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (pad.onMotion(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    // ------------------------------------------------------------------ status for the page

    private fun status(): String {
        val hasGame = GameSession.hasGame(this)
        val keyOk = hasGame && GameSession.keyWorks(this)
        return JSONObject()
            .put("game", hasGame)
            .put("keyWorks", keyOk)
            .put("partialDownload", GameSession.downloadIncomplete(this))
            .put("imageKey", if (keyOk) GameSession.imageKey(this) ?: JSONObject.NULL else JSONObject.NULL)
            .put("mods", if (hasGame) modsJson() else JSONArray())
            .put("importing", GameSession.importing)
            .put("storage", JSONObject()
                .put("mode", GameSession.storageMode(this))
                .put("access", GameSession.hasFolderAccess(this))
                .put("public", GameSession.inPublic(this))
                .put("where", GameSession.gameDirLabel(this))
                .put("canMove", !GameSession.inPublic(this) && GameSession.privateGameExists(this)))
            .put("online", Net.online(this))
            .put("steam", Steam.snapshot())
            .put("update", Updater.snapshot())
            .put("version", BuildConfig.VERSION_NAME)
            .toString()
    }

    private fun modsFile() = File(GameSession.gameDir(this), "www/save/mods.json")

    private fun modsJson(): JSONArray {
        val out = JSONArray()
        val dir = File(GameSession.gameDir(this), "www/mods")
        val enabled = runCatching { JSONObject(modsFile().readText()) }.getOrNull() ?: JSONObject()
        dir.listFiles()?.sortedBy { it.name.lowercase() }?.forEach { m ->
            val manifest = runCatching { JSONObject(File(m, "mod.json").readText()) }.getOrNull() ?: return@forEach
            val id = manifest.optString("id", m.name)
            if (id == "oneloader") return@forEach
            out.put(JSONObject()
                .put("id", id)
                .put("name", manifest.optString("name", id))
                .put("enabled", enabled.optBoolean(id, true)))
        }
        return out
    }

    // ------------------------------------------------------------------ copying the game in

    private fun pickFolder() {
        if (GameSession.importing) return
        if (Steam.busyDownloading) {
            js("window.onImport&&onImport({state:'error',message:'Wait for the Steam download to finish first.'})")
            return
        }
        runOnUiThread {
            runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_FOLDER) }
                .onFailure { js("window.onImport&&onImport({state:'error',message:'No folder picker on this device.'})") }
        }
    }

    @Deprecated("Activity result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == REQ_FOLDER && resultCode == RESULT_OK && uri != null) importFrom(uri)
    }

    private class Doc(val id: String, val name: String, val isDir: Boolean, val size: Long = 0)

    private fun children(tree: Uri, parentId: String): List<Doc> {
        val out = ArrayList<Doc>()
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        contentResolver.query(uri, arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val dir = c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR
                out.add(Doc(c.getString(0), c.getString(1), dir, if (dir || c.isNull(3)) 0L else c.getLong(3)))
            }
        }
        return out
    }

    /**
     * Copies the www folder from the picked OMORI folder (or a picked www folder) into the app.
     * Existing saves on the device are backed up first, never silently lost.
     */
    private fun importFrom(tree: Uri) {
        if (GameSession.importing || Steam.busyDownloading) return
        GameSession.importing = true
        thread(name = "omori-import") {
            fun report(o: JSONObject) = js("window.onImport&&onImport($o)")
            try {
                val rootId = DocumentsContract.getTreeDocumentId(tree)
                val top = children(tree, rootId)
                val www = top.firstOrNull { it.isDir && it.name.equals("www", true) }
                    ?: if (top.any { it.isDir && it.name.equals("data", true) } && top.any { it.isDir && it.name.equals("js", true) })
                        Doc(rootId, "www", true) else null
                if (www == null) {
                    report(JSONObject().put("state", "error").put("message", "That doesn't look like the OMORI folder. Pick the folder that has OMORI.exe and www in it."))
                    return@thread
                }

                // Count files first so we can show progress.
                report(JSONObject().put("state", "counting"))
                val files = ArrayList<Pair<Doc, String>>()   // doc, relative path under www
                fun walk(dir: Doc, rel: String) {
                    for (c in children(tree, dir.id)) {
                        val path = if (rel.isEmpty()) c.name else "$rel/${c.name}"
                        if (c.isDir) walk(c, path) else files.add(c to path)
                    }
                }
                walk(www, "")
                if (files.none { it.second.equals("data/System.KEL", true) }) {
                    report(JSONObject().put("state", "error").put("message", "No data/System.KEL in that folder. Is it the Steam version of OMORI?"))
                    return@thread
                }

                val gameDir = GameSession.gameDir(this)
                val staging = File(gameDir, "www.importing")
                staging.deleteRecursively()

                // Room for the whole copy (the old copy is only removed after this one is complete).
                val needed = files.sumOf { it.first.size } + 200L * 1024 * 1024
                val free = Disk.free(gameDir)
                if (free < needed) {
                    report(JSONObject().put("state", "error").put("message",
                        "Not enough space. Copying OMORI needs ${Disk.gb(needed)} free and this device has ${Disk.gb(free)}. Free up some space and try again."))
                    return@thread
                }
                var done = 0
                var bytes = 0L
                for ((doc, rel) in files) {
                    val out = File(staging, rel)
                    out.parentFile?.mkdirs()
                    contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, doc.id))?.use { input ->
                        out.outputStream().use { bytes += input.copyTo(it) }
                    }
                    done++
                    if (done % 40 == 0 || done == files.size) {
                        report(JSONObject().put("state", "copying").put("done", done).put("total", files.size).put("mb", bytes / 1_048_576))
                    }
                }

                // Swap in the new copy; keep device saves (backed up) if the copy brought none.
                val current = File(gameDir, "www")
                val oldSaves = File(current, "save")
                if (oldSaves.listFiles()?.any { it.name.endsWith(".rpgsave") } == true) {
                    oldSaves.copyRecursively(File(gameDir, "save-backup-${System.currentTimeMillis()}"), overwrite = true)
                    val newSaves = File(staging, "save")
                    if (newSaves.listFiles()?.any { it.name.endsWith(".rpgsave") } != true) {
                        oldSaves.copyRecursively(newSaves, overwrite = true)
                    }
                }
                current.deleteRecursively()
                if (!staging.renameTo(current)) throw IllegalStateException("Couldn't move the copied files into place.")
                // These files didn't come from a Steam download: make a later Steam update re-check every file.
                File(gameDir, "${DepotDownloader.CONFIG_DIR}/depot.config").delete()
                GameSession.setDownloading(this, false)
                GameSession.refresh(this)
                report(JSONObject().put("state", "done").put("total", files.size).put("mb", bytes / 1_048_576))
                Steam.ensureKey(this, force = true)
            } catch (e: Exception) {
                Log.w(TAG, "import failed: ${e.javaClass.simpleName}")
                File(GameSession.gameDir(this), "www.importing").deleteRecursively()
                val msg = if (Disk.free(GameSession.gameDir(this)) < 64L * 1024 * 1024)
                    "The device ran out of space while copying. Free up some space and try again."
                    else "The copy failed (${e.message ?: e.javaClass.simpleName}). Try again."
                report(JSONObject().put("state", "error").put("message", msg))
            } finally {
                GameSession.importing = false
            }
        }
    }

    // ------------------------------------------------------------------ visible game folder

    private fun askFolderAccess() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            runCatching {
                startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")))
            }.onFailure {
                runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            }
        } else {
            requestPermissions(arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 43)
        }
    }

    @Deprecated("Activity result")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        GameSession.refresh(this)
        js("window.refresh&&refresh()")
    }

    /** Moves a game from the app's hidden folder to Internal storage/OmoriDS (saves included). */
    private fun moveGameToPublic() {
        if (GameSession.importing || Steam.busyDownloading) return
        if (!GameSession.hasFolderAccess(this)) { GameSession.setStorageMode(this, "public"); askFolderAccess(); return }
        val from = File(GameSession.privateDir(this), "OMORI")
        val to = File(GameSession.publicDir(), "OMORI")
        if (!from.isDirectory) return
        GameSession.importing = true
        thread(name = "omori-move") {
            fun report(o: JSONObject) = js("window.onImport&&onImport($o)")
            try {
                if (to.exists() && File(to, "www/data/System.KEL").isFile)
                    throw IllegalStateException("There's already an OMORI in Internal storage/OmoriDS. Remove it first.")
                val files = from.walkTopDown().filter { it.isFile }.toList()
                val total = files.sumOf { it.length() }
                if (Disk.free(GameSession.publicDir()) < total + 100L * 1024 * 1024 && !from.renameTo(to)) {
                    throw IllegalStateException("Not enough space to move the game (needs ${Disk.gb(total)}).")
                }
                if (!to.exists() || !File(to, "www/data/System.KEL").isFile) {
                    // Copy, then remove the old copy (moving between these folders can't just rename).
                    var done = 0
                    var bytes = 0L
                    for (f in files) {
                        val out = File(to, f.relativeTo(from).path)
                        out.parentFile?.mkdirs()
                        f.inputStream().use { i -> out.outputStream().use { o -> bytes += i.copyTo(o) } }
                        done++
                        if (done % 40 == 0 || done == files.size) report(JSONObject().put("state", "copying")
                            .put("done", done).put("total", files.size).put("mb", bytes / 1_048_576))
                    }
                    from.deleteRecursively()
                }
                GameSession.setStorageMode(this, "public")
                GameSession.refresh(this)
                report(JSONObject().put("state", "done").put("total", files.size).put("mb", total / 1_048_576)
                    .put("message", "Moved to Internal storage/OmoriDS/OMORI."))
            } catch (e: Exception) {
                Log.w(TAG, "move failed: ${e.javaClass.simpleName}")
                report(JSONObject().put("state", "error").put("message", e.message ?: "Couldn't move the game."))
            } finally {
                GameSession.importing = false
            }
        }
    }

    // ------------------------------------------------------------------ page bridge

    private inner class Bridge {
        @JavascriptInterface fun status(): String = this@LauncherActivity.status()

        @JavascriptInterface fun play() {
            val a = this@LauncherActivity
            if (!GameSession.hasGame(a) || !GameSession.keyWorks(a) || preparingMods) return
            preparingMods = true
            // Mods with text/images/data: prepare their files first (slow only the first time).
            val toast = runCatching { android.widget.Toast.makeText(a, "Preparing mods...", android.widget.Toast.LENGTH_LONG) }.getOrNull()
            Thread {
                val slow = Thread { Thread.sleep(400); if (preparingMods) runOnUiThread { toast?.show() } }.apply { start() }
                runCatching { ModOverlay.ensure(a) }.onFailure { Log.w(TAG, "mods: ${it.javaClass.simpleName}: ${it.message}") }
                preparingMods = false
                slow.interrupt()
                runOnUiThread {
                    toast?.cancel()
                    GameSession.refresh(a)
                    if (!a.isFinishing) startActivity(Intent(a, GameActivity::class.java))
                }
            }.start()
        }

        @JavascriptInterface fun pickFolder() = this@LauncherActivity.pickFolder()

        /** Look the game's key up from Steam again (first setup / after an error). */
        @JavascriptInterface fun retryKey() = Steam.ensureKey(this@LauncherActivity, force = true)

        // Steam sign-in. The password goes straight to Steam; it is never stored or logged.
        @JavascriptInterface fun steamQr() = Steam.startQrLogin()
        @JavascriptInterface fun steamLogin(user: String, password: String) = Steam.startPasswordLogin(user, password)
        @JavascriptInterface fun steamGuard(code: String) = Steam.submitGuardCode(code)
        @JavascriptInterface fun steamCancel() = Steam.cancelLogin()
        @JavascriptInterface fun steamSignOut() = Steam.signOut()
        @JavascriptInterface fun steamSync() = Steam.requestAchievementSync()
        @JavascriptInterface fun achievements(): String = Steam.achievementsJson(this@LauncherActivity)
        @JavascriptInterface fun steamReconnect() = Steam.reconnect()

        // Download from Steam.
        @JavascriptInterface fun downloadPrepare() = Steam.prepareDownload()
        @JavascriptInterface fun downloadStart() {
            // Android 13+: the download's progress notification only shows with this permission.
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                runOnUiThread { requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 42) }
            }
            Steam.startDownload()
        }
        @JavascriptInterface fun downloadCancel() = Steam.cancelDownload()

        // App updates.
        @JavascriptInterface fun updateCheck() = Updater.check(this@LauncherActivity, manual = true)
        @JavascriptInterface fun updateInstall() = runOnUiThread { Updater.install(this@LauncherActivity) }

        @JavascriptInterface fun setMod(id: String, on: Boolean) {
            val f = modsFile()
            val o = runCatching { JSONObject(f.readText()) }.getOrNull() ?: JSONObject().put("oneloader", true)
            o.put(id, on)
            f.parentFile?.mkdirs()
            f.writeText(o.toString(2))
        }

        /** After the game was just copied in / downloaded: reload both screens so they load its art. */
        @JavascriptInterface fun reloadScreens() = runOnUiThread {
            GameSession.refresh(this@LauncherActivity)
            CompanionBus.companion?.reload()
            web?.reload()
        }

        @JavascriptInterface fun reportBug() = BugReport.open(this@LauncherActivity)

        // Where the game lives: "public" = Internal storage/OmoriDS (asks for folder access), "private" = hidden.
        @JavascriptInterface fun chooseStorage(mode: String) = runOnUiThread {
            GameSession.setStorageMode(this@LauncherActivity, if (mode == "public") "public" else "private")
            if (mode == "public" && !GameSession.hasFolderAccess(this@LauncherActivity)) askFolderAccess()
            GameSession.refresh(this@LauncherActivity)
            js("window.refresh&&refresh()")
        }
        @JavascriptInterface fun moveToPublic() = this@LauncherActivity.moveGameToPublic()

        @JavascriptInterface fun exit() = runOnUiThread {
            BottomScreen.close()
            finishAndRemoveTask()
        }
    }

    companion object {
        const val TAG = "OmoriLauncher"
        private const val REQ_FOLDER = 41
        private val DPAD_KEYS = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER)
    }
}
