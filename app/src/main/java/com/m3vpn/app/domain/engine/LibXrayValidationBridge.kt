package com.m3vpn.app.domain.engine

import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** Transport boundary; production JNI wiring is deliberately separate. */
fun interface LibXrayInvoker {
    fun invoke(request: String): String
}

/** Wire contract verified against libXray v26.12.22. Never log wire content. */
internal object LibXrayValidationCodec {
    fun encode(config: String): String =
        JSONObject()
            .put("apiVersion", 3)
            .put("method", "testXray")
            .put("payload", JSONObject().put("xrayJson", config))
            .toString()

    fun decode(response: String): NativeValidationResult {
        val envelope = JSONObject(response)
        if (!envelope.has("success") || envelope.opt("success") !is Boolean) {
            return NativeValidationResult.UNAVAILABLE
        }
        return if (envelope.getBoolean("success")) {
            NativeValidationResult.VALID
        } else {
            // A negative native envelope can also represent an infrastructure error.
            // Without typed error classification, do not mislabel it as invalid input.
            NativeValidationResult.UNAVAILABLE
        }
    }
}

/** Inject a fake in tests or an isolated native transport in a future release. */
class LibXrayValidationBridge(
    private val invoker: LibXrayInvoker,
) : NativeConfigValidator {
    override fun validate(json: String): NativeValidationResult {
        if (json.isBlank()) return NativeValidationResult.INVALID
        return try {
            LibXrayValidationCodec.decode(invoker.invoke(LibXrayValidationCodec.encode(json)))
        } catch (e: CancellationException) {
            throw e
        } catch (_: LinkageError) {
            NativeValidationResult.UNAVAILABLE
        } catch (_: Exception) {
            NativeValidationResult.UNAVAILABLE
        }
    }
}
