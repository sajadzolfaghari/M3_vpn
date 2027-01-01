package com.m3vpn.app.domain.engine

import android.content.Context
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.junit.runner.RunWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
class PattngXrayRuntimeBridgeTest {
    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Test
    fun startsCoreWithOriginalTunDescriptorAndKeepsLifecycleManaged() {
        val invoker = FakePattngInvoker()
        val bridge = PattngXrayRuntimeBridge(invoker)

        val result = bridge.start(
            context,
            EngineConfiguration(
                """{"inbounds":[{"tag":"tun-in","protocol":"tun","settings":{"mtu":1500}}],"outbounds":[{"protocol":"freedom"}]}"""
            ),
            tunFileDescriptor = 43,
        )

        assertEquals(PattngRuntimeStartResult.Started, result)
        assertEquals(43, invoker.startedFd)
        assertTrue(invoker.initialized)
        assertTrue(invoker.running)
    }

    @Test
    fun rejectsConfigWithoutTunInboundBeforeNativeInitialization() {
        val invoker = FakePattngInvoker()
        val result = PattngXrayRuntimeBridge(invoker).start(
            context,
            EngineConfiguration("""{"outbounds":[{"protocol":"freedom"}]}"""),
            tunFileDescriptor = 4,
        )

        assertEquals(PattngRuntimeStartResult.InvalidConfiguration, result)
        assertFalse(invoker.initialized)
        assertEquals(-1, invoker.startedFd)
    }

    @Test
    fun refusesDuplicateStartWhenCoreAlreadyRunning() {
        val invoker = FakePattngInvoker(initiallyRunning = true)
        val result = PattngXrayRuntimeBridge(invoker).start(
            context,
            EngineConfiguration(
                """{"inbounds":[{"protocol":"tun"}],"outbounds":[{"protocol":"freedom"}]}"""
            ),
            tunFileDescriptor = 5,
        )

        assertEquals(PattngRuntimeStartResult.AlreadyRunning, result)
        assertEquals(-1, invoker.startedFd)
    }

    @Test
    fun stopsRunningCoreAndVerifiesState() {
        val invoker = FakePattngInvoker(initiallyRunning = true)
        val result = PattngXrayRuntimeBridge(invoker).stop()

        assertEquals(PattngRuntimeStopResult.Stopped, result)
        assertFalse(invoker.running)
    }

    private class FakePattngInvoker(
        initiallyRunning: Boolean = false,
    ) : PattngXrayRuntimeInvoker {
        var initialized = false
        var running = initiallyRunning
        var startedFd = -1

        override fun initialize(context: Context) {
            initialized = true
        }

        override fun start(configurationJson: String, tunFileDescriptor: Int) {
            startedFd = tunFileDescriptor
            running = true
        }

        override fun stop() {
            running = false
        }

        override fun isRunning(): Boolean = running

        override fun version(): String = "test"
    }
}
