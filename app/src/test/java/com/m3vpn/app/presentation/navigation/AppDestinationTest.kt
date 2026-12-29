package com.m3vpn.app.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDestinationTest {
    @Test
    fun topLevelDestinationsContainExactlyFourUniqueRoutes() {
        val destinations = AppDestination.topLevel
        assertEquals(4, destinations.size)
        assertEquals(destinations.size, destinations.map { it.route }.toSet().size)
    }

    @Test
    fun homeIsTheStartDestination() {
        assertEquals(AppDestination.HOME, AppDestination.startDestination)
        assertTrue(AppDestination.topLevel.first() == AppDestination.HOME)
    }

    @Test
    fun allRequiredSectionsArePresent() {
        assertTrue(AppDestination.topLevel.contains(AppDestination.SERVERS))
        assertTrue(AppDestination.topLevel.contains(AppDestination.SUBSCRIPTION))
        assertTrue(AppDestination.topLevel.contains(AppDestination.SETTINGS))
    }
}
