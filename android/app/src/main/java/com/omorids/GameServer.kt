package com.omorids

import android.content.res.AssetManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.InputStream

/**
 * Serves the game to the WebView from https://appassets.androidplatform.net/ (a host WebView
 * reserves for local content, so nothing ever goes to the network):
 *   /www/index.html  -> our boot page (assets/ds/boot.html), not the game's own index.html
 *   /__ds/config.js  -> generated launch config (argv with the Steam key)
 *   /__ds/...        -> our shims (assets/ds/)
 *   /www/...         -> the user's game folder, case-insensitive
 */
class GameServer(
    private val assets: AssetManager,
    private val fs: GameFs?,          // null until a game has been copied in
    private val argv: List<String>,
    private val achIcons: File? = null,   // Steam achievement icons (downloaded by Steam.kt)
) {
    fun handle(req: WebResourceRequest): WebResourceResponse? {
        val url = req.url
        if (url.host != HOST) return null
        // OMORI has files like "$DW_OMORI_RUN%(8).rpgmvp": "%(8" is not a valid escape, so
        // Uri.getPath() would mangle it. Decode only well-formed %XX sequences.
        val path = lenientDecode(url.encodedPath ?: return notFound())
        return when {
            path == "/www/" || path == "/www/index.html" -> asset("ds/boot.html")
            path == "/__ds/config.js" -> text("application/javascript", configJs())
            path.startsWith("/__ds/") -> asset("ds/" + path.removePrefix("/__ds/"))
            path.startsWith("/__ach/") -> {
                val name = path.removePrefix("/__ach/")
                val f = if (achIcons != null && name.matches(Regex("[0-9A-Za-z_.-]+"))) File(achIcons, name) else null
                if (f != null && f.isFile) serveFile(f, req) else notFound()
            }
            path.startsWith("/www/") -> {
                val f = fs?.resolveRead("/${GameFs.VROOT}$path")
                if (f != null && f.isFile) serveFile(f, req) else notFound()
            }
            else -> notFound()
        }
    }

    private fun configJs(): String {
        val cfg = JSONObject().put("argv", JSONArray(argv)).put("version", BuildConfig.VERSION_NAME)
        return "window.__dsConfig = $cfg;\n"
    }

    private fun asset(name: String): WebResourceResponse = try {
        response(200, "OK", mimeFor(name), assets.open(name), null)
    } catch (e: Exception) { notFound() }

    private fun text(mime: String, body: String) =
        response(200, "OK", mime, ByteArrayInputStream(body.toByteArray()), null)

    private fun serveFile(f: File, req: WebResourceRequest): WebResourceResponse {
        val len = f.length()
        val range = req.requestHeaders.entries.firstOrNull { it.key.equals("Range", true) }?.value
        val m = range?.let { Regex("""bytes=(\d*)-(\d*)""").find(it) }
        if (m != null && len > 0) {
            val (s, e) = m.destructured
            var start = s.toLongOrNull() ?: (len - (e.toLongOrNull() ?: len)).coerceAtLeast(0)
            var end = if (s.isEmpty()) len - 1 else (e.toLongOrNull() ?: (len - 1))
            end = end.coerceAtMost(len - 1)
            start = start.coerceIn(0, end)
            val count = end - start + 1
            val input = FileInputStream(f).apply { skipFully(this, start) }
            return response(206, "Partial Content", mimeFor(f.name), Limited(input, count), mapOf(
                "Content-Range" to "bytes $start-$end/$len",
                "Content-Length" to count.toString(),
            ))
        }
        return response(200, "OK", mimeFor(f.name), FileInputStream(f), mapOf("Content-Length" to len.toString()))
    }

    private fun response(code: Int, reason: String, mime: String, body: InputStream, extra: Map<String, String>?): WebResourceResponse {
        val headers = mutableMapOf(
            "Access-Control-Allow-Origin" to "*",
            "Accept-Ranges" to "bytes",
            "Cache-Control" to "no-store",
        )
        extra?.let { headers.putAll(it) }
        val charset = if (mime.startsWith("text/") || mime.endsWith("javascript") || mime.endsWith("json")) "utf-8" else null
        return WebResourceResponse(mime, charset, code, reason, headers, body)
    }

    private fun notFound() = WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
        mapOf("Access-Control-Allow-Origin" to "*"), ByteArrayInputStream(ByteArray(0)))

    private class Limited(input: InputStream, private var left: Long) : FilterInputStream(input) {
        override fun read(): Int = if (left <= 0) -1 else super.read().also { if (it >= 0) left-- }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (left <= 0) return -1
            val n = super.read(b, off, minOf(len.toLong(), left).toInt())
            if (n > 0) left -= n
            return n
        }
    }

    companion object {
        const val HOST = "appassets.androidplatform.net"
        const val START_URL = "https://$HOST/www/index.html"

        /** Percent-decodes valid %XX (as UTF-8) and leaves anything else, like "%(8", literal. */
        fun lenientDecode(s: String): String {
            if ('%' !in s) return s
            val out = java.io.ByteArrayOutputStream(s.length)
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '%' && i + 2 < s.length && s[i + 1].isHex() && s[i + 2].isHex()) {
                    out.write(s.substring(i + 1, i + 3).toInt(16)); i += 3
                } else {
                    out.write(c.toString().toByteArray(Charsets.UTF_8)); i++
                }
            }
            return out.toString("UTF-8")
        }

        private fun Char.isHex() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

        private fun skipFully(input: InputStream, n: Long) {
            var left = n
            while (left > 0) { val s = input.skip(left); if (s <= 0) break; left -= s }
        }

        fun mimeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
            "html", "htm" -> "text/html"
            "js" -> "application/javascript"
            "json" -> "application/json"
            "css" -> "text/css"
            "txt", "yaml", "yml" -> "text/plain"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "ogg" -> "audio/ogg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "webm" -> "video/webm"
            "mp4" -> "video/mp4"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            else -> "application/octet-stream"
        }
    }
}

