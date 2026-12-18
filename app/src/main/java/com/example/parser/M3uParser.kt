package com.example.parser

import com.example.data.local.ChannelEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

data class ParsedM3uResult(
    val epgUrls: List<String>,
    val channels: List<ChannelEntity>
)

object M3uParser {

    const val UNCATEGORIZED_GROUP = "Genel / Kategorisiz"

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    fun parse(inputStream: InputStream, playlistId: Long): ParsedM3uResult {
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
        val channels = ArrayList<ChannelEntity>(256)
        val epgUrls = LinkedHashSet<String>()

        var pendingName = ""
        var pendingGroup = UNCATEGORIZED_GROUP
        var pendingTvgId = ""
        var pendingTvgName = ""
        var pendingTvgLogo = ""
        var pendingUserAgent: String? = null
        var pendingReferer: String? = null
        var hasPendingExtInf = false
        var orderIdx = 0

        reader.useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue

                when {
                    line.startsWith("#EXTM3U", ignoreCase = true) -> {
                        val attrs = extractAttributes(line)
                        val rawTvg = attrs["x-tvg-url"]
                            ?: attrs["url-tvg"]
                            ?: attrs["tvg-url"]
                        if (!rawTvg.isNullOrBlank()) {
                            rawTvg.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                .forEach { epgUrls.add(it) }
                        }
                    }

                    line.startsWith("#EXTINF:", ignoreCase = true) -> {
                        hasPendingExtInf = true
                        val commaIdx = findTitleCommaIndex(line)
                        val headerPart = if (commaIdx >= 0) line.substring(0, commaIdx) else line
                        val titlePart = if (commaIdx >= 0) line.substring(commaIdx + 1).trim() else ""

                        val attrs = extractAttributes(headerPart)
                        pendingTvgId = attrs["tvg-id"].orEmpty().trim()
                        pendingTvgName = attrs["tvg-name"].orEmpty().trim()
                        pendingTvgLogo = attrs["tvg-logo"].orEmpty().trim()

                        val groupRaw = attrs["group-title"].orEmpty().trim()
                        pendingGroup = if (groupRaw.isBlank()) UNCATEGORIZED_GROUP else groupRaw

                        (attrs["http-user-agent"])?.trim()?.trim('"', '\'')?.takeIf { it.isNotBlank() }?.let {
                            pendingUserAgent = it
                        }
                        (attrs["http-referrer"] ?: attrs["http-referer"])?.trim()?.trim('"', '\'')?.takeIf { it.isNotBlank() }?.let {
                            pendingReferer = it
                        }

                        pendingName = titlePart.ifBlank {
                            pendingTvgName.ifBlank { "Kanal ${orderIdx + 1}" }
                        }
                    }

                    line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = line.substringAfter(":").trim()
                        if (grp.isNotBlank()) {
                            pendingGroup = grp
                        }
                    }

                    line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        val opt = line.substringAfter(":").trim()
                        when {
                            opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                                pendingUserAgent = opt.substringAfter("=")
                                    .trim()
                                    .trim('"', '\'')
                                    .takeIf { it.isNotBlank() }
                            }
                            opt.startsWith("http-referrer=", ignoreCase = true) ||
                                opt.startsWith("http-referer=", ignoreCase = true) -> {
                                pendingReferer = opt.substringAfter("=")
                                    .trim()
                                    .trim('"', '\'')
                                    .takeIf { it.isNotBlank() }
                            }
                        }
                    }

                    line.startsWith("#") -> {
                        // Other M3U directives ignored safely
                    }

                    else -> {
                        // Stream URL or local path
                        val (cleanUrl, inlineUa, inlineRef) = parseInlinePipeHeaders(line)
                        if (cleanUrl.isNotBlank()) {
                            val finalName = if (hasPendingExtInf) pendingName else cleanUrl.substringAfterLast("/").ifBlank { "Yayın ${orderIdx + 1}" }
                            channels.add(
                                ChannelEntity(
                                    playlistId = playlistId,
                                    name = finalName,
                                    streamUrl = cleanUrl,
                                    groupTitle = pendingGroup.ifBlank { UNCATEGORIZED_GROUP },
                                    tvgId = pendingTvgId,
                                    tvgName = pendingTvgName,
                                    tvgLogo = pendingTvgLogo,
                                    userAgent = inlineUa ?: pendingUserAgent,
                                    referer = inlineRef ?: pendingReferer,
                                    orderIndex = orderIdx++
                                )
                            )
                        }
                        // Reset per-channel state
                        hasPendingExtInf = false
                        pendingName = ""
                        pendingGroup = UNCATEGORIZED_GROUP
                        pendingTvgId = ""
                        pendingTvgName = ""
                        pendingTvgLogo = ""
                        pendingUserAgent = null
                        pendingReferer = null
                    }
                }
            }
        }

        return ParsedM3uResult(
            epgUrls = epgUrls.toList(),
            channels = channels
        )
    }

    private fun extractAttributes(text: String): Map<String, String> {
        val map = HashMap<String, String>()
        for (match in attrRegex.findAll(text)) {
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2]
            map[key] = value
        }
        return map
    }

    private fun findTitleCommaIndex(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            val c = line[i]
            if (c == '"') {
                inQuotes = !inQuotes
            } else if (c == ',' && !inQuotes) {
                return i
            }
        }
        return -1
    }

    private fun parseInlinePipeHeaders(rawUrl: String): Triple<String, String?, String?> {
        val pipeIdx = rawUrl.indexOf('|')
        if (pipeIdx < 0) return Triple(rawUrl, null, null)
        val url = rawUrl.substring(0, pipeIdx).trim()
        val params = rawUrl.substring(pipeIdx + 1)
        var ua: String? = null
        var ref: String? = null
        params.split('&').forEach { pair ->
            val eqIdx = pair.indexOf('=')
            if (eqIdx > 0) {
                val k = pair.substring(0, eqIdx).trim().lowercase()
                val v = pair.substring(eqIdx + 1).trim()
                if (k == "user-agent" && v.isNotBlank()) ua = v
                if ((k == "referer" || k == "referrer") && v.isNotBlank()) ref = v
            }
        }
        return Triple(url, ua, ref)
    }
}
