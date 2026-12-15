package com.omorids

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.webkit.JavascriptInterface
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Base64

/**
 * Synchronous native calls behind the JS `fs` shim (window.__dsNative).
 * Runs on WebView's JavaBridge thread. Failures return null/false and the JS side
 * turns them into Node-style errors (ENOENT etc).
 */
class NodeBridge(private val activity: Activity, private val fs: GameFs) {

    private fun file(p: String): File? = fs.resolve(p)
    /** Reads see files prepared from enabled mods; writes always go to the real game folder. */
    private fun readFile(p: String): File? = fs.resolveRead(p)

    @JavascriptInterface
    fun exists(p: String): Boolean = readFile(p)?.exists() == true

    @JavascriptInterface
    fun readB64(p: String): String? = try {
        readFile(p)?.takeIf { it.isFile }?.let { Base64.getEncoder().encodeToString(it.readBytes()) }
    } catch (e: Exception) { err("readB64", p, e); null }

    @JavascriptInterface
    fun readText(p: String): String? = try {
        readFile(p)?.takeIf { it.isFile }?.readText(Charsets.UTF_8)
    } catch (e: Exception) { err("readText", p, e); null }

    @JavascriptInterface
    fun stat(p: String): String? {
        val f = readFile(p)?.takeIf { it.exists() } ?: return null
        return JSONObject()
            .put("file", f.isFile)
            .put("dir", f.isDirectory)
            .put("size", if (f.isFile) f.length() else 0L)
            .put("mtime", f.lastModified())
            .toString()
    }

    @JavascriptInterface
    fun readdir(p: String): String? {
        val names = file(p)?.takeIf { it.isDirectory }?.list() ?: return null
        val extra = fs.overlayNames(p).filter { n -> names.none { it.equals(n, true) } }
        return JSONArray((names.toList() + extra).sorted()).toString()
    }

    @JavascriptInterface
    fun writeB64(p: String, b64: String): Boolean = write(p) { it.writeBytes(Base64.getDecoder().decode(b64)) }

    @JavascriptInterface
    fun writeText(p: String, text: String): Boolean = write(p) { it.writeText(text, Charsets.UTF_8) }

    @JavascriptInterface
    fun appendText(p: String, text: String): Boolean = write(p) { it.appendText(text, Charsets.UTF_8) }

    private inline fun write(p: String, body: (File) -> Unit): Boolean = try {
        val f = file(p)
        if (f == null || f.parentFile?.isDirectory != true) false
        else {
            val existed = f.exists()
            try {
                body(f)
            } catch (e: java.io.IOException) {
                // A file we can't overwrite (e.g. copied in by another user, like adb) can
                // still be replaced if its folder is writable: delete it and write it again.
                if (!existed || !f.delete()) throw e
                body(f)
            }
            if (!existed) fs.invalidate(f.parentFile)
            true
        }
    } catch (e: Exception) { err("write", p, e); false }

    @JavascriptInterface
    fun mkdir(p: String, recursive: Boolean): Boolean {
        val f = file(p) ?: return false
        if (f.isDirectory) return recursive
        val ok = if (recursive) f.mkdirs() else f.mkdir()
        if (ok) { var d: File? = f; while (d != null && d != fs.root) { fs.invalidate(d.parentFile); d = d.parentFile } }
        return ok
    }

    @JavascriptInterface
    fun unlink(p: String): Boolean {
        val f = file(p)?.takeIf { it.isFile } ?: return false
        return f.delete().also { if (it) fs.invalidate(f.parentFile) }
    }

    @JavascriptInterface
    fun rmdir(p: String): Boolean {
        val f = file(p)?.takeIf { it.isDirectory } ?: return false
        return f.delete().also { if (it) fs.invalidate(f.parentFile) }
    }

    @JavascriptInterface
    fun rename(from: String, to: String): Boolean {
        val a = file(from)?.takeIf { it.exists() } ?: return false
        val b = file(to) ?: return false
        if (b.isFile) b.delete()
        return a.renameTo(b).also { if (it) { fs.invalidate(a.parentFile); fs.invalidate(b.parentFile) } }
    }

    @JavascriptInterface
    fun log(msg: String) { if (BuildConfig.DEBUG) Log.i(TAG, msg); if (msg.startsWith("[mods]")) DsLog.write(msg) }

    /** The game unlocked a Steam achievement (already saved locally by nwshim.js): sync it if
     *  signed in, and return what the pop-up should show ("" = no pop-up, Steam already had it). */
    @JavascriptInterface
    fun achievementUnlocked(name: String): String {
        Steam.achievementUnlocked()
        return Steam.achievementPopup(activity, name) ?: ""
    }

    /** Game -> bottom screen: live state snapshot (companion-game.js). */
    @JavascriptInterface
    fun companionState(json: String) = CompanionBus.publishState(json)

    /** Game -> bottom screen: battle menus (fast feed, sent on change). */
    @JavascriptInterface
    fun companionBattle(json: String) = CompanionBus.publishBattle(json)

    /** Game -> bottom screen: player position for the map (fast feed). */
    @JavascriptInterface
    fun companionPos(json: String) = CompanionBus.publishPos(json)

    /** Game -> bottom screen: picture of the current room (sent once per room). */
    @JavascriptInterface
    fun companionMap(json: String) = CompanionBus.publishMap(json)

    /** Game -> bottom screen: result of an action the companion asked for. */
    @JavascriptInterface
    fun companionResult(json: String) = CompanionBus.sendResult(json)

    @JavascriptInterface
    fun quit() { activity.runOnUiThread { activity.finishAndRemoveTask() } }

    @JavascriptInterface
    fun openUrl(url: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        activity.runOnUiThread {
            runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }

    private fun err(op: String, p: String, e: Exception) { Log.w(TAG, "$op $p failed", e); DsLog.write("FS    $op $p failed: ${e.javaClass.simpleName}: ${e.message}") }

    companion object { const val TAG = "OmoriFs" }
}
