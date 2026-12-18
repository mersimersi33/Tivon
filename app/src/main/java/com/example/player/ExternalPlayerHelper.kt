package com.example.player

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

data class ExternalPlayerApp(
    val packageName: String,
    val appName: String
)

object ExternalPlayerHelper {

    fun queryInstalledVideoPlayers(context: Context): List<ExternalPlayerApp> {
        val pm = context.packageManager
        val probeIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("https://example.com/stream.mp4"), "video/*")
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(probeIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(probeIntent, 0)
        }

        return resolveInfos
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                ExternalPlayerApp(
                    packageName = info.activityInfo.packageName,
                    appName = info.loadLabel(pm).toString()
                )
            }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }

    fun openInExternalPlayer(
        context: Context,
        streamUrlOrPath: String,
        title: String,
        packageName: String? = null
    ): Boolean {
        val uri = resolvePlayableUri(context, streamUrlOrPath)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/*")
            putExtra("title", title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!packageName.isNullOrBlank()) {
                setPackage(packageName)
            }
        }

        return runCatching {
            if (!packageName.isNullOrBlank()) {
                context.startActivity(intent)
            } else {
                val chooser = Intent.createChooser(intent, "Harici Oynatıcı Seçin").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
            true
        }.getOrElse {
            // Fallback to chooser if target package failed or uninstalled
            if (!packageName.isNullOrBlank()) {
                openInExternalPlayer(context, streamUrlOrPath, title, null)
            } else {
                false
            }
        }
    }

    fun shareStreamLink(context: Context, title: String, streamUrl: String) {
        val shareText = if (title.isNotBlank()) {
            "$title\n$streamUrl"
        } else {
            streamUrl
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Tivon Yayın Linki: $title")
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Yayın Linkini Paylaş").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun resolvePlayableUri(context: Context, urlOrPath: String): Uri {
        if (urlOrPath.startsWith("/")) {
            val file = File(urlOrPath)
            if (file.exists()) {
                return FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
        }
        if (urlOrPath.startsWith("file://")) {
            val path = Uri.parse(urlOrPath).path
            if (!path.isNullOrBlank()) {
                val file = File(path)
                if (file.exists()) {
                    return FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                }
            }
        }
        return Uri.parse(urlOrPath)
    }
}
