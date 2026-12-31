package com.m3vpn.app.domain.engine

import com.m3vpn.app.domain.model.Server
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class XrayConnectionConfigurationFactoryTest {
    private fun server(protocol: String, config: String) = Server(
        id = "fixture-id",
        name = "fixture",
        protocol = protocol,
        config = config
    )

    @Test fun buildsRuntimeConfigurationForAllFourSupportedProtocols() {
        val vmessPayload = Base64.getEncoder().encodeToString(
            """{"add":"vmess.example.test","port":"443","id":"00000000-0000-4000-8000-000000000002","aid":"0","net":"tcp","tls":"tls","sni":"vmess.example.test"}"""
                .toByteArray(StandardCharsets.UTF_8)
        )
        val fixtures = listOf(
            server("VLESS", "vless://00000000-0000-4000-8000-000000000001@vless.example.test:443?security=tls&sni=vless.example.test"),
            server("VMess", "vmess://$vmessPayload"),
            server("Trojan", "trojan://fixture-secret@trojan.example.test:443?sni=trojan.example.test"),
            server("Shadowsocks", "ss://YWVzLTI1Ni1nY206Zml4dHVyZS1zZWNyZXQ@ss.example.test:8388")
        )

        fixtures.forEach { server ->
            val result = XrayConnectionConfigurationFactory.create(server)
            assertTrue("Expected ${server.protocol} to map", result is XrayConnectionConfigurationResult.Success)
            val json = JSONObject((result as XrayConnectionConfigurationResult.Success).configuration.json)
            val outbounds = json.getJSONArray("outbounds")
            assertEquals(1, outbounds.length())
            assertEquals("proxy", outbounds.getJSONObject(0).getString("tag"))
        }
    }

    @Test fun rejectsBlankOrMismatchedStoredProtocol() {
        assertEquals(
            XrayConnectionConfigurationResult.InvalidConfig,
            XrayConnectionConfigurationFactory.create(server("VLESS", " "))
        )
        assertEquals(
            XrayConnectionConfigurationResult.InvalidConfig,
            XrayConnectionConfigurationFactory.create(
                server("Trojan", "vless://00000000-0000-4000-8000-000000000001@example.test:443")
            )
        )
    }

    @Test fun rejectsUnsupportedFeaturesWithoutDowngrading() {
        val reality = server(
            "VLESS",
            "vless://00000000-0000-4000-8000-000000000001@example.test:443?security=reality"
        )
        assertEquals(
            XrayConnectionConfigurationResult.UnsupportedFeature,
            XrayConnectionConfigurationFactory.create(reality)
        )
    }
}
