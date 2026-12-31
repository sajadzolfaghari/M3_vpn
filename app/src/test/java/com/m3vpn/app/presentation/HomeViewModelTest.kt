package com.m3vpn.app.presentation

import com.m3vpn.app.domain.model.*
import com.m3vpn.app.domain.repository.ConnectionRepository
import com.m3vpn.app.domain.usecase.ObserveConnectionStateUseCase
import com.m3vpn.app.presentation.home.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun cleanup() {
        Dispatchers.resetMain()
    }

    @Test
    fun observesChanges() = runTest(dispatcher) {
        val state = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
        val ping = MutableStateFlow(PingResult())
        val repo = object : ConnectionRepository {
            override val state = state
            override val ping = ping
        }
        val vm = HomeViewModel(ObserveConnectionStateUseCase(repo), ping)
        advanceUntilIdle()
        assertEquals(ConnectionState.Idle, vm.uiState.value.connection)
        state.value = ConnectionState.Connecting("s1")
        advanceUntilIdle()
        assertEquals("در حال اتصال", vm.uiState.value.message)
        state.value = ConnectionState.Error(AppError.PermissionDenied)
        advanceUntilIdle()
        assertEquals(ConnectionState.Error(AppError.PermissionDenied), vm.uiState.value.connection)
    }
}
