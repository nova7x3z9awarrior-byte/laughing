package com.nexaplay.video.data

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

data class VaultVideo(val id: String, val title: String, val encryptedFile: File, val sizeBytes: Long)

class VaultManager(context: Context) {
    private val app = context.applicationContext
    private val directory = File(app.filesDir, "private_vault").apply { mkdirs() }
    private val prefs = app.getSharedPreferences("private_vault_security", Context.MODE_PRIVATE)

    fun hasPin(): Boolean = prefs.contains("pin_hash")

    fun setPin(pin: String) {
        require(pin.length in 4..12 && pin.all(Char::isDigit)) { "PIN must contain 4–12 digits." }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        prefs.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", hashPin(pin, salt))
            .apply()
        key()
    }

    fun verifyPin(pin: String): Boolean {
        val saltText = prefs.getString("pin_salt", null) ?: return false
        val expected = prefs.getString("pin_hash", "") ?: return false
        return try {
            val salt = Base64.decode(saltText, Base64.NO_WRAP)
            MessageDigest.isEqual(expected.toByteArray(), hashPin(pin, salt).toByteArray())
        } catch (_: Exception) { false }
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return try {
            Base64.encodeToString(
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,
                Base64.NO_WRAP
            )
        } finally { spec.clearPassword() }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun list(): List<VaultVideo> = directory.listFiles()
        ?.filter { it.extension == "nvx" }
        ?.mapNotNull { file ->
            runCatching {
                val meta = File(directory, file.nameWithoutExtension + ".json")
                val json = JSONObject(meta.readText())
                VaultVideo(file.nameWithoutExtension, json.getString("title"), file, file.length())
            }.getOrNull()
        }
        ?.sortedBy { it.title.lowercase() }
        ?: emptyList()

    fun importVideo(uri: Uri, title: String): VaultVideo {
        val input = app.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to read the selected video.")
        val id = java.util.UUID.randomUUID().toString()
        val output = File(directory, id + ".nvx")
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            FileOutputStream(output).use { fileOut ->
                fileOut.write(cipher.iv.size)
                fileOut.write(cipher.iv)
                CipherOutputStream(fileOut, cipher).use { encrypted ->
                    input.use { source -> source.copyTo(encrypted, DEFAULT_BUFFER_SIZE * 8) }
                }
            }
            File(directory, id + ".json").writeText(
                JSONObject().put("title", title.ifBlank { "Video" }).toString()
            )
            return VaultVideo(id, title, output, output.length())
        } catch (error: Throwable) {
            output.delete()
            File(directory, id + ".json").delete()
            throw error
        } finally {
            runCatching { input.close() }
        }
    }

    fun decryptToCache(video: VaultVideo): File {
        val target = File(app.cacheDir, "vault_" + video.id + ".mp4")
        FileInputStream(video.encryptedFile).use { source ->
            val ivLength = source.read()
            require(ivLength in 12..16) { "Invalid vault file." }
            val iv = ByteArray(ivLength)
            var offset = 0
            while (offset < iv.size) {
                val read = source.read(iv, offset, iv.size - offset)
                if (read < 0) throw IllegalStateException("Vault file is incomplete.")
                offset += read
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            CipherInputStream(source, cipher).use { decrypted ->
                FileOutputStream(target).use { output -> decrypted.copyTo(output, DEFAULT_BUFFER_SIZE * 8) }
            }
        }
        return target
    }

    fun delete(video: VaultVideo) {
        video.encryptedFile.delete()
        File(directory, video.id + ".json").delete()
    }

    companion object { private const val KEY_ALIAS = "nexa_private_vault_aes_gcm" }
}
