package com.m3vpn.app.domain.engine

/**
 * Late-bound adapter for the gomobile Java binding shipped by libXray v26.12.22.
 *
 * gomobile normally prefixes generated Java packages with "go"; the alternate
 * package is retained for artifacts built with an explicit -javapkg override.
 * Reflection keeps the AAR optional: normal Debug and Release builds compile
 * without the native artifact. The checksum-gated Debug build resolves the
 * package-level Invoke(String) function at runtime. Callers must use the isolated,
 * watchdog-protected validation process; never invoke JNI on the main app process.
 */
internal class ReflectiveLibXrayInvoker : LibXrayInvoker {
    override fun invoke(request: String): String {
        val bindingClass = resolveBindingClass()
        val invokeMethod = bindingClass.getMethod(INVOKE_METHOD, String::class.java)
        check(java.lang.reflect.Modifier.isStatic(invokeMethod.modifiers)) {
            "Unexpected libXray binding shape"
        }
        return invokeMethod.invoke(null, request) as? String
            ?: throw IllegalStateException("libXray returned no response")
    }

    private fun resolveBindingClass(): Class<*> {
        var missing: ClassNotFoundException? = null
        for (name in BINDING_CLASSES) {
            try {
                return Class.forName(name)
            } catch (error: ClassNotFoundException) {
                missing = error
            }
        }
        throw missing ?: ClassNotFoundException("libXray Java binding not found")
    }

    private companion object {
        val BINDING_CLASSES = arrayOf("go.libXray.LibXray", "libXray.LibXray")
        const val INVOKE_METHOD = "invoke"
    }
}
