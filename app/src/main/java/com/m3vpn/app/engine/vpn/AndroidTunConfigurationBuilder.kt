package com.m3vpn.app.engine.vpn

import com.m3vpn.app.domain.engine.EngineConfiguration
import org.json.JSONArray
import org.json.JSONObject

/**
 * Adds the Android-owned TUN inbound to a single-outbound Xray configuration.
 * Android creates the interface and routes; Xray receives its FD via libXray env.
 */
internal object AndroidTunConfigurationBuilder {
    fun addAndroidTunInbound(
        configuration: EngineConfiguration,
        enableIpv6: Boolean = true,
    ): EngineConfiguration? {
        return try {
            val root = JSONObject(configuration.json)
            val outbounds = root.optJSONArray("outbounds") ?: return null
            if (outbounds.length() == 0) return null

            // Never overwrite caller-provided inbound definitions or silently
            // compose an unknown multi-inbound configuration.
            if (root.has("inbounds")) return null

            val settings = JSONObject()
                .put("name", AndroidVpnTunnelSpec.INTERFACE_NAME)
                .put("mtu", AndroidVpnTunnelSpec.MTU)
                .put("gateway", JSONArray().put(AndroidVpnTunnelSpec.IPV4_ADDRESS_CIDR).apply {
                    if (enableIpv6) put(AndroidVpnTunnelSpec.IPV6_ADDRESS_CIDR)
                })

            val inbound = JSONObject()
                .put("tag", AndroidVpnTunnelSpec.INBOUND_TAG)
                .put("protocol", "tun")
                .put("settings", settings)

            root.put("inbounds", JSONArray().put(inbound))
            EngineConfiguration(root.toString())
        } catch (_: Exception) {
            null
        }
    }
}

/** Single source of truth shared by the Xray inbound and Android Builder. */
internal object AndroidVpnTunnelSpec {
    const val INTERFACE_NAME = "m3vpn0"
    const val INBOUND_TAG = "tun-in"
    const val MTU = 1500

    const val IPV4_ADDRESS = "10.64.0.1"
    const val IPV4_PREFIX = 30
    const val IPV4_ADDRESS_CIDR = "10.64.0.1/30"
    const val IPV4_ROUTE = "0.0.0.0"
    const val IPV4_ROUTE_PREFIX = 0

    const val IPV6_ADDRESS = "fd64:6d33:7670::1"
    const val IPV6_PREFIX = 126
    const val IPV6_ADDRESS_CIDR = "fd64:6d33:7670::1/126"
    const val IPV6_ROUTE = "::"
    const val IPV6_ROUTE_PREFIX = 0

    const val IPV4_DNS = "1.1.1.1"
    const val IPV6_DNS = "2606:4700:4700::1111"
}
