package com.example.parser

import com.example.data.local.EpgChannelEntity
import com.example.data.local.EpgProgramEntity
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.BufferedInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream
import javax.xml.parsers.SAXParserFactory

data class ParsedEpgResult(
    val channels: List<EpgChannelEntity>,
    val programs: List<EpgProgramEntity>
)

object XmltvEpgParser {

    fun parse(rawStream: InputStream, playlistId: Long): ParsedEpgResult {
        val buffered = BufferedInputStream(rawStream, 16 * 1024)
        buffered.mark(4)
        val b0 = buffered.read()
        val b1 = buffered.read()
        buffered.reset()

        val stream: InputStream = if (b0 == 0x1F && b1 == 0x8B) {
            GZIPInputStream(buffered)
        } else {
            buffered
        }

        val epgChannels = ArrayList<EpgChannelEntity>(256)
        val epgPrograms = ArrayList<EpgProgramEntity>(2048)

        val nowMs = System.currentTimeMillis()
        val minKeepTimeMs = nowMs - 6L * 60L * 60L * 1000L // keep last 6 hours + upcoming
        val maxKeepTimeMs = nowMs + 7L * 24L * 60L * 60L * 1000L // keep up to 7 days ahead
        val dateParsers = createDateParsers()

        val handler = object : DefaultHandler() {
            private var inChannel = false
            private var inProgramme = false
            private var currentTag: String? = null
            private val textBuf = StringBuilder()

            private var channelId = ""
            private var channelDisplayName = ""
            private var channelIcon: String? = null

            private var progChannelId = ""
            private var progStartMs = 0L
            private var progStopMs = 0L
            private var progTitle = ""
            private var progDesc = ""
            private var progCategory = ""

            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                val tag = (localName?.takeIf { it.isNotEmpty() } ?: qName).orEmpty().lowercase(Locale.ROOT)
                currentTag = tag
                textBuf.setLength(0)

                when (tag) {
                    "channel" -> {
                        inChannel = true
                        channelId = attributes?.getValue("id").orEmpty().trim()
                        channelDisplayName = ""
                        channelIcon = null
                    }
                    "icon" -> {
                        if (inChannel) {
                            channelIcon = attributes?.getValue("src")?.trim()
                        }
                    }
                    "programme" -> {
                        inProgramme = true
                        progChannelId = attributes?.getValue("channel").orEmpty().trim()
                        val startRaw = attributes?.getValue("start").orEmpty().trim()
                        val stopRaw = attributes?.getValue("stop").orEmpty().trim()
                        progStartMs = parseXmltvDate(startRaw, dateParsers)
                        progStopMs = parseXmltvDate(stopRaw, dateParsers)
                        if (progStopMs <= progStartMs && progStartMs > 0L) {
                            progStopMs = progStartMs + 30L * 60L * 1000L
                        }
                        progTitle = ""
                        progDesc = ""
                        progCategory = ""
                    }
                }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
                textBuf.append(ch, start, length)
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val tag = (localName?.takeIf { it.isNotEmpty() } ?: qName).orEmpty().lowercase(Locale.ROOT)
                val text = textBuf.toString().trim()

                if (text.isNotEmpty()) {
                    if (inChannel && tag == "display-name" && channelDisplayName.isEmpty()) {
                        channelDisplayName = text
                    } else if (inProgramme) {
                        when (tag) {
                            "title" -> if (progTitle.isEmpty()) progTitle = text
                            "desc" -> if (progDesc.isEmpty()) progDesc = text
                            "category" -> if (progCategory.isEmpty()) progCategory = text
                        }
                    }
                }

                when (tag) {
                    "channel" -> {
                        if (inChannel && channelId.isNotEmpty()) {
                            val disp = channelDisplayName.ifBlank { channelId }
                            epgChannels.add(
                                EpgChannelEntity(
                                    playlistId = playlistId,
                                    epgChannelId = channelId,
                                    displayName = disp,
                                    normalizedName = normalizeChannelKey(disp),
                                    iconUrl = channelIcon
                                )
                            )
                        }
                        inChannel = false
                    }
                    "programme" -> {
                        if (inProgramme &&
                            progChannelId.isNotEmpty() &&
                            progTitle.isNotEmpty() &&
                            progStartMs > 0L &&
                            progStopMs >= minKeepTimeMs &&
                            progStartMs <= maxKeepTimeMs
                        ) {
                            epgPrograms.add(
                                EpgProgramEntity(
                                    playlistId = playlistId,
                                    epgChannelId = progChannelId,
                                    title = progTitle,
                                    description = progDesc,
                                    category = progCategory,
                                    startTimeMs = progStartMs,
                                    stopTimeMs = progStopMs
                                )
                            )
                        }
                        inProgramme = false
                    }
                }
                currentTag = null
                textBuf.setLength(0)
            }
        }

        stream.use {
            val saxFactory = SAXParserFactory.newInstance()
            saxFactory.isNamespaceAware = false
            saxFactory.newSAXParser().parse(it, handler)
        }

        return ParsedEpgResult(channels = epgChannels, programs = epgPrograms)
    }

    fun normalizeChannelKey(value: String): String {
        return value.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]"), "")
    }

    private fun createDateParsers(): List<SimpleDateFormat> {
        return listOf(
            SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US),
            SimpleDateFormat("yyyyMMddHHmmssZ", Locale.US),
            SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            },
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            },
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
        )
    }

    fun parseXmltvDate(raw: String, parsers: List<SimpleDateFormat> = createDateParsers()): Long {
        if (raw.isBlank()) return 0L
        val cleaned = raw.trim()
        for (fmt in parsers) {
            try {
                val parsed = fmt.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next format
            }
        }
        return 0L
    }
}
