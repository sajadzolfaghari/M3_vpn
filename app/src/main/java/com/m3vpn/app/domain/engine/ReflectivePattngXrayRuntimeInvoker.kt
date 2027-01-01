package com.m3vpn.app.domain.engine

import android.content.Context
import android.provider.Settings
import android.util.Base64
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy

/**
 * Reflection adapter for the gomobile API exposed by
 * patterniha/AndroidLibXrayLite at the pinned PoC revision.
 *
 * Reflection keeps regular builds independent from the locally/CI-built AAR.
 */
internal class ReflectivePattngXrayRuntimeInvoker : PattngXrayRuntimeInvoker {
    private var controller: Any? = null
    private var callbackProxy: Any? = null
    private var libv2rayClass: Class<*>? = null

    @Synchronized
    override fun initialize(context: Context) {
        if (controller != null) return

        val applicationContext = context.applicationContext
        val seqClass = Class.forName("go.Seq")
        seqClass.getMethod("setContext", Context::class.java).invoke(null, applicationContext)

        val binding = resolveLibv2rayClass()
        val assetPath = applicationContext.getDir("assets", Context.MODE_PRIVATE).absolutePath
        val deviceId = deviceId(applicationContext)
        binding.getMethod("initCoreEnv", String::class.java, String::class.java)
            .invoke(null, assetPath, deviceId)

        val callbackType = Class.forName("libv2ray.CoreCallbackHandler")
        val callback = Proxy.newProxyInstance(
            callbackType.classLoader,
            arrayOf(callbackType),
            InvocationHandler { instance, method, args ->
                when (method.name) {
                    "startup", "shutdown", "onEmitStatus" -> 0L
                    "toString" -> "M3vpnPattngCoreCallback"
                    "hashCode" -> System.identityHashCode(instance)
                    "equals" -> instance === args?.getOrNull(0)
                    else -> null
                }
            },
        )
        callbackProxy = callback
        controller = binding.getMethod("newCoreController", callbackType).invoke(null, callback)
            ?: error("PattNG CoreController creation returned null")
    }

    @Synchronized
    override fun start(configurationJson: String, tunFileDescriptor: Int) {
        val core = checkNotNull(controller) { "PattNG CoreController is not initialized" }
        core.javaClass
            .getMethod("startLoop", String::class.java, Integer.TYPE)
            .invoke(core, configurationJson, tunFileDescriptor)
    }

    @Synchronized
    override fun stop() {
        val core = controller ?: return
        core.javaClass.getMethod("stopLoop").invoke(core)
    }

    @Synchronized
    override fun isRunning(): Boolean {
        val core = controller ?: return false
        return core.javaClass.getMethod("getIsRunning").invoke(core) as? Boolean ?: false
    }

    @Synchronized
    override fun version(): String {
        return resolveLibv2rayClass().getMethod("checkVersionX").invoke(null) as? String
            ?: "Unknown"
    }

    private fun resolveLibv2rayClass(): Class<*> {
        libv2rayClass?.let { return it }
        return Class.forName("libv2ray.Libv2ray").also { libv2rayClass = it }
    }

    private fun deviceId(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID,
        ).orEmpty()
        val bytes = androidId.toByteArray(Charsets.UTF_8).copyOf(32)
        return Base64.encodeToString(bytes, Base64.NO_PADDING or Base64.URL_SAFE)
    }
}
