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
        key()
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        prefs.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", hashPin(pin, salt))
            .apply()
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

    private fun writeEncryptedText(file: File, text: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        FileOutputStream(file).use { output ->
            output.write(cipher.iv.size)
            output.write(cipher.iv)
            CipherOutputStream(output, cipher).use { encrypted ->
                encrypted.write(text.toByteArray(Charsets.UTF_8))
            }
        }
    }

    private fun readEncryptedText(file: File): String {
        FileInputStream(file).use { input ->
            val ivLength = input.read()
            require(ivLength in 12..16) { "Invalid encrypted Vault metadata." }
            val iv = ByteArray(ivLength)
            var offset = 0
            while (offset < iv.size) {
                val count = input.read(iv, offset, iv.size - offset)
                if (count < 0) throw IllegalStateException("Vault metadata is incomplete.")
                offset += count
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            return CipherInputStream(input, cipher).use { it.readBytes().toString(Charsets.UTF_8) }
        }
    }

    fun list(): List<VaultVideo> = directory.listFiles()
        ?.filter { it.extension == "nvx" }
        ?.mapNotNull { file ->
            runCatching {
                val id = file.nameWithoutExtension
                val title = readEncryptedText(File(directory, id + ".nvm"))
                VaultVideo(id, title, file, file.length())
            }.getOrNull()
        }
        ?.sortedBy { it.title.lowercase() }
        ?: emptyList()

    fun importVideo(uri: Uri, title: String): VaultVideo {
        val input = app.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to read the selected video.")
        val id = java.util.UUID.randomUUID().toString()
        val output = File(directory, id + ".nvx")
        val metadata = File(directory, id + ".nvm")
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
            val safeTitle = title.ifBlank { "Video" }
            writeEncryptedText(metadata, safeTitle)
            return VaultVideo(id, safeTitle, output, output.length())
        } catch (error: Throwable) {
            output.delete()
            metadata.delete()
            throw error
        } finally {
            runCatching { input.close() }
        }
    }

    fun decryptToCache(video: VaultVideo): File {
        val extension = video.title.substringAfterLast('.', "mp4")
            .lowercase().filter { it.isLetterOrDigit() }.take(8).ifBlank { "mp4" }
        val target = File(app.cacheDir, "vault_" + video.id + "." + extension)
        try {
            FileInputStream(video.encryptedFile).use { source ->
                val ivLength = source.read()
                require(ivLength in 12..16) { "Invalid Vault video." }
                val iv = ByteArray(ivLength)
                var offset = 0
                while (offset < iv.size) {
                    val count = source.read(iv, offset, iv.size - offset)
                    if (count < 0) throw IllegalStateException("Vault video is incomplete.")
                    offset += count
                }
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
                CipherInputStream(source, cipher).use { decrypted ->
                    FileOutputStream(target).use { output -> decrypted.copyTo(output, DEFAULT_BUFFER_SIZE * 8) }
                }
            }
            return target
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
    }

    fun delete(video: VaultVideo) {
        video.encryptedFile.delete()
        File(directory, video.id + ".nvm").delete()
    }

    companion object { private const val KEY_ALIAS = "nexa_private_vault_aes_gcm" }
}
