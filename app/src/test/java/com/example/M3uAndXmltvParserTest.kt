package com.example

import com.example.parser.M3uParser
import com.example.parser.XmltvEpgParser
import com.example.player.IpTvPlayerEngine
import com.example.stalker.StalkerPortalClient
import com.example.stalker.StalkerPortalConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class M3uAndXmltvParserTest {

    @Test
    fun m3uParser_extractsEpgUrlGroupsAndHeaders() {
        val sample = """
            #EXTM3U x-tvg-url="https://example.com/epg.xml.gz"
            #EXTINF:-1 tvg-id="trt1.tr" tvg-name="TRT 1" tvg-logo="https://example.com/trt1.png" group-title="Ulusal",TRT 1 HD
            #EXTVLCOPT:http-user-agent="CustomUA/2.0"
            #EXTVLCOPT:http-referer=https://example.com/
            https://stream.example.com/trt1.m3u8
            #EXTINF:-1,Kategorisiz Kanal
            https://stream.example.com/other.ts
        """.trimIndent()

        val result = M3uParser.parse(ByteArrayInputStream(sample.toByteArray()), playlistId = 1L)

        assertEquals(listOf("https://example.com/epg.xml.gz"), result.epgUrls)
        assertEquals(2, result.channels.size)

        val ch1 = result.channels[0]
        assertEquals("TRT 1 HD", ch1.name)
        assertEquals("Ulusal", ch1.groupTitle)
        assertEquals("trt1.tr", ch1.tvgId)
        assertEquals("CustomUA/2.0", ch1.userAgent)
        assertEquals("https://example.com/", ch1.referer)

        val ch2 = result.channels[1]
        assertEquals("Kategorisiz Kanal", ch2.name)
        assertEquals(M3uParser.UNCATEGORIZED_GROUP, ch2.groupTitle)
    }

    @Test
    fun hlsMimeDetection_forcesM3u8ForExtensionlessAndWorkerStreams() {
        assertTrue(IpTvPlayerEngine.shouldForceHlsMimeType("https://nowtv.vivoxtv.workers.dev/"))
        assertTrue(IpTvPlayerEngine.shouldForceHlsMimeType("https://cdn.example.com/play.php?id=9&ext=m3u8"))
        assertTrue(IpTvPlayerEngine.shouldForceHlsMimeType("http://iptv.example.com/live/channel1"))
        assertTrue(IpTvPlayerEngine.shouldForceHlsMimeType("https://cdn.example.com/stream.m3u8?token=xyz"))

        assertFalse(IpTvPlayerEngine.shouldForceHlsMimeType("https://cdn.example.com/vod/video.mp4"))
        assertFalse(IpTvPlayerEngine.shouldForceHlsMimeType("https://cdn.example.com/audio/track.mp3"))
        assertFalse(IpTvPlayerEngine.shouldForceHlsMimeType("http://cdn.example.com/live/user/100.ts"))
        assertFalse(IpTvPlayerEngine.shouldForceHlsMimeType("content://media/external/video/media/12"))
        assertFalse(IpTvPlayerEngine.shouldForceHlsMimeType("rtmp://live.example.com/app/stream"))
    }

    @Test
    fun xmltvParser_extractsChannelsAndUpcomingProgrammes() {
        val now = System.currentTimeMillis()
        val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
        val start = fmt.format(Date(now - 10 * 60 * 1000L))
        val stop = fmt.format(Date(now + 50 * 60 * 1000L))

        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="trt1.tr">
                <display-name>TRT 1</display-name>
              </channel>
              <programme start="$start" stop="$stop" channel="trt1.tr">
                <title>Ana Haber</title>
                <desc>Günün öne çıkan gelişmeleri.</desc>
                <category>Haber</category>
              </programme>
            </tv>
        """.trimIndent()

        val parsed = XmltvEpgParser.parse(ByteArrayInputStream(xml.toByteArray()), playlistId = 1L)
        assertEquals(1, parsed.channels.size)
        assertEquals("trt1.tr", parsed.channels[0].epgChannelId)
        assertEquals("trt1", parsed.channels[0].normalizedName)
        assertEquals(1, parsed.programs.size)
        assertEquals("Ana Haber", parsed.programs[0].title)
        assertTrue(parsed.programs[0].stopTimeMs > parsed.programs[0].startTimeMs)
    }

    @Test
    fun stalkerClient_normalizesMacAndRoundTripsPortalConfig() {
        assertEquals("00:1A:79:AB:CD:EF", StalkerPortalClient.normalizeMacAddress("001a79abcdef"))
        assertEquals("00:1A:79:12:34:56", StalkerPortalClient.normalizeMacAddress("00-1a-79-12-34-56"))
        assertTrue(StalkerPortalClient.isValidMacAddress("00:1a:79:12:34:56"))
        assertFalse(StalkerPortalClient.isValidMacAddress("invalid-mac"))

        val config = StalkerPortalConfig(
            portalUrl = "http://portal.example.com:8080/c/",
            macAddress = "00:1A:79:12:34:56",
            timezone = "Europe/Istanbul"
        )
        val encoded = StalkerPortalClient.buildSourceUri(config)
        val decoded = StalkerPortalClient.parseSourceUri(encoded)
        assertNotNull(decoded)
        assertEquals(config.portalUrl, decoded!!.portalUrl)
        assertEquals(config.macAddress, decoded.macAddress)

        val candidates = StalkerPortalClient.candidateEndpoints("portal.example.com:8080/c/")
        assertTrue(candidates.contains("http://portal.example.com:8080/portal.php"))
        assertTrue(candidates.contains("http://portal.example.com:8080/stalker_portal/server/load.php"))

        assertEquals(
            "http://stream.example.com/live/101.ts",
            StalkerPortalClient.cleanStreamCmd("ffrt http://stream.example.com/live/101.ts")
        )
        val ref = StalkerPortalClient.buildChannelStreamRef(
            portalEndpoint = "http://portal.example.com/portal.php",
            macAddress = "00:1A:79:12:34:56",
            rawCmd = "ffmpeg http://live.example.com/ch1",
            fallbackDirectUrl = "http://live.example.com/ch1"
        )
        assertTrue(StalkerPortalClient.isStalkerStreamRef(ref))
        assertEquals("http://live.example.com/ch1", StalkerPortalClient.extractFallbackUrl(ref))
    }

    @Test
    fun sqlSanitizer_allowsSingleReadOnlyQueriesAndBlocksMutations() {
        assertEquals(
            "SELECT * FROM channels LIMIT 20",
            com.example.data.local.IpTvDatabase.sanitizeReadOnlyQuery("  SELECT * FROM channels LIMIT 20;  ")
        )
        assertEquals(
            "PRAGMA table_info(channels)",
            com.example.data.local.IpTvDatabase.sanitizeReadOnlyQuery("PRAGMA table_info(channels)")
        )
        assertEquals(
            "EXPLAIN SELECT id FROM playlists",
            com.example.data.local.IpTvDatabase.sanitizeReadOnlyQuery("EXPLAIN SELECT id FROM playlists")
        )
        assertEquals(null, com.example.data.local.IpTvDatabase.sanitizeReadOnlyQuery(""))
        assertEquals(null, com.example.data.local.IpTvDatabase.sanitizeReadOnlyQuery("DELETE FROM channels"))
        assertEquals(null, com.example.data.local.IpTvDatabase.sanitizeReadOnlyQuery("DROP TABLE watch_history"))
        assertEquals(null, com.example.data.local.IpTvDatabase.sanitizeReadOnlyQuery("SELECT 1; DROP TABLE channels"))
        assertEquals(null, com.example.data.local.IpTvDatabase.sanitizeReadOnlyQuery("UPDATE channels SET isHidden = 1"))
    }

    @Test
    fun externalPlayerPackageValidation_acceptsValidAndroidPackageNames() {
        assertTrue(com.example.player.ExternalPlayerHelper.isValidPackageName("org.videolan.vlc"))
        assertTrue(com.example.player.ExternalPlayerHelper.isValidPackageName("com.mxtech.videoplayer.ad"))
        assertTrue(com.example.player.ExternalPlayerHelper.isValidPackageName("com.brouken.player"))
        assertFalse(com.example.player.ExternalPlayerHelper.isValidPackageName(""))
        assertFalse(com.example.player.ExternalPlayerHelper.isValidPackageName("vlc"))
        assertFalse(com.example.player.ExternalPlayerHelper.isValidPackageName("org.videolan..vlc"))
        assertFalse(com.example.player.ExternalPlayerHelper.isValidPackageName("123.invalid.pkg"))
    }
}
