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

    @Test fun parsesVlessTlsWebSocketChromeFingerprint() {
        val parsed = ServerConfigParser.parse(
            "vless://00000000-0000-4000-8000-000000000001@example.test:8443?path=%2Fstream%2Fedge%3Fed%3D2048&security=tls&encryption=none&host=cdn.example.test&fp=chrome&type=ws&sni=cdn.example.test#edge"
        )
        val result = XrayProfileParser.parse(parsed)
        assertTrue(result is XrayProfileParseResult.Success)
        val profile = (result as XrayProfileParseResult.Success).profile
        assertEquals("chrome", profile.fingerprint)
        assertEquals("/stream/edge?ed=2048", profile.wsPath)
        assertEquals("cdn.example.test", profile.wsHost)

        val mapped = XrayOutboundMapper.map(profile)
        assertTrue(mapped is XrayMappingResult.Success)
        val tls = org.json.JSONObject((mapped as XrayMappingResult.Success).configuration.json)
            .getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("tlsSettings")
        assertEquals("chrome", tls.getString("fingerprint"))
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

    @Test fun parsesSingleOutboundJsonForAllFourProtocols() {
        val fixtures = listOf(
            """{"outbounds":[{"protocol":"vless","settings":{"vnext":[{"address":"vless.test","port":443,"users":[{"id":"00000000-0000-4000-8000-000000000001","encryption":"none","flow":"xtls-rprx-vision"}]}]},"streamSettings":{"method":"websocket","security":"tls","tlsSettings":{"serverName":"vless.test"},"wsSettings":{"path":"/edge","headers":{"Host":"vless.test"}}}}]}""" to XrayProtocol.VLESS,
            """{"outbounds":[{"protocol":"vmess","settings":{"vnext":[{"address":"vmess.test","port":443,"users":[{"id":"00000000-0000-4000-8000-000000000002","alterId":0,"security":"auto"}]}]}}]}""" to XrayProtocol.VMESS,
            """{"outbounds":[{"protocol":"trojan","settings":{"servers":[{"address":"trojan.test","port":443,"password":"fixture-secret"}]},"streamSettings":{"method":"raw","security":"tls","tlsSettings":{"serverName":"trojan.test"}}}]}""" to XrayProtocol.TROJAN,
            """{"outbounds":[{"protocol":"shadowsocks","settings":{"servers":[{"address":"ss.test","port":8388,"method":"aes-256-gcm","password":"fixture-secret"}]}}]}""" to XrayProtocol.SHADOWSOCKS
        )
        fixtures.forEach { (json, expected) ->
            val parsed = ServerConfigParser.parse(json)
            val result = XrayProfileParser.parse(parsed)
            assertTrue("Expected $expected to parse", result is XrayProfileParseResult.Success)
            assertEquals(expected, (result as XrayProfileParseResult.Success).profile.protocol)
        }
    }


    @Test fun parsesFlatV26_12_22JsonForAllFourProtocols() {
        val fixtures = listOf(
            """{"outbounds":[{"protocol":"vless","settings":{"address":"vless-flat.test","port":443,"id":"00000000-0000-4000-8000-000000000001","encryption":"none","flow":"xtls-rprx-vision"},"streamSettings":{"method":"websocket","security":"tls","tlsSettings":{"serverName":"vless-flat.test"},"wsSettings":{"path":"/edge","headers":{"Host":"vless-flat.test"}}}}]}""" to XrayProtocol.VLESS,
            """{"outbounds":[{"protocol":"vmess","settings":{"address":"vmess-flat.test","port":443,"id":"00000000-0000-4000-8000-000000000002","security":"auto"}}]}""" to XrayProtocol.VMESS,
            """{"outbounds":[{"protocol":"trojan","settings":{"address":"trojan-flat.test","port":443,"password":"fixture-secret"},"streamSettings":{"method":"raw","security":"tls","tlsSettings":{"serverName":"trojan-flat.test"}}}]}""" to XrayProtocol.TROJAN,
            """{"outbounds":[{"protocol":"shadowsocks","settings":{"address":"ss-flat.test","port":8388,"method":"aes-256-gcm","password":"fixture-secret"}}]}""" to XrayProtocol.SHADOWSOCKS
        )
        fixtures.forEach { (json, expected) ->
            val parsed = ServerConfigParser.parse(json)
            val result = XrayProfileParser.parse(parsed)
            assertTrue("Expected flat $expected to parse", result is XrayProfileParseResult.Success)
            val profile = (result as XrayProfileParseResult.Success).profile
            assertEquals(expected, profile.protocol)
            val mapped = XrayOutboundMapper.map(profile) as XrayMappingResult.Success
            val settings = org.json.JSONObject(mapped.configuration.json)
                .getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings")
            assertFalse(settings.has("vnext"))
            assertFalse(settings.has("servers"))
        }
    }

    @Test fun rejectsJsonWithRoutingOrMultipleOutbounds() {
        val routing = """{"routing":{"rules":[]},"outbounds":[{"protocol":"trojan","settings":{"servers":[{"address":"x.test","port":443,"password":"x"}]}}]}"""
        val multiple = """{"outbounds":[{"protocol":"trojan","settings":{"servers":[{"address":"x.test","port":443,"password":"x"}]}},{"protocol":"freedom","settings":{}}]}"""
        assertEquals(
            XrayProfileParseResult.UnsupportedFeature,
            XrayProfileParser.parse(ServerConfigParser.parse(routing))
        )
        assertEquals(
            XrayProfileParseResult.UnsupportedFeature,
            XrayProfileParser.parse(ServerConfigParser.parse(multiple))
        )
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

        val jsonReality = """{"outbounds":[{"protocol":"vless","settings":{"vnext":[{"address":"x.test","port":443,"users":[{"id":"00000000-0000-4000-8000-000000000001","encryption":"none"}]}]},"streamSettings":{"network":"tcp","security":"reality","realitySettings":{"publicKey":"fixture"}}}]}"""
        assertEquals(
            XrayProfileParseResult.UnsupportedFeature,
            XrayProfileParser.parse(ServerConfigParser.parse(jsonReality))
        )
    }

    @Test fun usesWebSocketHostAsDefaultSniWhenExplicitSniIsMissing() {
        val parsed = ServerConfigParser.parse(
            "vless://00000000-0000-4000-8000-000000000001@example.test:8443?type=ws&security=tls&host=cdn.example.test&fp=chrome&path=%2Fedge"
        )
        val result = XrayProfileParser.parse(parsed)
        assertTrue(result is XrayProfileParseResult.Success)
        val profile = (result as XrayProfileParseResult.Success).profile
        assertEquals("cdn.example.test", profile.serverName)
        assertEquals("cdn.example.test", profile.wsHost)
    }

    @Test fun fallsBackToServerDomainWhenWebSocketHostIsMissing() {
        val parsed = ServerConfigParser.parse(
            "vless://00000000-0000-4000-8000-000000000001@example.test:8443?type=ws&security=tls&fp=chrome&path=%2Fedge"
        )
        val result = XrayProfileParser.parse(parsed)
        assertTrue(result is XrayProfileParseResult.Success)
        assertEquals("example.test", (result as XrayProfileParseResult.Success).profile.serverName)
    }

    @Test fun doesNotSynthesizeSniFromIpLiteral() {
        val parsed = ServerConfigParser.parse(
            "vless://00000000-0000-4000-8000-000000000001@192.0.2.10:8443?type=ws&security=tls&fp=chrome&path=%2Fedge"
        )
        val result = XrayProfileParser.parse(parsed)
        assertTrue(result is XrayProfileParseResult.Success)
        assertNull((result as XrayProfileParseResult.Success).profile.serverName)
    }

    @Test fun flatJsonUsesWebSocketHostAsDefaultSni() {
        val json = """{"outbounds":[{"protocol":"vless","settings":{"address":"edge.example.test","port":443,"id":"00000000-0000-4000-8000-000000000001","encryption":"none"},"streamSettings":{"method":"websocket","security":"tls","tlsSettings":{"fingerprint":"chrome"},"wsSettings":{"path":"/edge","headers":{"Host":"cdn.example.test"}}}}]}"""
        val result = XrayProfileParser.parse(ServerConfigParser.parse(json))
        assertTrue(result is XrayProfileParseResult.Success)
        assertEquals("cdn.example.test", (result as XrayProfileParseResult.Success).profile.serverName)
    }

}
