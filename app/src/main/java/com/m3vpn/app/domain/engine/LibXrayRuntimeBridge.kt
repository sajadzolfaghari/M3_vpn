package com.m3vpn.app.domain.engine

import org.json.JSONArray
import org.json.JSONObject

/**
 * Small lifecycle boundary around the pinned libXray API.
 *
 * The caller must own a dedicated Android process for the runtime. Do not share
 * this process with NativeValidationService: libXray keeps process-wide Go state.
 */
internal interface LibXrayRuntimeInvoker {
    fun registerSocketControllers(protectFd: (Long) -> Boolean)
    fun setTunFlowAdmission(admission: ((String, String, Long, String, Long) -> Boolean)?)
    fun setDns(protectFd: (Long) -> Boolean, endpoint: String)
    fun resetDns()
    fun invoke(request: String): String
}

sealed interface XrayRuntimeStartResult {
    data object Started : XrayRuntimeStartResult
    data object AlreadyRunning : XrayRuntimeStartResult
    data object InvalidConfiguration : XrayRuntimeStartResult
    data object Unavailable : XrayRuntimeStartResult
    data object Failed : XrayRuntimeStartResult
}

sealed interface XrayRuntimeStopResult {
    data object Stopped : XrayRuntimeStopResult
    data object AlreadyStopped : XrayRuntimeStopResult
    data object Unavailable : XrayRuntimeStopResult
    data object Failed : XrayRuntimeStopResult
}

/**
 * API-v3 managed lifecycle adapter. It injects the Android TUN descriptor into
 * the Xray root env object; libXray v26.12.22 no longer exposes SetTunFd.
 */
internal class LibXrayRuntimeBridge(
    private val invoker: LibXrayRuntimeInvoker,
) {
    @Synchronized
    fun start(
        configuration: EngineConfiguration,
        tunFileDescriptor: Int,
        protectFd: (Long) -> Boolean,
        dnsEndpoint: String? = null,
    ): XrayRuntimeStartResult {
        if (tunFileDescriptor < 0 || dnsEndpoint?.isBlank() == true) return XrayRuntimeStartResult.InvalidConfiguration
        val configWithTun = addTunDescriptor(configuration.json, tunFileDescriptor)
            ?: return XrayRuntimeStartResult.InvalidConfiguration

        val running = readRunningState() ?: return XrayRuntimeStartResult.Unavailable
        if (running) return XrayRuntimeStartResult.AlreadyRunning

        return try {
            invoker.registerSocketControllers(protectFd)
            invoker.setTunFlowAdmission { _, _, _, _, _ -> true }
            dnsEndpoint?.let { endpoint ->
                invoker.setDns(protectFd, endpoint)
            }

            val response = invokeMethod(
                method = "runXray",
                payload = JSONObject().put("xrayJson", configWithTun),
            )
            if (!response.optBoolean("success", false)) {
                cleanupAfterFailedStart()
                return XrayRuntimeStartResult.Failed
            }

            if (readRunningState() != true) {
                cleanupAfterFailedStart()
                XrayRuntimeStartResult.Failed
            } else {
                XrayRuntimeStartResult.Started
            }
        } catch (_: Exception) {
            cleanupAfterFailedStart()
            XrayRuntimeStartResult.Unavailable
        } catch (_: LinkageError) {
            cleanupAfterFailedStart()
            XrayRuntimeStartResult.Unavailable
        }
    }

    @Synchronized
    fun stop(): XrayRuntimeStopResult {
        val running = readRunningState() ?: return XrayRuntimeStopResult.Unavailable
        if (!running) {
            return try {
                invoker.resetDns()
                invoker.setTunFlowAdmission(null)
                XrayRuntimeStopResult.AlreadyStopped
            } catch (_: Exception) {
                XrayRuntimeStopResult.Unavailable
            } catch (_: LinkageError) {
                XrayRuntimeStopResult.Unavailable
            }
        }

        return try {
            val response = invokeMethod("stopXray")
            if (!response.optBoolean("success", false)) {
                XrayRuntimeStopResult.Failed
            } else {
                invoker.resetDns()
                invoker.setTunFlowAdmission(null)
                if (readRunningState() == false) {
                    XrayRuntimeStopResult.Stopped
                } else {
                    XrayRuntimeStopResult.Failed
                }
            }
        } catch (_: Exception) {
            XrayRuntimeStopResult.Unavailable
        } catch (_: LinkageError) {
            XrayRuntimeStopResult.Unavailable
        }
    }

    private fun cleanupAfterFailedStart() {
        runCatching { invoker.invoke(request("stopXray").toString()) }
        runCatching { invoker.resetDns() }
        runCatching { invoker.setTunFlowAdmission(null) }
    }

    private fun readRunningState(): Boolean? {
        return try {
            val response = invokeMethod("getXrayState")
            if (!response.optBoolean("success", false)) {
                null
            } else {
                response.optJSONObject("data")?.let { data ->
                    if (data.has("running") && data.opt("running") is Boolean) {
                        data.getBoolean("running")
                    } else null
                }
            }
        } catch (_: Exception) {
            null
        } catch (_: LinkageError) {
            null
        }
    }

    private fun invokeMethod(method: String, payload: JSONObject? = null): JSONObject {
        val envelope = request(method, payload)
        return JSONObject(invoker.invoke(envelope.toString()))
    }

    private fun request(method: String, payload: JSONObject? = null): JSONObject =
        JSONObject()
            .put("apiVersion", 3)
            .put("method", method)
            .apply { if (payload != null) put("payload", payload) }

    private fun addTunDescriptor(json: String, fd: Int): String? {
        return try {
            val root = JSONObject(json)
            val existingEnv = root.opt("env")
            if (existingEnv != null && existingEnv !is JSONObject) {
                null
            } else {
                val env = (existingEnv as? JSONObject) ?: JSONObject()
                env.put("xray.tun.fd", fd.toString())
                root.put("env", env).toString()
            }
        } catch (_: Exception) {
            null
        }
    }
}
