package com.m3vpn.app.domain.engine

import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy

/**
 * Reflection-backed gomobile adapter. This keeps ordinary Debug/Release builds
 * independent from the locally supplied, checksum-gated libXray AAR.
 *
 * Instances and callback proxies must remain alive for the whole runtime session.
 */
internal class ReflectiveLibXrayRuntimeInvoker : LibXrayRuntimeInvoker {
    private var bindingClass: Class<*>? = null
    private var dialerController: Any? = null
    private var tunFlowAdmission: Any? = null
    private var protectCallback: ((Long) -> Boolean)? = null

    override fun registerSocketControllers(protectFd: (Long) -> Boolean) {
        val binding = resolveBindingClass()
        val packageName = binding.name.substringBeforeLast('.')
        val controllerType = Class.forName("$packageName.DialerController")
        val proxy = Proxy.newProxyInstance(
            controllerType.classLoader,
            arrayOf(controllerType),
            InvocationHandler { instance, method, args ->
                when (method.name) {
                    "protectFd" -> {
                        val fd = args?.getOrNull(0) as? Long ?: return@InvocationHandler false
                        protectCallback?.invoke(fd) ?: false
                    }
                    "toString" -> "M3vpnDialerController"
                    "hashCode" -> System.identityHashCode(instance)
                    "equals" -> instance === args?.getOrNull(0)
                    else -> null
                }
            },
        )
        protectCallback = protectFd
        dialerController = proxy
        binding.getMethod("registerDialerController", controllerType).invoke(null, proxy)
        binding.getMethod("registerListenerController", controllerType).invoke(null, proxy)
    }

    override fun setTunFlowAdmission(
        admission: ((String, String, Long, String, Long) -> Boolean)?,
    ) {
        val binding = resolveBindingClass()
        val packageName = binding.name.substringBeforeLast('.')
        val admissionType = Class.forName("$packageName.TunFlowAdmission")
        val proxy = admission?.let { callback ->
            Proxy.newProxyInstance(
                admissionType.classLoader,
                arrayOf(admissionType),
                InvocationHandler { instance, method, args ->
                    when (method.name) {
                        "admit" -> {
                            val values = args ?: return@InvocationHandler false
                            callback(
                                values.getOrNull(0) as? String ?: return@InvocationHandler false,
                                values.getOrNull(1) as? String ?: return@InvocationHandler false,
                                values.getOrNull(2) as? Long ?: return@InvocationHandler false,
                                values.getOrNull(3) as? String ?: return@InvocationHandler false,
                                values.getOrNull(4) as? Long ?: return@InvocationHandler false,
                            )
                        }
                        "toString" -> "M3vpnTunFlowAdmission"
                        "hashCode" -> System.identityHashCode(instance)
                        "equals" -> instance === args?.getOrNull(0)
                        else -> null
                    }
                },
            )
        }
        tunFlowAdmission = proxy
        binding.getMethod("setTunFlowAdmission", admissionType).invoke(null, proxy)
    }

    override fun setDns(protectFd: (Long) -> Boolean, endpoint: String) {
        if (dialerController == null || protectCallback !== protectFd) {
            registerSocketControllers(protectFd)
        }
        val binding = resolveBindingClass()
        val packageName = binding.name.substringBeforeLast('.')
        val controllerType = Class.forName("$packageName.DialerController")
        binding.getMethod("setDNS", controllerType, String::class.java)
            .invoke(null, dialerController, endpoint)
    }

    override fun resetDns() {
        resolveBindingClass().getMethod("resetDNS").invoke(null)
    }

    override fun invoke(request: String): String {
        val method = resolveBindingClass().getMethod("invoke", String::class.java)
        return method.invoke(null, request) as? String
            ?: throw IllegalStateException("libXray returned no response")
    }

    private fun resolveBindingClass(): Class<*> {
        bindingClass?.let { return it }
        var missing: ClassNotFoundException? = null
        for (name in BINDING_CLASSES) {
            try {
                return Class.forName(name).also { bindingClass = it }
            } catch (error: ClassNotFoundException) {
                missing = error
            }
        }
        throw missing ?: ClassNotFoundException("libXray Java binding not found")
    }

    private companion object {
        val BINDING_CLASSES = arrayOf("go.libXray.LibXray", "libXray.LibXray")
    }
}
