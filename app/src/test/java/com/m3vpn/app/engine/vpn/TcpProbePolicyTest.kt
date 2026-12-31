package com.m3vpn.app.engine.vpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TcpProbePolicyTest {
    @Test fun acceptsVerifiedLowLatencyAndRejectsInvalidSamples() {
        assertTrue(TcpProbePolicy.isTrusted(TcpProbeSample(1, true, true)))
        assertTrue(TcpProbePolicy.isTrusted(TcpProbeSample(0, true, true)))
        assertFalse(TcpProbePolicy.isTrusted(TcpProbeSample(-1, true, true)))
        assertFalse(TcpProbePolicy.isTrusted(TcpProbeSample(80, false, true)))
        assertFalse(TcpProbePolicy.isTrusted(TcpProbeSample(80, true, false)))
        assertTrue(TcpProbePolicy.isTrusted(TcpProbeSample(80, true, true)))
    }

    @Test fun aggregateRequiresTwoTrustedSamples() {
        val good = TcpProbeSample(80, true, true)
        val bad = TcpProbeSample(2, false, true)
        assertEquals(null, TcpProbePolicy.aggregate(listOf(good, bad)))
        assertEquals(90L, TcpProbePolicy.aggregate(listOf(good, TcpProbeSample(100, true, true), bad)))
        assertEquals(null, TcpProbePolicy.aggregate(emptyList()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidMinimum() {
        TcpProbePolicy.aggregate(emptyList(), 0)
    }

    @Test fun medianIsOrderIndependent() {
        assertEquals(80L, TcpProbePolicy.median(listOf(100, 60, 80)))
        assertEquals(90L, TcpProbePolicy.median(listOf(100, 80)))
        assertEquals(null, TcpProbePolicy.median(emptyList()))
    }
}
