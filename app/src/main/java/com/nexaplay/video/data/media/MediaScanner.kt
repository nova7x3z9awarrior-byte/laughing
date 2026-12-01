package com.nexaplay.video.data.media

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.PrefsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FilenameFilter
import kotlin.coroutines.coroutineContext

data class ScanOutput(
    val videos: List<VideoItem>,
    val folders: List<FolderItem>,
    val fromCache: Boolean = false,
    val permissionDenied: Boolean = false
)

class MediaScanner(
    private val context: Context,
    private val prefs: PrefsRepository
) {
    private val appContext = context.applicationContext
    private val cacheFile = File(appContext.filesDir, "library_cache_v4.json")

    fun hasMediaPermission(): Boolean {
        return when {
            Build.VERSION.SDK_INT >= 34 -> {
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
            }
            Build.VERSION.SDK_INT >= 33 -> {
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            }
            else -> {
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
        }
    }

    suspend fun updateCache(videos: List<VideoItem>) = withContext(Dispatchers.IO) {
        saveCache(videos)
    }

    fun buildFoldersPublic(videos: List<VideoItem>): List<FolderItem> = buildFolders(videos)

    suspend fun loadCached(): ScanOutput = withContext(Dispatchers.IO) {
        if (!cacheFile.isFile) return@withContext ScanOutput(emptyList(), emptyList(), fromCache = true)
        return@withContext try {
            val raw = cacheFile.readText(Charsets.UTF_8)
            val arr = JSONArray(raw)
            val snap = prefs.settings.value
            val videos = mutableListOf<VideoItem>()
            for (i in 0 until arr.length()) {
                coroutineContext.ensureActive()
                val o = arr.getJSONObject(i)
                val v = VideoItem(
                    id = o.optString("id").takeIf { it.isNotEmpty() },
                    title = o.optString("t"),
                    path = o.optString("p"),
                    uriString = o.optString("u").takeIf { it.isNotEmpty() },
                    folderId = o.optString("fid"),
                    folderName = o.optString("fn"),
                    durationMs = o.optLong("d"),
                    sizeBytes = o.optLong("s"),
                    dateAddedSec = o.optLong("da"),
                    dateModifiedSec = o.optLong("dm"),
                    width = o.optInt("w"),
                    height = o.optInt("h"),
                    hasSubtitle = o.optBoolean("sub"),
                    isSafItem = o.optBoolean("saf"),
                    mimeType = o.optString("mt").takeIf { it.isNotEmpty() }
                )
                if (!isExcludedOrHidden(v.folderId, v.folderName, v.title, snap.excludedFolders, snap.showHiddenFiles)) {
                    videos.add(v)
                }
            }
            ScanOutput(videos, buildFolders(videos), fromCache = true)
        } catch (_: Exception) {
            ScanOutput(emptyList(), emptyList(), fromCache = true)
        }
    }

    suspend fun scanLibrary(
        onProgress: (suspend (ScanOutput) -> Unit)? = null
    ): ScanOutput = withContext(Dispatchers.IO) {
        val snap = prefs.settings.value
        val hasPerm = hasMediaPermission()
        val hasSaf = snap.safFolderUris.isNotEmpty()
        if (!hasPerm && !hasSaf) {
            val cached = loadCached()
            return@withContext cached.copy(permissionDenied = true)
        }

        val scanned = mutableListOf<VideoItem>()
        val seenKeys = HashSet<String>()
        val seenNameSize = HashSet<String>()

        if (hasPerm) {
            scanMediaStore(snap.excludedFolders, snap.showHiddenFiles, scanned, seenKeys, seenNameSize)
            if (hasSaf && onProgress != null && scanned.isNotEmpty()) {
                val snapshot = scanned.toList()
                onProgress(
                    ScanOutput(
                        videos = snapshot,
                        folders = buildFolders(snapshot),
                        fromCache = false,
                        permissionDenied = false
                    )
                )
            }
        }
        if (hasSaf) {
            scanSafTrees(snap.safFolderUris, snap.excludedFolders, snap.showHiddenFiles, scanned, seenKeys, seenNameSize)
        }

        coroutineContext.ensureActive()
        saveCache(scanned)

        val sevenDaysAgoSec = System.currentTimeMillis() / 1000L - 604800L
        val recentByTimestamp = scanned.filter { it.dateAddedSec >= sevenDaysAgoSec }.map { it.stableKey }
        prefs.updateDiscoveredVideos(scanned.map { it.stableKey }, recentByTimestamp)

        ScanOutput(
            videos = scanned,
            folders = buildFolders(scanned),
            fromCache = false,
            permissionDenied = false
        )
    }

    private suspend fun scanMediaStore(
        excluded: Set<String>,
        showHidden: Boolean,
        out: MutableList<VideoItem>,
        seenKeys: HashSet<String>,
        seenNameSize: HashSet<String>
    ) {
        val projList = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projList.add(MediaStore.Video.Media.RELATIVE_PATH)
        }
        val proj = projList.toTypedArray()

        // Cache subtitle files once per directory instead of calling listFiles() per video row
        val dirSubtitleCache = HashMap<String, List<Pair<String, String>>>()

        try {
            appContext.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                proj,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val iId = c.getColumnIndex(MediaStore.Video.Media._ID)
                val iName = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val iData = c.getColumnIndex(MediaStore.Video.Media.DATA)
                val iDur = c.getColumnIndex(MediaStore.Video.Media.DURATION)
                val iSize = c.getColumnIndex(MediaStore.Video.Media.SIZE)
                val iAdded = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val iMod = c.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val iBucketId = c.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                val iBucketName = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val iWidth = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val iHeight = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val iMime = c.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val iRelPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1

                while (c.moveToNext()) {
                    coroutineContext.ensureActive()
                    val rawId = if (iId >= 0) c.getLong(iId) else -1L
                    val path = if (iData >= 0) c.getString(iData)?.takeIf { it.isNotBlank() } else null
                    val contentUri = if (rawId >= 0) {
                        ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, rawId).toString()
                    } else null
                    val stablePath = path ?: contentUri ?: continue
                    val fileObj = if (path != null) File(path) else null
                    if (stablePath.contains("/.NexaVault/") || stablePath.contains("/files/vault/")) continue

                    val relPath = if (iRelPath >= 0) c.getString(iRelPath)?.trim('/') else null
                    val title = (if (iName >= 0) c.getString(iName) else null)?.takeIf { it.isNotBlank() }
                        ?: fileObj?.name ?: "Video"
                    val folderName = (if (iBucketName >= 0) c.getString(iBucketName) else null)?.takeIf { it.isNotBlank() }
                        ?: fileObj?.parentFile?.name
                        ?: relPath?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                        ?: "Internal Storage"
                    val parentPath = fileObj?.parent ?: relPath ?: ""
                    val bucketId = if (iBucketId >= 0) c.getString(iBucketId) else null
                    val folderId = if (parentPath.isNotEmpty()) "dir:$parentPath" else "bucket:${bucketId ?: folderName}"

                    if (isExcludedOrHidden(folderId, folderName, title, excluded, showHidden)) continue
                    if (!seenKeys.add(stablePath)) continue

                    val sizeBytes = if (iSize >= 0) c.getLong(iSize) else 0L
                    if (sizeBytes > 0L) {
                        seenNameSize.add("${title.lowercase()}|$sizeBytes")
                    }

                    val matchingSubs = if (path != null && fileObj != null) {
                        findMatchingSubtitlesCached(fileObj, dirSubtitleCache)
                    } else emptyList()

                    out.add(
                        VideoItem(
                            id = if (rawId >= 0) rawId.toString() else null,
                            title = title,
                            path = stablePath,
                            uriString = contentUri,
                            folderId = folderId,
                            folderName = folderName,
                            durationMs = if (iDur >= 0) c.getLong(iDur) else 0L,
                            sizeBytes = sizeBytes,
                            dateAddedSec = if (iAdded >= 0) c.getLong(iAdded) else 0L,
                            dateModifiedSec = if (iMod >= 0) c.getLong(iMod) else 0L,
                            width = if (iWidth >= 0) c.getInt(iWidth) else 0,
                            height = if (iHeight >= 0) c.getInt(iHeight) else 0,
                            hasSubtitle = matchingSubs.isNotEmpty(),
                            matchedSubtitlePaths = matchingSubs,
                            isVaultItem = false,
                            isSafItem = false,
                            mimeType = if (iMime >= 0) c.getString(iMime) else "video/*"
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun findMatchingSubtitlesCached(
        videoFile: File,
        cache: HashMap<String, List<Pair<String, String>>>
    ): List<String> {
        val parent = videoFile.parentFile ?: return emptyList()
        val parentKey = parent.absolutePath
        val subEntries = cache.getOrPut(parentKey) {
            if (!parent.isDirectory) {
                emptyList()
            } else {
                try {
                    val files = parent.listFiles(FilenameFilter { _, name ->
                        val ext = name.substringAfterLast('.', "").lowercase()
                        ext in SUBTITLE_EXT_SET
                    })
                    files?.mapNotNull { f ->
                        if (f.isFile) f.nameWithoutExtension.lowercase() to f.absolutePath else null
                    } ?: emptyList()
                } catch (_: Exception) {
                    emptyList()
                }
            }
        }
        if (subEntries.isEmpty()) return emptyList()
        val baseLower = videoFile.nameWithoutExtension.lowercase()
        val prefixLower = "$baseLower."
        return subEntries.mapNotNull { (candBase, absPath) ->
            if (candBase == baseLower || candBase.startsWith(prefixLower)) absPath else null
        }.sorted()
    }

    private suspend fun scanSafTrees(
        treeUris: List<String>,
        excluded: Set<String>,
        showHidden: Boolean,
        out: MutableList<VideoItem>,
        seenKeys: HashSet<String>,
        seenNameSize: HashSet<String>
    ) {
        for (uriStr in treeUris) {
            coroutineContext.ensureActive()
            try {
                val treeUri = Uri.parse(uriStr)
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val rootName = rootDocId.substringAfterLast(':').substringAfterLast('/').ifEmpty { "Selected Folder" }
                val folderId = "saf:$uriStr"
                if (isExcludedOrHidden(folderId, rootName, "", excluded, showHidden)) continue
                traverseSafDoc(treeUri, rootDocId, folderId, rootName, excluded, showHidden, out, seenKeys, seenNameSize, 0)
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun traverseSafDoc(
        treeUri: Uri,
        docId: String,
        folderId: String,
        folderName: String,
        excluded: Set<String>,
        showHidden: Boolean,
        out: MutableList<VideoItem>,
        seenKeys: HashSet<String>,
        seenNameSize: HashSet<String>,
        depth: Int
    ) {
        coroutineContext.ensureActive()
        if (depth > 6) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val proj = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        try {
            appContext.contentResolver.query(childrenUri, proj, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    coroutineContext.ensureActive()
                    val childId = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    val size = c.getLong(3)
                    val modifiedSec = c.getLong(4) / 1000L

                    if (!showHidden && name.startsWith(".")) continue
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val subFolderId = "saf:$treeUri#$childId"
                        if (!isExcludedOrHidden(subFolderId, name, "", excluded, showHidden)) {
                            traverseSafDoc(treeUri, childId, subFolderId, name, excluded, showHidden, out, seenKeys, seenNameSize, depth + 1)
                        }
                    } else if (mime.startsWith("video/") || isVideoExtension(name)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId).toString()
                        val nameSizeKey = if (size > 0L) "${name.lowercase()}|$size" else null
                        val dupFromMediaStore = nameSizeKey != null && seenNameSize.contains(nameSizeKey)
                        if (!dupFromMediaStore && seenKeys.add(docUri)) {
                            if (nameSizeKey != null) seenNameSize.add(nameSizeKey)
                            out.add(
                                VideoItem(
                                    id = null,
                                    title = name,
                                    path = docUri,
                                    uriString = docUri,
                                    folderId = folderId,
                                    folderName = folderName,
                                    durationMs = 0L,
                                    sizeBytes = size,
                                    dateAddedSec = modifiedSec,
                                    dateModifiedSec = modifiedSec,
                                    isSafItem = true,
                                    mimeType = mime.ifEmpty { "video/*" }
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun isExcludedOrHidden(
        folderId: String,
        folderName: String,
        fileName: String,
        excluded: Set<String>,
        showHidden: Boolean
    ): Boolean {
        if (excluded.contains(folderId) || excluded.contains(folderName)) return true
        if (!showHidden) {
            if (folderName.startsWith(".") || fileName.startsWith(".")) return true
            if (folderId.contains("/.")) return true
        }
        return false
    }

    private fun buildFolders(videos: List<VideoItem>): List<FolderItem> {
        val grouped = LinkedHashMap<String, MutableList<VideoItem>>()
        val names = LinkedHashMap<String, String>()
        val isSafMap = LinkedHashMap<String, Boolean>()
        for (v in videos) {
            grouped.getOrPut(v.folderId) { mutableListOf() }.add(v)
            names[v.folderId] = v.folderName
            isSafMap[v.folderId] = v.isSafItem
        }
        return grouped.map { (fid, list) ->
            val firstPath = list.firstOrNull()?.path ?: ""
            val folderPath = if (fid.startsWith("dir:")) fid.removePrefix("dir:") else File(firstPath).parent ?: firstPath
            FolderItem(
                id = fid,
                name = names[fid] ?: "Folder",
                path = folderPath,
                videos = list,
                isSafFolder = isSafMap[fid] == true
            )
        }
    }

    private fun saveCache(videos: List<VideoItem>) {
        try {
            val arr = JSONArray()
            for (v in videos) {
                arr.put(JSONObject().apply {
                    putOpt("id", v.id)
                    put("t", v.title)
                    put("p", v.path)
                    putOpt("u", v.uriString)
                    put("fid", v.folderId)
                    put("fn", v.folderName)
                    put("d", v.durationMs)
                    put("s", v.sizeBytes)
                    put("da", v.dateAddedSec)
                    put("dm", v.dateModifiedSec)
                    put("w", v.width)
                    put("h", v.height)
                    put("sub", v.hasSubtitle)
                    put("saf", v.isSafItem)
                    putOpt("mt", v.mimeType)
                })
            }
            val tmp = File(appContext.filesDir, "library_cache_v4.json.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            tmp.renameTo(cacheFile)
        } catch (_: Exception) {
        }
    }

    companion object {
        private val VIDEO_EXTS = setOf(
            "mp4", "mkv", "avi", "mov", "m4v", "3gp", "webm", "flv",
            "ts", "m2ts", "mts", "vob", "mpg", "mpeg", "wmv", "asf", "divx"
        )
        val SUBTITLE_EXTS = listOf("srt", "ass", "ssa", "vtt", "sub", "smi", "sami", "ttml", "txt")
        private val SUBTITLE_EXT_SET = SUBTITLE_EXTS.toSet()

        fun isVideoExtension(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in VIDEO_EXTS
        }

        fun findMatchingSubtitles(videoPath: String): List<String> {
            val file = File(videoPath)
            val parent = file.parentFile ?: return emptyList()
            if (!parent.isDirectory) return emptyList()
            val baseName = file.nameWithoutExtension
            val matches = mutableListOf<String>()
            try {
                parent.listFiles(FilenameFilter { _, name ->
                    name.substringAfterLast('.', "").lowercase() in SUBTITLE_EXT_SET
                })?.forEach { candidate ->
                    if (candidate.isFile) {
                        val candBase = candidate.nameWithoutExtension
                        if (candBase.equals(baseName, ignoreCase = true) ||
                            candBase.startsWith("$baseName.", ignoreCase = true)
                        ) {
                            matches.add(candidate.absolutePath)
                        }
                    }
                }
            } catch (_: Exception) {
            }
            return matches.sorted()
        }
    }
}
