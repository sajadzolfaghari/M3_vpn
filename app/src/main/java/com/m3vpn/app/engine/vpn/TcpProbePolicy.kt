package com.m3vpn.app.engine.vpn

/** Result of a direct TCP connection probe, not tunnel or ICMP latency. */
internal data class TcpProbeSample(
    val elapsedMs: Long,
    val networkUnchanged: Boolean,
    val endpointVerified: Boolean
)

internal object TcpProbePolicy {
    const val MIN_TRUSTED_MS = 5L

    fun isTrusted(sample: TcpProbeSample): Boolean =
        sample.endpointVerified &&
            sample.networkUnchanged &&
            sample.elapsedMs >= MIN_TRUSTED_MS

    fun aggregate(samples: List<TcpProbeSample>, minimumSamples: Int = 2): Long? {
        require(minimumSamples > 0)
        val valid = samples.filter(::isTrusted).map { it.elapsedMs }
        return if (valid.size >= minimumSamples) median(valid) else null
    }

    fun median(samples: List<Long>): Long? {
        if (samples.isEmpty()) return null
        val sorted = samples.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid]
        else sorted[mid - 1] + (sorted[mid] - sorted[mid - 1]) / 2
    }
}
