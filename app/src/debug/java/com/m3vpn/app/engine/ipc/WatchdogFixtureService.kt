package com.m3vpn.app.engine.ipc

import com.m3vpn.app.domain.engine.NativeValidationResult
import java.io.File

/** Debug-only synthetic worker; never invokes JNI or consumes real configuration. */
class WatchdogFixtureService : NativeValidationService() {
    override fun validateForRequest(config: String): NativeValidationResult {
        if (config == "BLOCK") {
            File(cacheDir, MARKER).writeText("started")
            Thread.sleep(30_000)
        }
        return NativeValidationResult.VALID
    }

    companion object {
        const val MARKER = "watchdog-fixture-started"
    }
}
