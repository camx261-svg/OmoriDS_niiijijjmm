package com.omorids

import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * The game folder as the game's JavaScript sees it.
 *
 * JS uses virtual paths under `/game` (the folder holding OMORI.exe and `www/`), e.g.
 * `/game/www/data/System.KEL`. OMORI was written for Windows, so lookups are
 * case-insensitive (the code asks for `/Languages/` while the folder is `languages`).
 */
class GameFs(val root: File, private val overlay: ModOverlay.Overlay? = null) {

    /** dir absolute path -> (lowercase name -> real name) */
    private val listings = ConcurrentHashMap<String, Map<String, String>>()

    /** Virtual path -> path segments below /game, or null if it points outside the game folder. */
    private fun segments(virtual: String): List<String>? {
        val parts = ArrayDeque<String>()
        for (s in virtual.replace('\\', '/').split('/')) {
            when (s) {
                "", "." -> {}
                ".." -> parts.removeLastOrNull()
                else -> parts.addLast(s)
            }
        }
        if (parts.firstOrNull() != VROOT) return null
        parts.removeFirst()
        return parts
    }

    /** Resolves a virtual path to a real file, matching each segment case-insensitively.
     *  Missing trailing segments are kept as given, so the result can be used to create files. */
    fun resolve(virtual: String): File? {
        val segs = segments(virtual) ?: return null
        var cur = root
        for ((i, seg) in segs.withIndex()) {
            val exact = File(cur, seg)
            if (exact.exists()) { cur = exact; continue }
            val real = listing(cur)?.get(seg.lowercase())
            if (real != null) { cur = File(cur, real); continue }
            var f = exact
            for (rest in segs.subList(i + 1, segs.size)) f = File(f, rest)
            return f
        }
        return cur
    }

    /** Like [resolve], but files prepared from enabled mods ([ModOverlay]) win. For reading only. */
    fun resolveRead(virtual: String): File? {
        val o = overlay
        if (o != null) {
            val segs = segments(virtual)
            if (segs != null && segs.isNotEmpty()) o.files[segs.joinToString("/").lowercase()]?.let { return it }
        }
        return resolve(virtual)
    }

    /** Names that enabled mods add to the folder at [virtual] (files the game doesn't have yet). */
    fun overlayNames(virtual: String): Set<String> {
        val o = overlay ?: return emptySet()
        val segs = segments(virtual) ?: return emptySet()
        return o.dirs[segs.joinToString("/").lowercase()].orEmpty()
    }

    private fun listing(dir: File): Map<String, String>? {
        listings[dir.path]?.let { return it }
        val names = dir.list() ?: return null
        val map = HashMap<String, String>(names.size * 2)
        for (n in names) map.putIfAbsent(n.lowercase(), n)
        listings[dir.path] = map
        return map
    }

    /** Call after anything is created, deleted or renamed inside [dir]. */
    fun invalidate(dir: File?) {
        if (dir != null) listings.remove(dir.path)
    }

    companion object {
        const val VROOT = "game"
    }
}
