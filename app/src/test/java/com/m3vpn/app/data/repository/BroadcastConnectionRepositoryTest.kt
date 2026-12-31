package com.m3vpn.app.data.repository

import android.content.Context
import com.m3vpn.app.domain.model.AppError
import com.m3vpn.app.domain.model.ConnectionState
import com.m3vpn.app.engine.vpn.VpnConnectionEvents
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BroadcastConnectionRepositoryTest {
    @Test fun mapsRuntimeLifecycleBroadcastsToConnectionState() {
        val context = RuntimeEnvironment.getApplication() as Context
        val repository = BroadcastConnectionRepository(context)

        VpnConnectionEvents.publish(
            context,
            VpnConnectionEvents.STATE_CONNECTING,
            serverId = "server-1"
        )
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(ConnectionState.Connecting("server-1"), repository.state.value)

        VpnConnectionEvents.publish(
            context,
            VpnConnectionEvents.STATE_CONNECTED,
            serverId = "server-1",
            connectedAt = 1234L
        )
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(ConnectionState.Connected("server-1", 1234L), repository.state.value)

        VpnConnectionEvents.publish(
            context,
            VpnConnectionEvents.STATE_DISCONNECTING,
            serverId = "server-1"
        )
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(ConnectionState.Disconnecting, repository.state.value)

        VpnConnectionEvents.publish(context, VpnConnectionEvents.STATE_IDLE)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(ConnectionState.Idle, repository.state.value)
    }

    @Test fun mapsUnknownErrorsToEngineFailureAndKnownErrorsExactly() {
        val context = RuntimeEnvironment.getApplication() as Context
        val repository = BroadcastConnectionRepository(context)

        VpnConnectionEvents.publish(
            context,
            VpnConnectionEvents.STATE_ERROR,
            serverId = "server-2",
            errorCode = AppError.PermissionDenied.name
        )
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(ConnectionState.Error(AppError.PermissionDenied), repository.state.value)

        VpnConnectionEvents.publish(
            context,
            VpnConnectionEvents.STATE_ERROR,
            errorCode = "UNRECOGNIZED"
        )
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(ConnectionState.Error(AppError.EngineFailure), repository.state.value)
    }
}
