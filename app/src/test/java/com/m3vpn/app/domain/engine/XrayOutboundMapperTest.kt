package com.m3vpn.app.domain.engine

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
            assertEquals("example.test", outbound.getJSONObject("streamSettings")
                .getJSONObject("tlsSettings").getString("serverName"))
        }
    }

    @Test fun rejectsInvalidEndpointAndMissingCredentials() {
        assertEquals(XrayMappingResult.InvalidProfile,
            XrayOutboundMapper.map(profile(XrayProtocol.VLESS).copy(port = 0)))
        assertEquals(XrayMappingResult.InvalidProfile,
            XrayOutboundMapper.map(profile(XrayProtocol.TROJAN).copy(password = null)))
        assertEquals(XrayMappingResult.InvalidProfile,
            XrayOutboundMapper.map(profile(XrayProtocol.VMESS).copy(id = null)))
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
        assertEquals("/tunnel", stream.getJSONObject("wsSettings").getString("path"))
        assertEquals("cdn.example.test", stream.getJSONObject("wsSettings")
            .getJSONObject("headers").getString("Host"))
    }
}
