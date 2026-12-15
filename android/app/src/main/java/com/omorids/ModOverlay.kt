package com.omorids

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * OneLoader/GOMORI-style file replacements for enabled mods (www/mods/<id>/mod.json):
 *   data/       *.json  -> www/data/<name>.KEL            (encrypted like the game's own)
 *   data_pluto/ *.yaml  -> www/data/<name>.PLUTO
 *   text/       *.yml   -> www/languages/en/<name>.HERO
 *   assets      .png under img/ -> .rpgmvp (encrypted images), .ogg under audio/ -> .rpgmvo,
 *               anything else (fonts, movies) as is, at the same path under www/
 *   plugins     a file with the same name as one of the game's js/plugins replaces it
 *               (new plugins are still injected by mods.js)
 *
 * The files are prepared once (when PLAY is pressed) into the app's private "mod-overlay"
 * folder; the game's own files are never changed. [GameFs] reads through the overlay.
 * Turning a mod off (or changing its files) rebuilds it; no mods on = no overlay.
 */
object ModOverlay {
    private const val TAG = "OmoriMods"
    private const val STAMP = ".stamp.json"

    /** lowercase path below the game root ("www/data/map006.kel") -> prepared file. */
    class Overlay(val files: Map<String, File>, val dirs: Map<String, Set<String>>)

    @Volatile var active: Overlay? = null; private set

    private fun root(ctx: Context) = File(ctx.filesDir, "mod-overlay")

    private class Entry(val src: File, val category: String, val rel: String)

    /** Makes sure the overlay matches the enabled mods. Slow the first time: call off the UI thread. */
    @Synchronized
    fun ensure(ctx: Context): Overlay? {
        val game = GameSession.gameDir(ctx)
        val key = GameSession.key(ctx)
        val entries = collect(game)
        val out = root(ctx)
        if (entries.isEmpty() || key.isEmpty()) {
            out.deleteRecursively(); active = null; return null
        }
        val imageKey = GameSession.imageKey(ctx).orEmpty()
        val stamp = stampOf(entries, key, imageKey)
        val stampFile = File(out, STAMP)
        if (runCatching { stampFile.readText() }.getOrNull() != stamp) {
            out.deleteRecursively()
            out.mkdirs()
            val b = Builder(game, out, key, imageKey)
            File(game, "www/js/plugins").list()?.let { names ->
                DsLog.write("MODS  game js/plugins: ${names.size} file(s), types " +
                    names.groupingBy { it.substringAfterLast('.', "").lowercase() }.eachCount())
            }
            for (e in entries) runCatching { b.add(e) }.onFailure { Log.w(TAG, "skipped ${e.rel}: ${it.message}"); DsLog.write("MODS  skipped ${e.rel}: ${it.message}") }
            stampFile.writeText(stamp)
            Log.i(TAG, "prepared ${b.count} file(s) from ${entries.size} mod file(s)")
        }
        return index(out).also {
            active = it
            DsLog.write("MODS  ${entries.size} mod file(s) -> ${it.files.size} prepared; imageKey=${imageKey.isNotEmpty()}")
            it.files.keys.sorted().forEach { k -> DsLog.write("MODS    $k") }
        }
    }

    /** Enabled mods' files, in folder order (a later mod wins on the same file). */
    private fun collect(game: File): List<Entry> {
        val modsDir = File(game, "www/mods")
        val enabled = runCatching { JSONObject(File(game, "www/save/mods.json").readText()) }.getOrNull() ?: JSONObject()
        val out = ArrayList<Entry>()
        modsDir.listFiles()?.sortedBy { it.name.lowercase() }?.forEach { mod ->
            val manifest = runCatching { JSONObject(File(mod, "mod.json").readText()) }.getOrNull() ?: return@forEach
            val id = manifest.optString("id", mod.name)
            if (id == "oneloader" || !enabled.optBoolean(id, true)) return@forEach
            val files = manifest.optJSONObject("files") ?: return@forEach
            for (category in listOf("data", "data_pluto", "text", "assets", "plugins")) {
                val list = files.optJSONArray(category) ?: continue
                for (i in 0 until list.length()) {
                    val rel = list.optString(i).replace('\\', '/').trim('/')
                    if (rel.isEmpty() || rel.split('/').any { it == ".." }) continue
                    val f = File(mod, rel)
                    val found = if (f.isDirectory) f.walkTopDown().filter { it.isFile } else sequenceOf(f).filter { it.isFile }
                    for (src in found) out.add(Entry(src, category, src.relativeTo(mod).path.replace('\\', '/')))
                }
            }
        }
        return out
    }

    private fun stampOf(entries: List<Entry>, key: String, imageKey: String): String {
        val a = JSONArray()
        for (e in entries) a.put("${e.category}|${e.src.path}|${e.src.length()}|${e.src.lastModified()}")
        return JSONObject().put("v", 2).put("key", key.hashCode()).put("img", imageKey.hashCode()).put("files", a).toString()
    }

    private fun index(out: File): Overlay {
        val files = HashMap<String, File>()
        val dirs = HashMap<String, MutableSet<String>>()
        out.walkTopDown().filter { it.isFile && it.name != STAMP }.forEach { f ->
            val rel = f.relativeTo(out).path.replace('\\', '/')
            files[rel.lowercase()] = f
            val dir = rel.substringBeforeLast('/', "").lowercase()
            dirs.getOrPut(dir) { HashSet() }.add(f.name)
        }
        return Overlay(files, dirs)
    }

    private class Builder(val game: File, val out: File, key: String, imageKey: String) {
        var count = 0
        private val aes = SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES")
        private val imgKey: ByteArray? = imageKey.takeIf { it.length == 32 }
            ?.chunked(2)?.map { it.toInt(16).toByte() }?.toByteArray()
        private val random = SecureRandom()
        /** RPG Maker's 16-byte header, copied from one of the game's own encrypted files. */
        private var rpgHeader: ByteArray? = null

        fun add(e: Entry) {
            val name = e.src.name
            val ext = name.substringAfterLast('.', "").lowercase()
            val base = name.substringBeforeLast('.')
            when (e.category) {
                "data" -> if (ext == "json") encrypted(e.src, "www/data", base, "KEL")
                "data_pluto" -> if (ext == "yaml" || ext == "yml") encrypted(e.src, "www/data", base, "PLUTO")
                "text" -> if (ext == "yaml" || ext == "yml") encrypted(e.src, "www/languages/en", base, "HERO")
                "plugins" -> if (ext == "js") {
                    // Only replacements of the game's own plugins (any file type: the game may keep
                    // them encrypted); new ones are injected by mods.js.
                    val existing = findInGame("www/js/plugins", base) { true }
                    when {
                        existing == null -> {}
                        existing.extension.equals("js", true) -> plain(e.src, "www/js/plugins/${existing.name}")
                        else -> encrypted(e.src, "www/js/plugins", base, existing.extension)
                    }
                    DsLog.write("MODS  plugin $name -> ${existing?.name ?: "(new, injected)"}")
                }
                "assets" -> asset(e)
            }
        }

        private fun asset(e: Entry) {
            val rel = e.rel
            val ext = rel.substringAfterLast('.', "").lowercase()
            if (ext in setOf("psd", "bak", "txt", "md")) return
            val dir = "www/" + rel.substringBeforeLast('/', "")
            val base = rel.substringAfterLast('/').substringBeforeLast('.')
            when {
                ext == "png" && imgKey != null && rel.startsWith("img/") -> rpg(e.src, "$dir/$base.rpgmvp")
                ext == "ogg" && imgKey != null && rel.startsWith("audio/") -> rpg(e.src, "$dir/$base.rpgmvo")
                else -> plain(e.src, "www/$rel")
            }
        }

        /** Game file in [dir] with this base name (any case), or null. */
        private fun findInGame(dir: String, base: String, extOk: (String) -> Boolean): File? =
            File(game, dir).listFiles()?.firstOrNull {
                it.isFile && it.name.substringBeforeLast('.').equals(base, true) && extOk(it.name.substringAfterLast('.', ""))
            }

        private fun encrypted(src: File, dir: String, base: String, defaultExt: String) {
            val existing = findInGame(dir, base) { it.equals(defaultExt, true) }
            val target = target(dir, existing?.name ?: "$base.$defaultExt")
            val plain = src.readBytes()
            if (existing != null && looksPlain(existing)) { target.writeBytes(plain); count++; return }
            if (existing != null && !opensWithKey(existing)) {
                DsLog.write("MODS  skipped ${src.name}: ${existing.name} is in a format this app doesn't know")
                return
            }
            val iv = ByteArray(16).also { random.nextBytes(it) }
            val c = Cipher.getInstance("AES/CTR/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, aes, IvParameterSpec(iv))
            target.outputStream().use { it.write(iv); it.write(c.doFinal(plain)) }
            count++
        }

        /** Decrypting the start of the game's own file with the key gives readable text. */
        private fun opensWithKey(f: File): Boolean = runCatching {
            val head = f.inputStream().use { s -> ByteArray(16 + 64).let { b -> b.copyOf(s.read(b).coerceAtLeast(0)) } }
            if (head.size <= 16) return false
            val c = Cipher.getInstance("AES/CTR/NoPadding")
            c.init(Cipher.DECRYPT_MODE, aes, IvParameterSpec(head.copyOfRange(0, 16)))
            val text = c.doFinal(head, 16, head.size - 16)
            text.count { it == 9.toByte() || it == 10.toByte() || it == 13.toByte() || it.toInt() in 32..126 || it < 0 } >= text.size * 9 / 10
        }.getOrDefault(false)

        /** The game's file isn't encrypted after all (plain JSON/YAML): keep the mod's as is. */
        private fun looksPlain(f: File): Boolean {
            val head = f.inputStream().use { s -> ByteArray(64).let { b -> b.copyOf(s.read(b).coerceAtLeast(0)) } }
            return head.isNotEmpty() && head.all { it == 9.toByte() || it == 10.toByte() || it == 13.toByte() || (it.toInt() in 32..126) || it < 0 } &&
                String(head, Charsets.UTF_8).trimStart().firstOrNull()?.let { it == '{' || it == '[' || it.isLetter() || it == '#' } == true
        }

        private fun rpg(src: File, rel: String) {
            val header = rpgHeader ?: findHeader(rel)?.also { rpgHeader = it } ?: DEFAULT_HEADER
            val key = imgKey ?: return
            val data = src.readBytes()
            for (i in 0 until minOf(16, data.size)) data[i] = (data[i].toInt() xor key[i].toInt()).toByte()
            val target = target(rel.substringBeforeLast('/'), resolveName(rel))
            target.outputStream().use { it.write(header); it.write(data) }
            count++
        }

        private fun findHeader(rel: String): ByteArray? {
            val sample = File(game, rel).takeIf { it.isFile }
                ?: File(game, "www/img/system").listFiles()?.firstOrNull { it.name.endsWith(".rpgmvp", true) }
                ?: return null
            return sample.inputStream().use { s -> ByteArray(16).takeIf { s.read(it) == 16 } }
        }

        private fun plain(src: File, rel: String) {
            val target = target(rel.substringBeforeLast('/'), resolveName(rel))
            src.copyTo(target, overwrite = true)
            count++
        }

        /** Use the game's own spelling of the name when it has the file (matters for new files only). */
        private fun resolveName(rel: String): String {
            val name = rel.substringAfterLast('/')
            return File(game, rel.substringBeforeLast('/')).list()?.firstOrNull { it.equals(name, true) } ?: name
        }

        private fun target(dir: String, name: String): File =
            File(File(out, dir).apply { mkdirs() }, name)
    }

    /** "RPGMV" + version 0.3.1, as RPG Maker MV writes it. */
    private val DEFAULT_HEADER = byteArrayOf(0x52, 0x50, 0x47, 0x4D, 0x56, 0, 0, 0, 0, 3, 1, 0, 0, 0, 0, 0)
}
