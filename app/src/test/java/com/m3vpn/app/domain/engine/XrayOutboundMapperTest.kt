package com.m3vpn.app.domain.engine

import com.m3vpn.app.BuildConfig
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class XrayOutboundMapperTest {
    private fun profile(protocol: XrayProtocol) = XrayServerProfile(
        protocol = protocol, address = "example.test", port = 443,
        id = "00000000-0000-4000-8000-000000000001",
        password = "test-secret", method = "chacha20-ietf-poly1305",
        tls = true, serverName = "example.test",
    )

    @Test fun mapsAllFourProtocolNamesAndSettings() {
        val expected = mapOf(
            XrayProtocol.VLESS to "vless",
            XrayProtocol.VMESS to "vmess",
            XrayProtocol.TROJAN to "trojan",
            XrayProtocol.SHADOWSOCKS to "shadowsocks",
        )
        expected.forEach { (protocol, name) ->
            val result = XrayOutboundMapper.map(profile(protocol))
            assertTrue(result is XrayMappingResult.Success)
            val json = JSONObject((result as XrayMappingResult.Success).configuration.json)
            val outbound = json.getJSONArray("outbounds").getJSONObject(0)
            assertEquals(name, outbound.getString("protocol"))
            val settings = outbound.getJSONObject("settings")
            assertEquals("example.test", settings.getString("address"))
            assertEquals(443, settings.getInt("port"))
            assertFalse("legacy vnext must not be emitted", settings.has("vnext"))
            assertFalse("legacy servers must not be emitted", settings.has("servers"))
            when (protocol) {
                XrayProtocol.VLESS, XrayProtocol.VMESS -> assertTrue(settings.has("id"))
                XrayProtocol.TROJAN -> assertTrue(settings.has("password"))
                XrayProtocol.SHADOWSOCKS -> {
                    assertTrue(settings.has("password"))
                    assertTrue(settings.has("method"))
                }
            }
            val stream = outbound.getJSONObject("streamSettings")
            assertEquals("raw", stream.getString("method"))
            assertFalse("legacy network field must not be emitted", stream.has("network"))
            assertEquals("example.test", stream
                .getJSONObject("tlsSettings").getString("serverName"))
        }
    }

    @Test fun mapsTlsFingerprintIntoTlsSettings() {
        val result = XrayOutboundMapper.map(
            profile(XrayProtocol.VLESS).copy(fingerprint = "chrome")
        )
        assertTrue(result is XrayMappingResult.Success)
        val json = JSONObject((result as XrayMappingResult.Success).configuration.json)
        val tls = json.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("tlsSettings")
        assertEquals("chrome", tls.getString("fingerprint"))
    }

    @Test fun rejectsFingerprintWithoutTlsRatherThanIgnoringIt() {
        assertEquals(
            XrayMappingResult.UnsupportedFeature,
            XrayOutboundMapper.map(
                profile(XrayProtocol.VLESS).copy(tls = false, serverName = null, fingerprint = "chrome")
            )
        )
    }

    @Test fun usesDetailedLogsOnlyInDebugBuilds() {
        val result = XrayOutboundMapper.map(profile(XrayProtocol.VLESS))
        assertTrue(result is XrayMappingResult.Success)
        val json = JSONObject((result as XrayMappingResult.Success).configuration.json)
        val expected = if (BuildConfig.DEBUG) "debug" else "warning"
        assertEquals(expected, json.getJSONObject("log").getString("loglevel"))
    }

    @Test fun rejectsInvalidEndpointAndMissingCredentials() {
        assertEquals(XrayMappingResult.InvalidProfile,
            XrayOutboundMapper.map(profile(XrayProtocol.VLESS).copy(port = 0)))
        assertEquals(XrayMappingResult.InvalidProfile,
            XrayOutboundMapper.map(profile(XrayProtocol.TROJAN).copy(password = null)))
        assertEquals(XrayMappingResult.InvalidProfile,
            XrayOutboundMapper.map(profile(XrayProtocol.VMESS).copy(id = null)))
    }

    @Test fun rejectsUnsupportedLegacyVmessAlterIdRatherThanDroppingIt() {
        assertEquals(XrayMappingResult.UnsupportedFeature,
            XrayOutboundMapper.map(profile(XrayProtocol.VMESS).copy(alterId = 1)))
    }

    @Test fun rejectsUnimplementedTransportsRatherThanSilentlyDowngrading() {
        assertEquals(XrayMappingResult.UnsupportedTransport,
            XrayOutboundMapper.map(profile(XrayProtocol.VLESS).copy(network = "grpc")))
        assertEquals(XrayMappingResult.InvalidProfile,
            XrayOutboundMapper.map(profile(XrayProtocol.VLESS).copy(network = "ws", wsPath = null)))
    }

    @Test fun supportsWebSocketTlsHostAndPath() {
        val result = XrayOutboundMapper.map(profile(XrayProtocol.VLESS)
            .copy(network = "ws", wsPath = "/tunnel", wsHost = "cdn.example.test"))
        assertTrue(result is XrayMappingResult.Success)
        val json = JSONObject((result as XrayMappingResult.Success).configuration.json)
        val stream = json.getJSONArray("outbounds").getJSONObject(0).getJSONObject("streamSettings")
        assertEquals("websocket", stream.getString("method"))
        assertFalse(stream.has("network"))
        assertEquals("/tunnel", stream.getJSONObject("wsSettings").getString("path"))
        assertEquals("cdn.example.test", stream.getJSONObject("wsSettings")
            .getJSONObject("headers").getString("Host"))
    }

    @Test fun allowsTlsWithoutSynthesizedSniAndOmitsServerName() {
        val result = XrayOutboundMapper.map(
            profile(XrayProtocol.VLESS).copy(serverName = null)
        )
        assertTrue(result is XrayMappingResult.Success)
        val tls = JSONObject((result as XrayMappingResult.Success).configuration.json)
            .getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("tlsSettings")
        assertFalse(tls.has("serverName"))
    }

}
