package com.nexaplay.video.data.vault

import android.content.ContentUris
import android.content.Context
import android.content.SharedPreferences
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.nexaplay.video.data.model.VideoItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed class VaultResult {
    data class Success(val count: Int, val pendingDeleteUris: List<Uri> = emptyList()) : VaultResult()
    data class Failure(val message: String) : VaultResult()
}

class VaultManager private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun hasPin(): Boolean = prefs.contains("pin_hash")

    fun setPin(pin: String) {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        prefs.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", hashPin(pin, salt))
            .apply()
        try { getOrCreateGcmKey() } catch (_: Throwable) {}
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString("pin_salt", null) ?: return false
        return try {
            val expected = prefs.getString("pin_hash", "") ?: ""
            val actual = hashPin(pin, Base64.decode(saltB64, Base64.NO_WRAP))
            MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), actual.toByteArray(Charsets.UTF_8))
        } catch (_: Exception) {
            false
        }
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 65536, 256)
        return try {
            val out = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            Base64.encodeToString(out, Base64.NO_WRAP)
        } finally {
            spec.clearPassword()
        }
    }

    private fun getOrCreateGcmKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore")
        ks.load(null)
        val existing = ks.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return kg.generateKey()
    }

    /**
     * Generates/retrieves a 256-bit data encryption key wrapped by AndroidKeyStore AES-GCM.
     * Supports streaming chunked AES-GCM encryption of arbitrarily large video files without OOM,
     * providing full authenticated encryption at rest!
     */
    private fun getOrCreateWrappedStreamKey(): SecretKey {
        val wrappedB64 = prefs.getString("wrapped_stream_key", null)
        val wrapIvB64 = prefs.getString("wrapped_stream_iv", null)
        val masterKey = getOrCreateGcmKey()
        if (wrappedB64 != null && wrapIvB64 != null) {
            return try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, Base64.decode(wrapIvB64, Base64.NO_WRAP)))
                val rawKey = cipher.doFinal(Base64.decode(wrappedB64, Base64.NO_WRAP))
                SecretKeySpec(rawKey, "AES")
            } catch (_: Exception) {
                createAndPersistWrappedStreamKey(masterKey)
            }
        }
        return createAndPersistWrappedStreamKey(masterKey)
    }

    private fun createAndPersistWrappedStreamKey(masterKey: SecretKey): SecretKey {
        val raw = ByteArray(32)
        SecureRandom().nextBytes(raw)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val enc = cipher.doFinal(raw)
        prefs.edit()
            .putString("wrapped_stream_key", Base64.encodeToString(enc, Base64.NO_WRAP))
            .putString("wrapped_stream_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .commit()
        return SecretKeySpec(raw, "AES")
    }

    private fun getLegacyCtrKey(): SecretKey? {
        val b64 = prefs.getString("fast_ctr_key", null) ?: return null
        return SecretKeySpec(Base64.decode(b64, Base64.NO_WRAP), "AES")
    }

    private fun getVaultDir(): File {
        val dir = File(appContext.filesDir, "vault")
        if (!dir.exists()) {
            dir.mkdirs()
            try { File(dir, ".nomedia").createNewFile() } catch (_: Exception) {}
        }
        return dir
    }

    fun lockVideos(items: List<VideoItem>): VaultResult {
        if (items.isEmpty()) return VaultResult.Failure("No videos selected")
        var lockedCount = 0
        val pendingDeleteUris = mutableListOf<Uri>()

        for (item in items) {
            val encName = "v_${UUID.randomUUID().toString().replace("-", "")}.nxv"
            val vaultDir = getVaultDir()
            val tmpDest = File(vaultDir, "$encName.tmp")
            val finalDest = File(vaultDir, encName)

            val encryptedOk = try {
                val inputStream = openSourceStream(item)
                if (inputStream != null) {
                    inputStream.use { src ->
                        encryptChunkedGcm(src, tmpDest)
                    }
                    if (tmpDest.isFile && tmpDest.length() > 4 && tmpDest.renameTo(finalDest)) {
                        saveMeta(item, encName)
                        true
                    } else {
                        tmpDest.delete()
                        false
                    }
                } else {
                    false
                }
            } catch (_: Exception) {
                tmpDest.delete()
                finalDest.delete()
                false
            }

            if (encryptedOk) {
                lockedCount++
                // Never delete original BEFORE verified write & metadata persistence!
                val directDeleted = tryDeleteOriginalFile(item)
                if (!directDeleted) {
                    resolveMediaUri(item)?.let { pendingDeleteUris.add(it) }
                }
            }
        }

        return if (lockedCount > 0) {
            VaultResult.Success(lockedCount, pendingDeleteUris)
        } else {
            VaultResult.Failure("Unable to read or encrypt selected video(s). Check storage permissions.")
        }
    }

    private fun openSourceStream(item: VideoItem): InputStream? {
        val directFile = File(item.path)
        if (directFile.isFile && directFile.canRead()) {
            return FileInputStream(directFile)
        }
        val uri = resolveMediaUri(item) ?: return null
        return appContext.contentResolver.openInputStream(uri)
    }

    private fun resolveMediaUri(item: VideoItem): Uri? {
        if (!item.uriString.isNullOrBlank()) {
            return Uri.parse(item.uriString)
        }
        if (item.path.startsWith("content://")) {
            return Uri.parse(item.path)
        }
        val idLong = item.id?.toLongOrNull()
        if (idLong != null) {
            return ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, idLong)
        }
        return null
    }

    private fun tryDeleteOriginalFile(item: VideoItem): Boolean {
        val f = File(item.path)
        if (f.isFile && f.delete()) {
            MediaScannerConnection.scanFile(appContext, arrayOf(item.path), null, null)
            return true
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val uri = resolveMediaUri(item) ?: return false
            return try {
                appContext.contentResolver.delete(uri, null, null) > 0
            } catch (_: Exception) {
                false
            }
        }
        return false
    }

    /**
     * Chunked AES-256-GCM encryption ("NXG5" magic + 512KB authenticated chunks)
     */
    private fun encryptChunkedGcm(src: InputStream, dst: File) {
        val dataKey = getOrCreateWrappedStreamKey()
        val buf = ByteArray(524288) // 512 KB chunks
        val rng = SecureRandom()
        DataOutputStream(FileOutputStream(dst).buffered()).use { dos ->
            dos.write(MAGIC_NXG5)
            while (true) {
                val n = src.read(buf)
                if (n <= 0) break
                val iv = ByteArray(12)
                rng.nextBytes(iv)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, dataKey, GCMParameterSpec(128, iv))
                val enc = cipher.doFinal(buf, 0, n)
                dos.writeInt(iv.size)
                dos.write(iv)
                dos.writeInt(enc.size)
                dos.write(enc)
            }
            dos.flush()
        }
    }

    fun getPlayableTempFile(item: VideoItem): File? {
        val vaultFileName = item.vaultFileName ?: return null
        val src = File(getVaultDir(), vaultFileName)
        if (!src.isFile) return null
        val ext = item.title.substringAfterLast('.', "mp4").let { ".$it" }
        val tmp = File(appContext.cacheDir, "vault_play_${UUID.randomUUID()}$ext")
        return if (decryptToFile(src, tmp)) tmp else {
            tmp.delete()
            null
        }
    }

    private fun decryptToFile(src: File, dst: File): Boolean {
        return try {
            FileInputStream(src).use { fis ->
                val magic = ByteArray(4)
                if (fis.read(magic) != 4) return false
                FileOutputStream(dst).buffered().use { fos ->
                    when {
                        magic.contentEquals(MAGIC_NXG5) -> {
                            val dataKey = getOrCreateWrappedStreamKey()
                            val dis = DataInputStream(fis.buffered())
                            while (dis.available() > 0) {
                                val ivLen = try { dis.readInt() } catch (_: Exception) { break }
                                val iv = ByteArray(ivLen)
                                dis.readFully(iv)
                                val encLen = dis.readInt()
                                val enc = ByteArray(encLen)
                                dis.readFully(enc)
                                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                                cipher.init(Cipher.DECRYPT_MODE, dataKey, GCMParameterSpec(128, iv))
                                fos.write(cipher.doFinal(enc))
                            }
                        }
                        magic.contentEquals(MAGIC_NXC1) -> {
                            val key = getLegacyCtrKey() ?: return false
                            val iv = ByteArray(16)
                            if (fis.read(iv) != 16) return false
                            val cipher = Cipher.getInstance("AES/CTR/NoPadding")
                            cipher.init(Cipher.DECRYPT_MODE, key, IvParameterSpec(iv))
                            CipherInputStream(fis, cipher).use { cis ->
                                cis.copyTo(fos, 262144)
                            }
                        }
                        magic.contentEquals(MAGIC_V3) -> {
                            val key = getOrCreateGcmKey()
                            val dis = DataInputStream(fis)
                            while (dis.available() > 0) {
                                val ivLen = dis.readUnsignedByte()
                                val iv = ByteArray(ivLen)
                                dis.readFully(iv)
                                val encLen = dis.readInt()
                                val enc = ByteArray(encLen)
                                dis.readFully(enc)
                                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                                fos.write(cipher.doFinal(enc))
                            }
                        }
                        else -> return false
                    }
                    fos.flush()
                }
            }
            dst.isFile && dst.length() > 0
        } catch (_: Exception) {
            false
        }
    }

    fun restoreFromVault(item: VideoItem): Boolean {
        val vaultFileName = item.vaultFileName ?: return false
        val src = File(getVaultDir(), vaultFileName)
        if (!src.isFile) return false
        val tempOut = File(appContext.cacheDir, "vault_restore_${UUID.randomUUID()}.tmp")
        if (!decryptToFile(src, tempOut)) {
            tempOut.delete()
            return false
        }
        return try {
            var restored = false
            val targetFile = File(item.path)
            if (!item.path.startsWith("content://")) {
                targetFile.parentFile?.mkdirs()
                try {
                    FileInputStream(tempOut).use { ins ->
                        FileOutputStream(targetFile).use { outs ->
                            ins.copyTo(outs, 262144)
                        }
                    }
                    MediaScannerConnection.scanFile(appContext, arrayOf(targetFile.absolutePath), null, null)
                    restored = targetFile.isFile && targetFile.length() > 0
                } catch (_: Exception) {
                    restored = false
                }
            }
            if (!restored && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = android.content.ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, item.title)
                    put(MediaStore.Video.Media.MIME_TYPE, item.mimeType ?: "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_MOVIES + "/NexaRestored")
                }
                val uri = appContext.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(tempOut).use { ins -> ins.copyTo(out, 262144) }
                    }
                    restored = true
                }
            }
            if (restored) {
                src.delete()
                removeMeta(vaultFileName)
            }
            restored
        } catch (_: Exception) {
            false
        } finally {
            tempOut.delete()
        }
    }

    fun deleteVaultItem(item: VideoItem) {
        val name = item.vaultFileName ?: return
        File(getVaultDir(), name).delete()
        File(getVaultDir(), "$name.hdr").delete()
        removeMeta(name)
    }

    private fun saveMeta(item: VideoItem, encName: String) {
        val arr = try { JSONArray(prefs.getString("vault_meta", "[]")) } catch (_: Exception) { JSONArray() }
        arr.put(JSONObject().apply {
            put("title", item.title)
            put("origPath", item.path)
            put("duration", item.durationMs)
            put("size", item.sizeBytes)
            put("date", System.currentTimeMillis() / 1000L)
            put("width", item.width)
            put("height", item.height)
            put("mime", item.mimeType ?: "video/mp4")
            put("vaultFile", encName)
        })
        prefs.edit().putString("vault_meta", arr.toString()).commit()
    }

    private fun removeMeta(encName: String) {
        try {
            val arr = JSONArray(prefs.getString("vault_meta", "[]"))
            val next = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (encName != o.optString("vaultFile")) next.put(o)
            }
            prefs.edit().putString("vault_meta", next.toString()).commit()
        } catch (_: Exception) {
        }
    }

    fun getVaultVideos(): List<VideoItem> {
        val list = mutableListOf<VideoItem>()
        try {
            val arr = JSONArray(prefs.getString("vault_meta", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val vFile = o.optString("vaultFile")
                if (File(getVaultDir(), vFile).isFile) {
                    list.add(
                        VideoItem(
                            id = null,
                            title = o.optString("title", "Private Video"),
                            path = o.optString("origPath"),
                            folderId = "vault",
                            folderName = "Private Vault",
                            durationMs = o.optLong("duration"),
                            sizeBytes = o.optLong("size"),
                            dateAddedSec = o.optLong("date"),
                            dateModifiedSec = o.optLong("date"),
                            width = o.optInt("width"),
                            height = o.optInt("height"),
                            isVaultItem = true,
                            vaultFileName = vFile,
                            mimeType = o.optString("mime", "video/mp4")
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    companion object {
        private const val PREF_NAME = "nexa_vault_prefs"
        private const val KEY_ALIAS = "NexaPlayVaultAESGCMv2"
        private val MAGIC_NXG5 = byteArrayOf('N'.code.toByte(), 'X'.code.toByte(), 'G'.code.toByte(), '5'.code.toByte())
        private val MAGIC_NXC1 = byteArrayOf('N'.code.toByte(), 'X'.code.toByte(), 'C'.code.toByte(), '1'.code.toByte())
        private val MAGIC_V3 = byteArrayOf('N'.code.toByte(), 'X'.code.toByte(), 'V'.code.toByte(), '3'.code.toByte())

        @Volatile
        private var instance: VaultManager? = null

        fun getInstance(context: Context): VaultManager {
            return instance ?: synchronized(this) {
                instance ?: VaultManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
