package com.example.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File

enum class StorageVolumeType {
    INTERNAL,
    SD_CARD,
    USB_OTG,
    SAF_TREE,
    RECORDINGS
}

data class StorageUnit(
    val id: String,
    val label: String,
    val subtitle: String,
    val type: StorageVolumeType,
    val filePath: String? = null,
    val safTreeUri: String? = null,
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L
)

data class StorageEntry(
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val filePath: String? = null,
    val contentUri: Uri? = null,
    val mimeType: String? = null
) {
    val extension: String
        get() = name.substringAfterLast('.', "").lowercase()

    val isPlaylistFile: Boolean
        get() = !isDirectory && (extension == "m3u" || extension == "m3u8")

    val isMediaFile: Boolean
        get() = !isDirectory && extension in MEDIA_EXTENSIONS

    companion object {
        val MEDIA_EXTENSIONS = setOf(
            "mp4", "mkv", "ts", "avi", "mov", "flv", "webm", "wmv", "m4v", "3gp",
            "mp3", "aac", "flac", "ogg", "wav", "m4a"
        )
    }
}

object StorageManagerHelper {

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun createAllFilesAccessIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
    }

    fun getRecordingsDirectory(context: Context): File {
        val publicMovies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val candidate = File(publicMovies, "Tivon_Kayitlar")
        return if (hasAllFilesAccess() && (candidate.exists() || candidate.mkdirs())) {
            candidate
        } else {
            File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "Tivon_Kayitlar").apply {
                if (!exists()) mkdirs()
            }
        }
    }

    fun discoverStorageUnits(context: Context, safTreeUris: Set<String>): List<StorageUnit> {
        val units = mutableListOf<StorageUnit>()
        val seenPaths = HashSet<String>()

        // 1. Tivon Kayıtları quick shortcut
        val recDir = getRecordingsDirectory(context)
        val recStats = readStatFs(recDir)
        units.add(
            StorageUnit(
                id = "recordings",
                label = "Tivon Ekran Kayıtları",
                subtitle = recDir.absolutePath,
                type = StorageVolumeType.RECORDINGS,
                filePath = recDir.absolutePath,
                totalBytes = recStats.first,
                freeBytes = recStats.second
            )
        )

        // 2. StorageManager / StorageVolume API (Dahili, SD Kart, USB OTG)
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (sm != null) {
            val volumes = sm.storageVolumes
            for ((index, vol) in volumes.withIndex()) {
                val dir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    vol.directory
                } else {
                    if (vol.isPrimary) Environment.getExternalStorageDirectory() else null
                }

                val desc = vol.getDescription(context) ?: "Depolama ${index + 1}"
                val isPrimary = vol.isPrimary
                val isRemovable = vol.isRemovable

                val type = when {
                    isPrimary -> StorageVolumeType.INTERNAL
                    desc.contains("usb", ignoreCase = true) ||
                        desc.contains("otg", ignoreCase = true) -> StorageVolumeType.USB_OTG
                    isRemovable -> StorageVolumeType.SD_CARD
                    else -> StorageVolumeType.INTERNAL
                }

                val label = when (type) {
                    StorageVolumeType.INTERNAL -> "Dahili Depolama"
                    StorageVolumeType.SD_CARD -> "Harici SD Kart ($desc)"
                    StorageVolumeType.USB_OTG -> "USB OTG Bellek ($desc)"
                    else -> desc
                }

                if (dir != null && seenPaths.add(dir.absolutePath)) {
                    val (total, free) = readStatFs(dir)
                    units.add(
                        StorageUnit(
                            id = "vol_${vol.uuid ?: index}",
                            label = label,
                            subtitle = dir.absolutePath,
                            type = type,
                            filePath = dir.absolutePath,
                            totalBytes = total,
                            freeBytes = free
                        )
                    )
                }
            }
        }

        // Fallback if primary internal storage wasn't added
        val internalRoot = Environment.getExternalStorageDirectory()
        if (seenPaths.add(internalRoot.absolutePath)) {
            val (total, free) = readStatFs(internalRoot)
            units.add(
                StorageUnit(
                    id = "internal_fallback",
                    label = "Dahili Depolama",
                    subtitle = internalRoot.absolutePath,
                    type = StorageVolumeType.INTERNAL,
                    filePath = internalRoot.absolutePath,
                    totalBytes = total,
                    freeBytes = free
                )
            )
        }

        // 3. Persistent SAF Tree URIs (SD Card / USB OTG granted via ACTION_OPEN_DOCUMENT_TREE)
        for (uriStr in safTreeUris) {
            val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: continue
            val doc = DocumentFile.fromTreeUri(context, uri)
            if (doc != null && doc.exists()) {
                units.add(
                    StorageUnit(
                        id = "saf_${uriStr.hashCode()}",
                        label = "Harici / SAF: ${doc.name ?: "Klasör"}",
                        subtitle = uri.lastPathSegment ?: uriStr,
                        type = StorageVolumeType.SAF_TREE,
                        safTreeUri = uriStr
                    )
                )
            }
        }

        return units
    }

    fun listFileEntries(directoryPath: String, showHidden: Boolean): List<StorageEntry> {
        val dir = File(directoryPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val files = dir.listFiles() ?: return emptyList()
        return files.asSequence()
            .filter { showHidden || !it.name.startsWith(".") }
            .map { f ->
                StorageEntry(
                    name = f.name,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) 0L else f.length(),
                    lastModifiedMs = f.lastModified(),
                    filePath = f.absolutePath,
                    contentUri = Uri.fromFile(f)
                )
            }
            .sortedWith(compareBy<StorageEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .toList()
    }

    fun listSafEntries(context: Context, treeOrFolderUri: Uri, showHidden: Boolean): List<StorageEntry> {
        val doc = DocumentFile.fromTreeUri(context, treeOrFolderUri) ?: return emptyList()
        return doc.listFiles().asSequence()
            .filter { file ->
                val name = file.name.orEmpty()
                name.isNotEmpty() && (showHidden || !name.startsWith("."))
            }
            .map { f ->
                StorageEntry(
                    name = f.name ?: "Adsız",
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) 0L else f.length(),
                    lastModifiedMs = f.lastModified(),
                    contentUri = f.uri,
                    mimeType = f.type
                )
            }
            .sortedWith(compareBy<StorageEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .toList()
    }

    fun listSafChildrenFromDocument(folderDoc: DocumentFile, showHidden: Boolean): List<StorageEntry> {
        return folderDoc.listFiles().asSequence()
            .filter { file ->
                val name = file.name.orEmpty()
                name.isNotEmpty() && (showHidden || !name.startsWith("."))
            }
            .map { f ->
                StorageEntry(
                    name = f.name ?: "Adsız",
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) 0L else f.length(),
                    lastModifiedMs = f.lastModified(),
                    contentUri = f.uri,
                    mimeType = f.type
                )
            }
            .sortedWith(compareBy<StorageEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .toList()
    }

    fun renameEntry(context: Context, entry: StorageEntry, newName: String): Boolean {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return false
        if (entry.filePath != null) {
            val file = File(entry.filePath)
            val dest = File(file.parentFile, cleanName)
            return runCatching { file.renameTo(dest) }.getOrDefault(false)
        }
        val uri = entry.contentUri ?: return false
        val doc = DocumentFile.fromSingleUri(context, uri) ?: return false
        return runCatching { doc.renameTo(cleanName) }.getOrDefault(false)
    }

    fun deleteEntry(context: Context, entry: StorageEntry): Boolean {
        if (entry.filePath != null) {
            return runCatching { File(entry.filePath).deleteRecursively() }.getOrDefault(false)
        }
        val uri = entry.contentUri ?: return false
        val doc = DocumentFile.fromSingleUri(context, uri) ?: return false
        return runCatching { doc.delete() }.getOrDefault(false)
    }

    fun createShareIntent(context: Context, entry: StorageEntry): Intent? {
        val shareUri: Uri = when {
            entry.filePath != null -> {
                val file = File(entry.filePath)
                if (!file.exists()) return null
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            entry.contentUri != null -> entry.contentUri
            else -> return null
        }
        val mime = entry.mimeType ?: when {
            entry.isPlaylistFile -> "audio/x-mpegurl"
            entry.isMediaFile -> "video/*"
            else -> "*/*"
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format("%.2f GB", bytes / gb)
            bytes >= mb -> String.format("%.1f MB", bytes / mb)
            bytes >= kb -> String.format("%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    private fun readStatFs(dir: File): Pair<Long, Long> {
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            stat.totalBytes to stat.availableBytes
        }.getOrDefault(0L to 0L)
    }
}
