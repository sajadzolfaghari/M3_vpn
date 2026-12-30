package com.m3vpn.app.domain.parser

import java.util.Base64
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubscriptionParserTest {
    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())
    private val a = "vless://user@example.com:443#one"
    private val b = "trojan://password@example.org:443#two"

    @Test fun plainAndDuplicate() {
        val result = SubscriptionParser.parse("$a\n#comment\n${a.substringBefore("#")}#other\n$b\ninvalid")
        assertEquals(2, result.servers.size)
        assertEquals(1, result.duplicateCount)
        assertEquals(1, result.rejectedCount)
    }
    @Test fun base64AndUrlSafe() {
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString("$a\n$b".toByteArray())
        assertEquals(2, SubscriptionParser.parse(encoded).servers.size)
    }
    @Test fun malformedAndEmpty() {
        assertTrue(SubscriptionParser.parse("").servers.isEmpty())
        assertEquals(1, SubscriptionParser.parse("vless://example.com:443").rejectedCount)
        assertTrue(runCatching { SubscriptionParser.parse("not-base64!") }.isFailure)
    }
    @Test fun vmessAndShadowsocks() {
        val vm = "vmess://" + b64("""{"id":"abc","add":"example.com","port":"443","ps":"VM"}""")
        val ss = "ss://" + b64("aes-256-gcm:password@example.com:443")
        val r = SubscriptionParser.parse("$vm\n$ss")
        assertEquals("Rejected entries: ${r.rejectedCount}", 0, r.rejectedCount)
        assertEquals(listOf("VMess", "Shadowsocks"), r.servers.map { it.protocol })
        assertEquals(2, r.servers.size)
    }
    @Test fun shadowsocksAliasAndCounts() {
        val ss = "shadowsocks://" + b64("aes-256-gcm:password@example.com:443")
        val result = SubscriptionParser.parse("$ss\n$ss\ninvalid")
        assertEquals(1, result.servers.size)
        assertEquals(1, result.duplicateCount)
        assertEquals(1, result.rejectedCount)
    }
    @Test fun diagnosticsAndAliasDeduplication() {
        val payload = b64("aes-256-gcm:password@example.com:443")
        val result = SubscriptionParser.parse("ss://$payload\nshadowsocks://$payload\nvless://user@example.com:70000\nunknown://test")
        assertEquals(1, result.servers.size)
        assertEquals(1, result.duplicateCount)
        assertEquals(2, result.rejectedCount)
        assertEquals(2, result.protocolCounts["shadowsocks"])
        assertEquals(1, result.rejectionReasons["invalid_port"])
        assertEquals(1, result.rejectionReasons["unsupported_protocol"])
    }
    @Test fun conservativeShadowsocksIdentity() {
        val encoded = b64("aes-256-gcm:password")
        val result = SubscriptionParser.parse(
            "ss://$encoded@example.com:443#one\n" +
            "shadowsocks://aes-256-gcm:password@example.com:443#two\n" +
            "ss://aes-256-gcm:other@example.com:443\n" +
            "ss://aes-256-gcm:password@example.com:443?plugin=obfs-local\n" +
            "ss://aes-256-gcm:password@example.com:443?plugin=other"
        )
        assertEquals(4, result.servers.size)
        assertEquals(1, result.duplicateCount)
        assertEquals(0, result.rejectedCount)
    }
    @Test fun vlessConnectionOptionsRemainDistinct() {
        val result = SubscriptionParser.parse(
            "vless://user@example.com:443?security=tls&sni=a#one\n" +
            "vless://user@example.com:443?security=tls&sni=a#two\n" +
            "vless://other@example.com:443?security=tls&sni=a\n" +
            "vless://user@example.com:443?security=tls&sni=b\n" +
            "vless://user@example.com:443?security=reality&sni=a"
        )
        assertEquals(4, result.servers.size)
        assertEquals(1, result.duplicateCount)
        assertEquals(0, result.rejectedCount)
    }
    @Test fun inputLimit() {
        assertTrue(runCatching { SubscriptionParser.parse("x".repeat(4 * 1024 * 1024 + 1)) }.isFailure)
    }
}
