package com.omorids

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import android.system.Os
import java.io.File

/** Is there a network that claims internet? (A captive/dead network still fails later at connect time.) */
object Net {
    fun online(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

object Disk {
    /** Free bytes on the volume that holds [dir] (or its nearest existing parent). */
    fun free(dir: File): Long {
        var d: File? = dir
        while (d != null && !d.exists()) d = d.parentFile
        return runCatching { StatFs((d ?: dir).path).availableBytes }.getOrDefault(0L)
    }

    /** Bytes really used on disk under [dir] (counts blocks, so pre-allocated sparse files aren't overcounted). */
    fun used(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += runCatching { Os.lstat(f.path).st_blocks * 512L }.getOrDefault(f.length())
        }
        return total
    }

    fun gb(bytes: Long): String = "%.1f GB".format(bytes / 1_073_741_824.0)
    fun mb(bytes: Long): String = "${bytes / 1_048_576} MB"
}

/** Troubleshooting log anyone can send: <OmoriDS folder>/omorids-log.txt (game errors, mod setup). */
object DsLog {
    @Volatile private var file: File? = null
    fun start(ctx: android.content.Context) {
        file = runCatching { File(GameSession.baseDir(ctx), "omorids-log.txt").apply { writeText("OmoriDS ${BuildConfig.VERSION_NAME}\n") } }.getOrNull()
    }
    @Synchronized fun write(line: String) {
        val f = file ?: return
        runCatching { if (f.length() < 2_000_000) f.appendText(line + "\n") }
    }
}
