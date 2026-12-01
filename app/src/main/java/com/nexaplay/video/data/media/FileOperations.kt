package com.nexaplay.video.data.media

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.PrefsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class FileOpResult {
    data class Success(val message: String) : FileOpResult()
    data class NeedsDeleteConfirmation(val intentSender: IntentSender, val targets: List<VideoItem>) : FileOpResult()
    data class Error(val message: String) : FileOpResult()
}

object FileOperations {
    private val INVALID_FILENAME_CHARS = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|', '\u0000')

    fun validateFileName(rawName: String, originalTitle: String): Pair<String?, String?> {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return null to "Filename cannot be empty."
        if (trimmed.any { it in INVALID_FILENAME_CHARS }) {
            return null to "Filename contains invalid characters (/ \\ : * ? \" < > |)."
        }
        val origExt = originalTitle.substringAfterLast('.', "")
        val finalName = if (!trimmed.contains('.') && origExt.isNotEmpty()) {
            "$trimmed.$origExt"
        } else {
            trimmed
        }
        return finalName to null
    }

    suspend fun renameVideo(
        context: Context,
        prefs: PrefsRepository,
        video: VideoItem,
        requestedName: String
    ): FileOpResult = withContext(Dispatchers.IO) {
        val (validName, err) = validateFileName(requestedName, video.title)
        if (validName == null) return@withContext FileOpResult.Error(err ?: "Invalid filename.")
        if (validName == video.title) return@withContext FileOpResult.Success("Filename unchanged.")

        // SAF document rename
        if (video.isSafItem && !video.uriString.isNullOrBlank()) {
            return@withContext try {
                val uri = Uri.parse(video.uriString)
                val newUri = DocumentsContract.renameDocument(context.contentResolver, uri, validName)
                if (newUri != null) {
                    prefs.migrateRenamedVideo(video.stableKey, newUri.toString(), validName)
                    FileOpResult.Success("Renamed to $validName")
                } else {
                    FileOpResult.Error("Storage provider refused rename.")
                }
            } catch (e: Exception) {
                FileOpResult.Error("Rename failed: ${e.message ?: "permission denied"}")
            }
        }

        val oldFile = File(video.path)
        val parent = oldFile.parentFile
        if (parent != null) {
            val dest = File(parent, validName)
            if (dest.exists()) {
                return@withContext FileOpResult.Error("A file named \"$validName\" already exists.")
            }
            if (oldFile.exists() && oldFile.renameTo(dest)) {
                MediaScannerConnection.scanFile(context, arrayOf(video.path, dest.absolutePath), null, null)
                prefs.migrateRenamedVideo(video.path, dest.absolutePath, validName)
                return@withContext FileOpResult.Success("Renamed to $validName")
            }
        }

        // MediaStore DISPLAY_NAME fallback on Android 10+
        val idLong = video.id?.toLongOrNull()
        if (idLong != null) {
            try {
                val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, idLong)
                val cv = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, validName)
                }
                val updated = context.contentResolver.update(uri, cv, null, null)
                if (updated > 0) {
                    val newPath = parent?.let { File(it, validName).absolutePath } ?: video.path
                    prefs.migrateRenamedVideo(video.path, newPath, validName)
                    return@withContext FileOpResult.Success("Renamed to $validName")
                }
            } catch (_: Exception) {
            }
        }

        FileOpResult.Error("Cannot rename this file due to Android scoped storage restrictions.")
    }

    suspend fun deleteVideos(context: Context, videos: List<VideoItem>): FileOpResult = withContext(Dispatchers.IO) {
        if (videos.isEmpty()) return@withContext FileOpResult.Error("No videos selected.")
        var deletedCount = 0
        val pendingUris = mutableListOf<Uri>()
        val pendingTargets = mutableListOf<VideoItem>()

        for (v in videos) {
            if (v.isSafItem && !v.uriString.isNullOrBlank()) {
                val ok = try {
                    DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(v.uriString))
                } catch (_: Exception) { false }
                if (ok) deletedCount++
                continue
            }

            val f = File(v.path)
            if (f.isFile && f.delete()) {
                MediaScannerConnection.scanFile(context, arrayOf(v.path), null, null)
                deletedCount++
                continue
            }

            val uri = resolveShareableUri(context, v)
            if (uri != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pendingUris.add(uri)
                    pendingTargets.add(v)
                } else {
                    val rows = try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) { 0 }
                    if (rows > 0) deletedCount++
                }
            }
        }

        if (pendingUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return@withContext try {
                val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, pendingUris)
                FileOpResult.NeedsDeleteConfirmation(pendingIntent.intentSender, pendingTargets)
            } catch (e: Exception) {
                if (deletedCount > 0) FileOpResult.Success("Deleted $deletedCount video(s)")
                else FileOpResult.Error("Unable to request deletion: ${e.message ?: "permission error"}")
            }
        }

        if (deletedCount > 0) {
            FileOpResult.Success("Deleted $deletedCount video(s)")
        } else {
            FileOpResult.Error("Could not delete selected file(s). Storage permission denied.")
        }
    }

    fun resolveShareableUri(context: Context, video: VideoItem): Uri? {
        if (!video.uriString.isNullOrBlank()) return Uri.parse(video.uriString)
        val idLong = video.id?.toLongOrNull()
        if (idLong != null) {
            return ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, idLong)
        }
        val f = File(video.path)
        if (f.isFile) {
            return try {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
            } catch (_: Exception) { null }
        }
        return null
    }

    fun buildShareIntent(context: Context, videos: List<VideoItem>): Intent? {
        val uris = ArrayList(videos.mapNotNull { resolveShareableUri(context, it) })
        if (uris.isEmpty()) return null
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(intent, if (uris.size == 1) "Share Video" else "Share ${uris.size} Videos")
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getString(0)
                    if (!n.isNullOrBlank()) return n
                }
            }
        } catch (_: Exception) {
        }
        return uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: "Video"
    }
}
