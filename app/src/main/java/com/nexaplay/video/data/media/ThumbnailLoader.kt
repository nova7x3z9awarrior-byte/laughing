package com.nexaplay.video.data.media

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.nexaplay.video.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object ThumbnailLoader {
    private val maxCacheBytes = minOf(24 * 1024 * 1024, (Runtime.getRuntime().maxMemory() / 8L).toInt())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val thumbDispatcher = Dispatchers.IO.limitedParallelism(2)
    private val failedKeys = ConcurrentHashMap.newKeySet<String>()

    private val cache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun getCached(videoKey: String): Bitmap? = cache.get(videoKey)

    fun clearCache(context: Context) {
        cache.evictAll()
        failedKeys.clear()
        try {
            context.cacheDir.listFiles()?.forEach { f ->
                if (f.name.startsWith("thumb_") || f.name.startsWith("vault_play_") || f.name.startsWith("ext_")) {
                    f.delete()
                }
            }
        } catch (_: Exception) {
        }
    }

    fun cacheSizeKb(context: Context): Long {
        val memKb = cache.size() / 1024L
        val diskBytes = try {
            context.cacheDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
        } catch (_: Exception) { 0L }
        return memKb + (diskBytes / 1024L)
    }

    suspend fun loadThumbnail(context: Context, video: VideoItem): Bitmap? {
        if (video.isVaultItem) return null // Never expose private vault thumbnails in ordinary cache
        cache.get(video.stableKey)?.let { return it }
        if (failedKeys.contains(video.stableKey)) return null

        return withContext(thumbDispatcher) {
            cache.get(video.stableKey)?.let { return@withContext it }
            val appCtx = context.applicationContext
            var bmp: Bitmap? = null

            // 1. MediaStore loadThumbnail (Android Q+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && video.id != null) {
                val idLong = video.id.toLongOrNull()
                if (idLong != null) {
                    bmp = try {
                        val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, idLong)
                        appCtx.contentResolver.loadThumbnail(uri, Size(256, 144), null)
                    } catch (_: Exception) { null }
                }
            }

            // 2. Direct file ThumbnailUtils
            if (bmp == null && !video.path.startsWith("content://")) {
                bmp = try {
                    val file = File(video.path)
                    if (file.isFile) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            ThumbnailUtils.createVideoThumbnail(file, Size(256, 144), null)
                        } else {
                            @Suppress("DEPRECATION")
                            ThumbnailUtils.createVideoThumbnail(video.path, MediaStore.Images.Thumbnails.MINI_KIND)
                        }
                    } else null
                } catch (_: Exception) { null }
            }

            // 3. Content URI MediaMetadataRetriever fallback (SAF / SD Card)
            if (bmp == null && (!video.uriString.isNullOrBlank() || video.path.startsWith("content://"))) {
                val uri = Uri.parse(video.uriString ?: video.path)
                val mmr = MediaMetadataRetriever()
                bmp = try {
                    mmr.setDataSource(appCtx, uri)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        mmr.getScaledFrameAtTime(
                            1_000_000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            256,
                            144
                        )
                    } else {
                        mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                } catch (_: Exception) { null } finally {
                    try { mmr.release() } catch (_: Exception) {}
                }
            }

            if (bmp != null) {
                val scaled = downscaleIfNeeded(bmp, 256)
                cache.put(video.stableKey, scaled)
                scaled
            } else {
                failedKeys.add(video.stableKey)
                null
            }
        }
    }

    private fun downscaleIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val dstW = (w * ratio).toInt().coerceAtLeast(1)
        val dstH = (h * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, dstW, dstH, true)
        if (scaled !== src) src.recycle()
        return scaled
    }
}
