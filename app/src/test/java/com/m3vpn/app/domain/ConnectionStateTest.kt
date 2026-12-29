package com.m3vpn.app.domain
import com.m3vpn.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test
class ConnectionStateTest {
    @Test fun idleMessage() { assertEquals("آماده اتصال", ConnectionState.Idle.persianMessage()) }
    @Test fun permissionMessage() { assertEquals("مجوز اتصال VPN صادر نشد", ConnectionState.Error(AppError.PermissionDenied).persianMessage()) }
    @Test fun connectingKeepsId() { assertEquals("s1", ConnectionState.Connecting("s1").serverId) }
}