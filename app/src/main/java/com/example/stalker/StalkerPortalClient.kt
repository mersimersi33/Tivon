package com.example.stalker

import android.net.Uri
import com.example.data.local.ChannelEntity
import com.example.parser.M3uParser
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class StalkerPortalConfig(
    val portalUrl: String,
    val macAddress: String,
    val timezone: String = "Europe/Istanbul"
)

data class StalkerPortalInfo(
    val portalEndpoint: String,
    val token: String,
    val expiryDate: String? = null,
    val accountStatus: String? = null
)

data class StalkerLoadResult(
    val info: StalkerPortalInfo,
    val channels: List<ChannelEntity>
)

object StalkerPortalClient {

    const val SOURCE_TYPE_STALKER = "STALKER"
    const val STALKER_STREAM_PREFIX = "stalker_stream://"
    const val MAG_USER_AGENT =
        "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun normalizeMacAddress(raw: String): String {
        val hex = raw.trim()
            .uppercase(Locale.US)
            .replace(Regex("[^0-9A-F]"), "")
        if (hex.length != 12) return raw.trim().uppercase(Locale.US)
        return hex.chunked(2).joinToString(":")
    }

    fun isValidMacAddress(mac: String): Boolean {
        val normalized = normalizeMacAddress(mac)
        return Regex("^([0-9A-F]{2}:){5}[0-9A-F]{2}$").matches(normalized)
    }

    fun buildSourceUri(config: StalkerPortalConfig): String {
        val mac = normalizeMacAddress(config.macAddress)
        val portal = config.portalUrl.trim()
        return "stalker://portal?url=${enc(portal)}&mac=${enc(mac)}&tz=${enc(config.timezone)}"
    }

    fun parseSourceUri(sourceUri: String): StalkerPortalConfig? {
        if (!sourceUri.startsWith("stalker://")) return null
        val params = parseQueryParams(sourceUri)
        val url = params["url"]?.takeIf { it.isNotBlank() } ?: return null
        val mac = params["mac"]?.takeIf { it.isNotBlank() } ?: return null
        val tz = params["tz"]?.takeIf { it.isNotBlank() } ?: "Europe/Istanbul"
        return StalkerPortalConfig(
            portalUrl = url,
            macAddress = normalizeMacAddress(mac),
            timezone = tz
        )
    }

    fun buildChannelStreamRef(
        portalEndpoint: String,
        macAddress: String,
        rawCmd: String,
        fallbackDirectUrl: String
    ): String {
        return "${STALKER_STREAM_PREFIX}play?ep=${enc(portalEndpoint)}&mac=${enc(normalizeMacAddress(macAddress))}&cmd=${enc(rawCmd)}&fb=${enc(fallbackDirectUrl)}"
    }

    fun isStalkerStreamRef(url: String): Boolean = url.startsWith(STALKER_STREAM_PREFIX)

    fun extractFallbackUrl(streamUrl: String): String {
        if (!isStalkerStreamRef(streamUrl)) return streamUrl
        val params = parseQueryParams(streamUrl)
        return params["fb"].orEmpty().ifBlank { cleanStreamCmd(params["cmd"].orEmpty()) }
    }

    fun cleanStreamCmd(rawCmd: String): String {
        var cleaned = rawCmd.trim()
        val prefixes = listOf("ffmpeg ", "ffrt ", "ffrt2 ", "ffrt3 ", "ffrt4 ", "auto ")
        for (p in prefixes) {
            if (cleaned.startsWith(p, ignoreCase = true)) {
                cleaned = cleaned.substring(p.length).trim()
                break
            }
        }
        return cleaned
    }

    fun candidateEndpoints(portalUrl: String): List<String> {
        val raw = portalUrl.trim().trimEnd('/')
        if (raw.isEmpty()) return emptyList()
        val withScheme = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) {
            raw
        } else {
            "http://$raw"
        }

        val candidates = LinkedHashSet<String>()
        if (withScheme.endsWith(".php", ignoreCase = true)) {
            candidates.add(withScheme)
            return candidates.toList()
        }

        val base = when {
            withScheme.endsWith("/c", ignoreCase = true) -> withScheme.dropLast(2).trimEnd('/')
            withScheme.endsWith("/portal", ignoreCase = true) -> withScheme.dropLast(7).trimEnd('/')
            else -> withScheme
        }

        candidates.add("$base/portal.php")
        candidates.add("$base/server/load.php")
        candidates.add("$base/stalker_portal/server/load.php")
        candidates.add("$withScheme/portal.php")
        candidates.add("$withScheme/server/load.php")
        return candidates.toList()
    }

    fun loadPortalChannels(
        config: StalkerPortalConfig,
        playlistId: Long
    ): StalkerLoadResult {
        val mac = normalizeMacAddress(config.macAddress)
        if (!isValidMacAddress(mac)) {
            error("Geçersiz MAC adresi formatı (Örnek: 00:1A:79:XX:XX:XX)")
        }

        val endpoints = candidateEndpoints(config.portalUrl)
        if (endpoints.isEmpty()) {
            error("Geçerli bir Stalker Portal adresi giriniz.")
        }

        var workingEndpoint: String? = null
        var token: String? = null
        var lastError: Throwable? = null

        for (ep in endpoints) {
            val attempt = runCatching { performHandshake(ep, mac, config.timezone) }
            if (attempt.isSuccess) {
                workingEndpoint = ep
                token = attempt.getOrNull()
                if (!token.isNullOrBlank()) break
            } else {
                lastError = attempt.exceptionOrNull()
            }
        }

        val endpoint = workingEndpoint ?: throw (lastError ?: IllegalStateException("Portal sunucusuna bağlanılamadı."))
        val activeToken = token?.takeIf { it.isNotBlank() }
            ?: error("Stalker oturum anahtarı (token) alınamadı.")

        // Authenticate profile (some portals require get_profile before itv calls)
        val profileJson = runCatching {
            executePortalCall(
                endpoint = endpoint,
                mac = mac,
                timezone = config.timezone,
                token = activeToken,
                query = "type=stb&action=get_profile&hd=1&ver=ImageDescription%3A+0.2.18-r14-pub-250%3B&num_banks=2&sn=0000000000000&stb_type=MAG250&client_type=STB&image_version=218&auth_second_step=1&hw_version=1.7-BD-00&not_valid_token=0&JsHttpRequest=1-xml"
            )
        }.getOrNull()

        val expiryDate = profileJson?.optJSONObject("js")?.let { js ->
            js.optString("expire_billing_date").takeIf { it.isNotBlank() && it != "null" }
                ?: js.optString("tariff_expired_date").takeIf { it.isNotBlank() && it != "null" }
        }
        val statusText = profileJson?.optJSONObject("js")?.let { js ->
            js.optString("status").takeIf { it.isNotBlank() && it != "null" }
        }

        // 1. Fetch genres (categories)
        val genreMap = LinkedHashMap<String, String>()
        runCatching {
            val genresJson = executePortalCall(
                endpoint = endpoint,
                mac = mac,
                timezone = config.timezone,
                token = activeToken,
                query = "type=itv&action=get_genres&JsHttpRequest=1-xml"
            )
            val arr = genresJson.optJSONArray("js")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    if (id.isNotEmpty() && title.isNotEmpty() && id != "*") {
                        genreMap[id] = title
                    }
                }
            }
        }

        // 2. Fetch channels (get_all_channels first, paginated get_ordered_list fallback)
        val rawChannels = ArrayList<JSONObject>()
        val allJson = runCatching {
            executePortalCall(
                endpoint = endpoint,
                mac = mac,
                timezone = config.timezone,
                token = activeToken,
                query = "type=itv&action=get_all_channels&force_ch_link_check=&JsHttpRequest=1-xml"
            )
        }.getOrNull()

        val allArr = allJson?.optJSONObject("js")?.optJSONArray("data")
            ?: allJson?.optJSONArray("js")
        if (allArr != null && allArr.length() > 0) {
            for (i in 0 until allArr.length()) {
                allArr.optJSONObject(i)?.let { rawChannels.add(it) }
            }
        } else {
            // Paginated fallback
            var page = 1
            val maxPages = 30
            while (page <= maxPages) {
                val pageJson = runCatching {
                    executePortalCall(
                        endpoint = endpoint,
                        mac = mac,
                        timezone = config.timezone,
                        token = activeToken,
                        query = "type=itv&action=get_ordered_list&genre=*&force_ch_link_check=&fav=0&sortby=number&hd=0&p=$page&JsHttpRequest=1-xml"
                    )
                }.getOrNull() ?: break
                val jsObj = pageJson.optJSONObject("js") ?: break
                val dataArr = jsObj.optJSONArray("data") ?: break
                if (dataArr.length() == 0) break
                for (i in 0 until dataArr.length()) {
                    dataArr.optJSONObject(i)?.let { rawChannels.add(it) }
                }
                val totalItems = jsObj.optInt("total_items", rawChannels.size)
                val maxPageItems = jsObj.optInt("max_page_items", dataArr.length()).coerceAtLeast(1)
                if (rawChannels.size >= totalItems || dataArr.length() < maxPageItems) break
                page++
            }
        }

        if (rawChannels.isEmpty()) {
            error("Stalker portalında kanal listesi boş veya MAC adresi yetkilendirilmemiş.")
        }

        val portalOrigin = extractOrigin(endpoint)
        val channels = ArrayList<ChannelEntity>(rawChannels.size)
        rawChannels.forEachIndexed { idx, obj ->
            val name = obj.optString("name").trim().ifBlank { "Kanal ${idx + 1}" }
            val cmd = obj.optString("cmd").trim()
            if (cmd.isEmpty()) return@forEachIndexed

            val cleanDirect = cleanStreamCmd(cmd)
            val genreId = obj.optString("tv_genre_id").trim()
            val groupTitle = genreMap[genreId]?.takeIf { it.isNotBlank() }
                ?: obj.optString("genre_title").trim().takeIf { it.isNotBlank() }
                ?: M3uParser.UNCATEGORIZED_GROUP

            val rawLogo = obj.optString("logo").trim()
            val resolvedLogo = resolveLogoUrl(rawLogo, portalOrigin, endpoint)
            val xmltvId = obj.optString("xmltv_id").trim().ifBlank { obj.optString("id").trim() }
            val useTmpLink = obj.optInt("use_http_tmp_link", 0) == 1 ||
                obj.optString("use_http_tmp_link") == "1" ||
                !cleanDirect.startsWith("http", ignoreCase = true) ||
                cleanDirect.contains("localhost", ignoreCase = true) ||
                cleanDirect.contains("create_link", ignoreCase = true)

            val streamUrl = if (useTmpLink || cmd != cleanDirect) {
                buildChannelStreamRef(
                    portalEndpoint = endpoint,
                    macAddress = mac,
                    rawCmd = cmd,
                    fallbackDirectUrl = cleanDirect
                )
            } else {
                // Always wrap Stalker channels when they might need create_link token or keep direct fallback
                buildChannelStreamRef(
                    portalEndpoint = endpoint,
                    macAddress = mac,
                    rawCmd = cmd,
                    fallbackDirectUrl = cleanDirect
                )
            }

            channels.add(
                ChannelEntity(
                    playlistId = playlistId,
                    name = name,
                    streamUrl = streamUrl,
                    groupTitle = groupTitle,
                    tvgId = xmltvId,
                    tvgName = name,
                    tvgLogo = resolvedLogo,
                    userAgent = null,
                    referer = portalOrigin,
                    orderIndex = idx
                )
            )
        }

        if (channels.isEmpty()) {
            error("Stalker portalından oynatılabilir kanal bulunamadı.")
        }

        return StalkerLoadResult(
            info = StalkerPortalInfo(
                portalEndpoint = endpoint,
                token = activeToken,
                expiryDate = expiryDate,
                accountStatus = statusText
            ),
            channels = channels
        )
    }

    fun resolvePlayableStreamUrl(streamRef: String): String {
        if (!isStalkerStreamRef(streamRef)) return streamRef
        val params = parseQueryParams(streamRef)
        val endpoint = params["ep"].orEmpty()
        val mac = params["mac"].orEmpty()
        val cmd = params["cmd"].orEmpty()
        val fallback = params["fb"].orEmpty().ifBlank { cleanStreamCmd(cmd) }

        if (endpoint.isBlank() || mac.isBlank() || cmd.isBlank()) {
            return fallback
        }

        return runCatching {
            val token = performHandshake(endpoint, mac, "Europe/Istanbul")
            val linkJson = executePortalCall(
                endpoint = endpoint,
                mac = mac,
                timezone = "Europe/Istanbul",
                token = token,
                query = "type=itv&action=create_link&cmd=${enc(cmd)}&series=&forced_storage=undefined&disable_ad=0&download=0&JsHttpRequest=1-xml"
            )
            val resolvedCmd = linkJson.optJSONObject("js")?.optString("cmd").orEmpty()
            val cleaned = cleanStreamCmd(resolvedCmd)
            if (cleaned.startsWith("http://", true) ||
                cleaned.startsWith("https://", true) ||
                cleaned.startsWith("rtmp://", true) ||
                cleaned.startsWith("rtsp://", true)
            ) {
                cleaned
            } else {
                fallback
            }
        }.getOrElse { fallback }
    }

    private fun performHandshake(endpoint: String, mac: String, timezone: String): String {
        val json = executePortalCall(
            endpoint = endpoint,
            mac = mac,
            timezone = timezone,
            token = null,
            query = "type=stb&action=handshake&token=&prehash=0&JsHttpRequest=1-xml"
        )
        val token = json.optJSONObject("js")?.optString("token").orEmpty().trim()
        if (token.isEmpty()) error("Stalker token boş döndü.")
        return token
    }

    private fun executePortalCall(
        endpoint: String,
        mac: String,
        timezone: String,
        token: String?,
        query: String
    ): JSONObject {
        val sep = if ('?' in endpoint) "&" else "?"
        val fullUrl = "$endpoint$sep$query"
        val cookieHeader = "mac=${enc(mac)}; stb_lang=tr; timezone=${enc(timezone)};"

        val reqBuilder = Request.Builder()
            .url(fullUrl)
            .header("User-Agent", MAG_USER_AGENT)
            .header("X-User-Agent", "Model: MAG250; Link: WiFi")
            .header("Cookie", cookieHeader)
            .header("Accept", "*/*")

        if (!token.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $token")
        }

        client.newCall(reqBuilder.build()).execute().use { res ->
            if (!res.isSuccessful) {
                error("Stalker sunucu hatası (HTTP ${res.code})")
            }
            val bodyStr = res.body?.string().orEmpty().trim()
            if (bodyStr.isEmpty()) {
                error("Stalker sunucusundan boş yanıt alındı.")
            }
            val jsonStart = bodyStr.indexOf('{')
            val jsonStr = if (jsonStart >= 0) bodyStr.substring(jsonStart) else bodyStr
            return JSONObject(jsonStr)
        }
    }

    private fun resolveLogoUrl(rawLogo: String, origin: String, endpoint: String): String {
        if (rawLogo.isBlank()) return ""
        if (rawLogo.startsWith("http://", true) || rawLogo.startsWith("https://", true)) {
            return rawLogo
        }
        if (rawLogo.startsWith("/")) {
            return "$origin$rawLogo"
        }
        val basePath = endpoint.substringBeforeLast('/')
        return "$basePath/misc/logos/320/$rawLogo"
    }

    private fun extractOrigin(url: String): String {
        val uri = Uri.parse(url)
        val scheme = uri.scheme ?: "http"
        val host = uri.host ?: return ""
        val port = uri.port
        return if (port > 0) "$scheme://$host:$port" else "$scheme://$host"
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun parseQueryParams(uriString: String): Map<String, String> {
        val qIdx = uriString.indexOf('?')
        if (qIdx < 0) return emptyMap()
        val query = uriString.substring(qIdx + 1)
        val map = LinkedHashMap<String, String>()
        query.split('&').forEach { part ->
            val eq = part.indexOf('=')
            if (eq > 0) {
                val k = part.substring(0, eq)
                val v = runCatching { URLDecoder.decode(part.substring(eq + 1), "UTF-8") }
                    .getOrDefault(part.substring(eq + 1))
                map[k] = v
            }
        }
        return map
    }
}
