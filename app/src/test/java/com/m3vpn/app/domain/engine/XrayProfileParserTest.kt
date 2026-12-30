package com.m3vpn.app.domain.engine

import com.m3vpn.app.domain.parser.ServerConfigParser
import org.junit.Assert.*
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class XrayProfileParserTest {
    @Test fun parsesVlessTlsWebSocketIntoMapperProfile() {
        val parsed = ServerConfigParser.parse(
            "vless://00000000-0000-4000-8000-000000000001@example.test:443?type=ws&security=tls&sni=cdn.example.test&path=%2Ftunnel&host=cdn.example.test#edge"
        )
        val result = XrayProfileParser.parse(parsed)
        assertTrue(result is XrayProfileParseResult.Success)
        val mapped = XrayOutboundMapper.map((result as XrayProfileParseResult.Success).profile)
        assertTrue(mapped is XrayMappingResult.Success)
    }

    @Test fun parsesTrojanPasswordAndShadowsocksMethod() {
        val trojan = ServerConfigParser.parse("trojan://secret@example.test:443?sni=example.test")
        val trojanResult = XrayProfileParser.parse(trojan)
        assertTrue(trojanResult is XrayProfileParseResult.Success)
        assertEquals("secret", (trojanResult as XrayProfileParseResult.Success).profile.password)

        val ss = ServerConfigParser.parse("ss://YWVzLTI1Ni1nY206c2VjcmV0@example.test:8388#edge")
        val ssResult = XrayProfileParser.parse(ss)
        assertTrue(ssResult is XrayProfileParseResult.Success)
        assertEquals("aes-256-gcm", (ssResult as XrayProfileParseResult.Success).profile.method)
    }

    @Test fun parsesVmessJsonPayload() {
        val payload = Base64.getEncoder().encodeToString(
            """{"add":"example.test","port":"443","id":"00000000-0000-4000-8000-000000000001","aid":"0","net":"tcp","tls":"tls","sni":"example.test"}"""
                .toByteArray(StandardCharsets.UTF_8)
        )
        val parsed = ServerConfigParser.parse("vmess://$payload")
        val result = XrayProfileParser.parse(parsed)
        assertTrue(result is XrayProfileParseResult.Success)
        assertEquals(XrayProtocol.VMESS, (result as XrayProfileParseResult.Success).profile.protocol)
    }

    @Test fun rejectsRealityAndGrpcRatherThanDowngrading() {
        val reality = ServerConfigParser.parse(
            "vless://00000000-0000-4000-8000-000000000001@example.test:443?security=reality"
        )
        assertEquals(XrayProfileParseResult.UnsupportedFeature, XrayProfileParser.parse(reality))

        val grpc = ServerConfigParser.parse(
            "vless://00000000-0000-4000-8000-000000000001@example.test:443?type=grpc"
        )
        assertEquals(XrayProfileParseResult.UnsupportedFeature, XrayProfileParser.parse(grpc))
    }
}
