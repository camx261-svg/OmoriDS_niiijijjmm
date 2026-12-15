package com.omorids

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.view.Display
import org.json.JSONObject
import java.io.File
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Where the game lives on the device, its key, and the server both screens load from.
 * Shared by the launcher, the game and the bottom screen (one process).
 *
 *   <app files>/OMORI/www/...      the user's game (copied in, or downloaded from Steam)
 *   <base>/OMORI/.appdata/    the game's own data (achievements.json, ...)
 *
 * <base> is "Internal storage/OmoriDS" (a folder you can see and copy saves/mods into; needs
 * Android's "All files access"), or the app's hidden folder if you chose that / didn't allow it.
 * The launch key is kept in the app's private storage (no need to see it).
 */
object GameSession {
    @Volatile var server: GameServer? = null
    /** A folder copy is running (launcher). */
    @Volatile var importing = false

    // ---- where the game lives

    /** The visible folder: Internal storage/OmoriDS. */
    fun publicDir(): File = File(android.os.Environment.getExternalStorageDirectory(), "OmoriDS")
    /** The app's own (hidden) folder: Android/data/com.omorids/files. */
    fun privateDir(ctx: Context): File = ctx.getExternalFilesDir(null) ?: ctx.filesDir

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("omorids", Context.MODE_PRIVATE)
    /** "public" (visible OmoriDS folder), "private" (hidden), or "" (not chosen yet). */
    fun storageMode(ctx: Context): String = prefs(ctx).getString("storage", "") ?: ""
    fun setStorageMode(ctx: Context, mode: String) { prefs(ctx).edit().putString("storage", mode).apply(); keyCache = null }

    /** Android lets us use a normal visible folder ("All files access" on 11+, storage permission on 10). */
    fun hasFolderAccess(ctx: Context): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= 30) android.os.Environment.isExternalStorageManager()
        else ctx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** True when the game goes in the visible OmoriDS folder. */
    fun usesPublic(ctx: Context) = storageMode(ctx) == "public" && hasFolderAccess(ctx)

    fun baseDir(ctx: Context): File {
        if (!usesPublic(ctx)) return privateDir(ctx)
        val d = publicDir()
        // A game still in the hidden folder (not moved yet) keeps working from there.
        if (!File(d, "OMORI/www/data/System.KEL").isFile && privateGameExists(ctx)) return privateDir(ctx)
        if (!d.isDirectory) d.mkdirs()
        // Keep the game's images and videos out of the photo gallery.
        runCatching { File(d, ".nomedia").let { if (!it.exists()) it.createNewFile() } }
        return d
    }
    fun gameDir(ctx: Context) = File(baseDir(ctx), "OMORI")
    /** Readable path for the launcher ("Internal storage/OmoriDS/OMORI"). */
    fun gameDirLabel(ctx: Context): String =
        if (baseDir(ctx) == publicDir()) "Internal storage/OmoriDS/OMORI" else "inside the app (hidden)"
    fun keyFile(ctx: Context) = File(ctx.filesDir, "omori.key")
    /** Where older versions kept the key (next to the game in the app folder). */
    private fun legacyKeyFile(ctx: Context) = File(privateDir(ctx), "omori.key")

    /** A game in the hidden app folder that could move to the visible one. */
    fun privateGameExists(ctx: Context) = File(privateDir(ctx), "OMORI/www/data/System.KEL").isFile
    /** The game is in the visible folder right now. */
    fun inPublic(ctx: Context) = baseDir(ctx) == publicDir()
    private fun downloadMarker(ctx: Context) = File(gameDir(ctx), ".omorids-downloading")

    /** A complete game is on the device (not a Steam download that's still in progress). */
    fun hasGame(ctx: Context) = File(gameDir(ctx), "www/data/System.KEL").isFile && !downloadMarker(ctx).exists()

    /** A Steam download was started and hasn't finished (can be resumed). */
    fun downloadIncomplete(ctx: Context) = downloadMarker(ctx).exists()

    fun setDownloading(ctx: Context, on: Boolean) {
        val m = downloadMarker(ctx)
        if (on) { m.parentFile?.mkdirs(); m.writeText("1") } else m.delete()
        keyCache = null
    }

    fun key(ctx: Context): String {
        val k = keyFile(ctx).takeIf { it.isFile }?.readText()?.trim()?.takeIf { it.length == 32 }
        if (k != null) return k
        // Move the key from where older versions kept it.
        val old = legacyKeyFile(ctx).takeIf { it.isFile }?.readText()?.trim()?.takeIf { it.length == 32 } ?: return ""
        runCatching { keyFile(ctx).writeText(old); legacyKeyFile(ctx).delete() }
        return old
    }

    /** Decrypts one of the game's AES-CTR files (16-byte IV, then data). */
    private fun decrypt(file: File, key: String): ByteArray {
        val bytes = file.readBytes()
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"), IvParameterSpec(bytes.copyOfRange(0, 16)))
        return cipher.doFinal(bytes, 16, bytes.size - 16)
    }

    private fun systemJson(ctx: Context, key: String = key(ctx)): JSONObject? = runCatching {
        if (key.isEmpty()) return null
        JSONObject(String(decrypt(File(gameDir(ctx), "www/data/System.KEL"), key), Charsets.UTF_8))
    }.getOrNull()

    /** (key, System.KEL size, mtime) -> works? The launcher asks often; decrypting each time is wasteful. */
    @Volatile private var keyCache: Pair<String, Boolean>? = null

    /** True when the key really opens this copy of the game. */
    fun keyWorks(ctx: Context, key: String = key(ctx)): Boolean {
        if (!hasGame(ctx) || key.isEmpty()) return false
        val sys = File(gameDir(ctx), "www/data/System.KEL")
        val id = "$key:${sys.length()}:${sys.lastModified()}"
        keyCache?.let { if (it.first == id) return it.second }
        val ok = systemJson(ctx, key) != null
        keyCache = id to ok
        return ok
    }

    /** The game's image key (for drawing game art outside the game: launcher, bottom screen). */
    fun imageKey(ctx: Context): String? = if (!keyWorks(ctx)) null else systemJson(ctx)?.let {
        if (it.optBoolean("hasEncryptedImages")) it.optString("encryptionKey") else ""
    }

    fun saveKey(ctx: Context, key: String): Boolean {
        val k = key.trim().removePrefix("--")
        if (k.length != 32 || !keyWorks(ctx, k)) return false
        keyFile(ctx).writeText(k)
        refresh(ctx)
        return true
    }

    /** (Re)builds the server; without a game it still serves our own pages. */
    fun refresh(ctx: Context): GameServer {
        keyCache = null
        val fs = if (hasGame(ctx)) gameFs(ctx) else null
        val key = key(ctx)
        return GameServer(ctx.assets, fs, if (key.isEmpty()) emptyList() else listOf("--$key"),
            File(ctx.filesDir, "achicons")).also { server = it }
    }

    fun server(ctx: Context): GameServer = server ?: refresh(ctx)

    /** The game folder, seen through the files prepared from enabled mods (if any). */
    fun gameFs(ctx: Context) = GameFs(gameDir(ctx), ModOverlay.active)
}

/** Opening the bottom-screen companion (from the launcher or the game). */
object BottomScreen {
    fun open(activity: Activity) {
        if (activity.isFinishing || CompanionBus.companionActivity != null) return
        val dm = activity.getSystemService(DisplayManager::class.java)
        val target = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).firstOrNull()
            ?: dm.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
            ?: return
        activity.startActivity(
            Intent(activity, CompanionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            ActivityOptions.makeBasic().setLaunchDisplayId(target.displayId).toBundle(),
        )
        // Launching on the bottom display focuses it, which would send controller keys there.
        // A finish-at-once activity on the top display takes focus back.
        activity.window.decorView.postDelayed({
            if (activity.isFinishing) return@postDelayed
            activity.startActivity(
                Intent(activity, FocusTrampolineActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION),
                ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY).toBundle(),
            )
        }, 400)
    }

    fun close() { CompanionBus.companionActivity?.finish() }
}
