package com.omorids

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The Steam sign-in, kept only on this device.
 *
 * - We never store the password. Only Steam's refresh token (+ account name and SteamID).
 * - It is encrypted with AES-256-GCM under a key that lives in the Android Keystore
 *   (hardware-backed where the device has it; the key can't be exported or read).
 * - The file is in the app's private no-backup folder, and the manifest turns off cloud backup
 *   and device-to-device transfer, so it never leaves the device.
 * - Signing out deletes both the file and the Keystore key.
 * - Nothing here is ever logged.
 */
object SecureStore {
    private const val KEY_ALIAS = "omorids.steam.session.v1"
    private const val FILE_NAME = "steam.session"
    private const val GCM_TAG_BITS = 128

    class Session(val account: String, val refreshToken: String, val steamId: Long)

    private fun file(ctx: Context) = File(ctx.noBackupFilesDir, FILE_NAME)

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun secretKey(create: Boolean): SecretKey? {
        (keyStore().getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        if (!create) return null
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return gen.generateKey()
    }

    @Synchronized
    fun save(ctx: Context, s: Session) {
        val plain = JSONObject()
            .put("account", s.account)
            .put("token", s.refreshToken)
            .put("steamId", s.steamId)
            .toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey(create = true))
        val iv = cipher.iv
        val sealed = cipher.doFinal(plain)
        plain.fill(0)
        val out = ByteArray(1 + iv.size + sealed.size)
        out[0] = iv.size.toByte()
        System.arraycopy(iv, 0, out, 1, iv.size)
        System.arraycopy(sealed, 0, out, 1 + iv.size, sealed.size)
        // Write-then-rename so a crash can't leave half a file.
        val f = file(ctx)
        val tmp = File(f.parentFile, "$FILE_NAME.tmp")
        tmp.writeBytes(out)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    @Synchronized
    fun load(ctx: Context): Session? {
        val f = file(ctx)
        if (!f.isFile) return null
        return try {
            val key = secretKey(create = false) ?: throw IllegalStateException("no key")
            val bytes = f.readBytes()
            val ivLen = bytes[0].toInt()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, bytes, 1, ivLen))
            val plain = cipher.doFinal(bytes, 1 + ivLen, bytes.size - 1 - ivLen)
            val o = JSONObject(String(plain, Charsets.UTF_8))
            plain.fill(0)
            Session(o.getString("account"), o.getString("token"), o.optLong("steamId"))
        } catch (e: Exception) {
            // Unreadable (key gone, file damaged): treat as signed out and wipe it.
            clear(ctx)
            null
        }
    }

    fun has(ctx: Context) = file(ctx).isFile

    @Synchronized
    fun clear(ctx: Context) {
        val f = file(ctx)
        if (f.isFile) {
            // Overwrite before deleting (best effort; flash storage may keep old blocks).
            runCatching { f.writeBytes(ByteArray(f.length().toInt()).also { SecureRandom().nextBytes(it) }) }
            f.delete()
        }
        File(f.parentFile, "$FILE_NAME.tmp").delete()
        runCatching { keyStore().deleteEntry(KEY_ALIAS) }
    }

    /** Random per-install Steam login ID (not secret), so our session never kicks the user's other Steam sessions. */
    fun loginId(ctx: Context): Int {
        val prefs = ctx.getSharedPreferences("omorids", Context.MODE_PRIVATE)
        var id = prefs.getInt("steamLoginId", 0)
        if (id == 0) {
            id = SecureRandom().nextInt(Int.MAX_VALUE - 1) + 1
            prefs.edit().putInt("steamLoginId", id).apply()
        }
        return id
    }
}
