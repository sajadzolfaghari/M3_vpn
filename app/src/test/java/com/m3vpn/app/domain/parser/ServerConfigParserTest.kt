package com.m3vpn.app.domain.parser

import android.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.charset.StandardCharsets

class ServerConfigParserTest {
    @Test
    fun parsesVlessUriAndName() {
        val result = ServerConfigParser.parse("vless://uuid@example.com:443?encryption=none#Germany")

        assertEquals("VLESS", result.protocol)
        assertEquals("Germany", result.suggestedName)
    }

    @Test
    fun parsesVmessUriAndExtractsRemark() {
        val payload = Base64.encodeToString(
            """{"v":"2","ps":"Tokyo","add":"example.com","port":"443","id":"uuid"}"""
                .toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )
        val result = ServerConfigParser.parse("vmess://$payload")

        assertEquals("VMess", result.protocol)
        assertEquals("Tokyo", result.suggestedName)
    }

    @Test
    fun parsesShadowsocksEncodedUri() {
        val payload = Base64.encodeToString(
            "aes-128-gcm:password@example.com:8388".toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )
        val result = ServerConfigParser.parse("ss://$payload#Singapore")

        assertEquals("Shadowsocks", result.protocol)
        assertEquals("Singapore", result.suggestedName)
    }

    @Test
    fun parsesJsonOutboundAndTag() {
        val json = """{"outbounds":[{"protocol":"trojan","tag":"Frankfurt","settings":{}}]}"""
        val result = ServerConfigParser.parse(json)

        assertEquals("Trojan", result.protocol)
        assertEquals("Frankfurt", result.suggestedName)
        assertEquals(json, result.rawConfig)
    }

    @Test
    fun rejectsUnknownProtocol() {
        assertThrows(IllegalArgumentException::class.java) {
            ServerConfigParser.parse("ftp://example.com:21")
        }
    }
}
