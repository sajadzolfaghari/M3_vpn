package com.m3vpn.app.domain.engine

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibXrayRuntimeBridgeTest {
    @Test
    fun startInjectsTunFdAndRunsManagedInstance() {
        val invoker = FakeRuntimeInvoker()
        val bridge = LibXrayRuntimeBridge(invoker)
        var protectedFd = -1L

        val result = bridge.start(
            configuration = EngineConfiguration("""{"outbounds":[],"env":{"existing":"value"}}"""),
            tunFileDescriptor = 42,
            protectFd = { fd -> protectedFd = fd; true },
            dnsEndpoint = "1.1.1.1:53",
        )

        assertEquals(XrayRuntimeStartResult.Started, result)
        assertTrue(invoker.socketProtector?.invoke(42L) == true)
        assertEquals(42L, protectedFd)
        assertTrue(invoker.controllersRegistered)
        assertTrue(invoker.dnsConfigured)
        assertTrue(invoker.flowAdmissionEnabled)
        val runRequest = invoker.requests.first { it.optString("method") == "runXray" }
        val config = JSONObject(runRequest.getJSONObject("payload").getString("xrayJson"))
        assertEquals("42", config.getJSONObject("env").getString("xray.tun.fd"))
        assertEquals("value", config.getJSONObject("env").getString("existing"))
    }

    @Test
    fun refusesInvalidConfigurationBeforeCallingNativeApi() {
        val invoker = FakeRuntimeInvoker()
        val result = LibXrayRuntimeBridge(invoker).start(
            EngineConfiguration("not-json"),
            tunFileDescriptor = 4,
            protectFd = { true },
        )

        assertEquals(XrayRuntimeStartResult.InvalidConfiguration, result)
        assertTrue(invoker.requests.isEmpty())
        assertFalse(invoker.controllersRegistered)
    }

    @Test
    fun doesNotStartWhenManagedInstanceIsAlreadyRunning() {
        val invoker = FakeRuntimeInvoker(initiallyRunning = true)
        val result = LibXrayRuntimeBridge(invoker).start(
            EngineConfiguration("""{"outbounds":[]}"""),
            tunFileDescriptor = 7,
            protectFd = { true },
        )

        assertEquals(XrayRuntimeStartResult.AlreadyRunning, result)
        assertFalse(invoker.controllersRegistered)
    }

    @Test
    fun stopStopsCoreThenResetsProcessDnsAndFlowAdmission() {
        val invoker = FakeRuntimeInvoker(initiallyRunning = true)
        val result = LibXrayRuntimeBridge(invoker).stop()

        assertEquals(XrayRuntimeStopResult.Stopped, result)
        assertTrue(invoker.dnsReset)
        assertFalse(invoker.flowAdmissionEnabled)
        assertTrue(invoker.requests.any { it.optString("method") == "stopXray" })
    }

    private class FakeRuntimeInvoker(initiallyRunning: Boolean = false) : LibXrayRuntimeInvoker {
        val requests = mutableListOf<JSONObject>()
        var running = initiallyRunning
        var controllersRegistered = false
        var socketProtector: ((Long) -> Boolean)? = null
        var dnsConfigured = false
        var dnsReset = false
        var flowAdmissionEnabled = false

        override fun registerSocketControllers(protectFd: (Long) -> Boolean) {
            controllersRegistered = true
            socketProtector = protectFd
        }

        override fun setTunFlowAdmission(
            admission: ((String, String, Long, String, Long) -> Boolean)?,
        ) {
            flowAdmissionEnabled = admission != null
        }

        override fun setDns(protectFd: (Long) -> Boolean, endpoint: String) {
            dnsConfigured = endpoint == "1.1.1.1:53"
        }

        override fun resetDns() {
            dnsReset = true
        }

        override fun invoke(request: String): String {
            val json = JSONObject(request)
            requests += json
            return when (json.optString("method")) {
                "getXrayState" -> """{"success":true,"data":{"running":$running},"error":""}"""
                "runXray" -> {
                    running = true
                    """{"success":true,"data":{},"error":""}"""
                }
                "stopXray" -> {
                    running = false
                    """{"success":true,"data":{},"error":""}"""
                }
                else -> """{"success":false,"data":null,"error":"unexpected"}"""
            }
        }
    }
}
