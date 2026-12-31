package com.m3vpn.app.domain.engine

/**
 * Late-bound adapter for the gomobile Java binding shipped by libXray v26.12.22.
 *
 * Reflection keeps the AAR optional: normal Debug and Release builds compile without
 * the native artifact. The checksum-gated Debug build resolves libXray.LibXray.invoke
 * at runtime. Callers must use the isolated validation process; never invoke JNI on
 * the main app process.
 */
internal class ReflectiveLibXrayInvoker : LibXrayInvoker {
    override fun invoke(request: String): String {
        val bindingClass = Class.forName(BINDING_CLASS)
        val invokeMethod = bindingClass.getMethod(INVOKE_METHOD, String::class.java)
        check(java.lang.reflect.Modifier.isStatic(invokeMethod.modifiers)) {
            "Unexpected libXray binding shape"
        }
        return invokeMethod.invoke(null, request) as? String
            ?: throw IllegalStateException("libXray returned no response")
    }

    private companion object {
        const val BINDING_CLASS = "libXray.LibXray"
        const val INVOKE_METHOD = "invoke"
    }
}
