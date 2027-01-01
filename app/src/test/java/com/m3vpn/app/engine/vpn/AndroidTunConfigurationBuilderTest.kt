package com.m3vpn.app.engine.vpn

import com.m3vpn.app.domain.engine.EngineConfiguration
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidTunConfigurationBuilderTest {
    @Test
    fun addsAndroidTunInboundWithoutReplacingOutboundOrEnvironment() {
        val result = AndroidTunConfigurationBuilder.addAndroidTunInbound(
            EngineConfiguration("""{"outbounds":[{"protocol":"vless"}],"env":{"keep":"yes"}}""")
        )

        requireNotNull(result)
        val root = JSONObject(result.json)
        val inbound = root.getJSONArray("inbounds").getJSONObject(0)
        assertEquals("tun-in", inbound.getString("tag"))
        assertEquals("tun", inbound.getString("protocol"))
        val settings = inbound.getJSONObject("settings")
        assertEquals(1500, settings.getInt("mtu"))
        assertEquals(
            "10.64.0.1/30",
            settings.getJSONArray("gateway").getString(0),
        )
        assertEquals(
            "fd64:6d33:7670::1/126",
            settings.getJSONArray("gateway").getString(1),
        )
        assertEquals("yes", root.getJSONObject("env").getString("keep"))
        assertEquals("vless", root.getJSONArray("outbounds").getJSONObject(0).getString("protocol"))
    }

    @Test
    fun ipv4OnlyModeOmitsIpv6GatewayFromXrayTunInbound() {
        val result = AndroidTunConfigurationBuilder.addAndroidTunInbound(
            EngineConfiguration("""{"outbounds":[{"protocol":"vless"}]}"""),
            enableIpv6 = false,
        )

        requireNotNull(result)
        val gateway = JSONObject(result.json)
            .getJSONArray("inbounds")
            .getJSONObject(0)
            .getJSONObject("settings")
            .getJSONArray("gateway")
        assertEquals(1, gateway.length())
        assertEquals("10.64.0.1/30", gateway.getString(0))
    }

    @Test
    fun rejectsMalformedMissingOutboundAndExistingInboundConfigurations() {
        assertNull(AndroidTunConfigurationBuilder.addAndroidTunInbound(EngineConfiguration("no-json")))
        assertNull(AndroidTunConfigurationBuilder.addAndroidTunInbound(EngineConfiguration("""{"outbounds":[]}""")))
        assertNull(AndroidTunConfigurationBuilder.addAndroidTunInbound(
            EngineConfiguration("""{"outbounds":[{"protocol":"vless"}],"inbounds":[]}""")
        ))
    }

    @Test
    fun tunnelSpecUsesDualStackDefaultRoutesAndDns() {
        assertEquals("0.0.0.0", AndroidVpnTunnelSpec.IPV4_ROUTE)
        assertEquals(0, AndroidVpnTunnelSpec.IPV4_ROUTE_PREFIX)
        assertEquals("::", AndroidVpnTunnelSpec.IPV6_ROUTE)
        assertEquals(0, AndroidVpnTunnelSpec.IPV6_ROUTE_PREFIX)
        assertTrue(AndroidVpnTunnelSpec.IPV4_DNS.contains('.'))
        assertTrue(AndroidVpnTunnelSpec.IPV6_DNS.contains(':'))
        assertFalse(AndroidVpnTunnelSpec.INTERFACE_NAME.isBlank())
    }
}
