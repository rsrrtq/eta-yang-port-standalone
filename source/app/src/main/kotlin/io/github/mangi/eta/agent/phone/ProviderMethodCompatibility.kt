package io.github.mangi.eta.agent.phone

import java.lang.reflect.InvocationTargetException

/** Select by the actual Binder signature; never retry an operation after invocation. */
internal object ProviderMethodCompatibility {
    fun invoke(type: Class<*>, target: Any?, name: String, candidates: List<Array<out Any?>>): Any? {
        for (arguments in candidates) {
            val methods = type.methods.filter { method ->
                method.name == name && method.parameterTypes.size == arguments.size &&
                    method.parameterTypes.zip(arguments.asList()).all { (parameter, value) ->
                        if (value == null) !parameter.isPrimitive
                        else parameter.isInstance(value) ||
                            (parameter == Integer.TYPE && value is Int)
                    }
            }
            if (methods.size != 1) continue
            return try {
                methods.single().invoke(target, *arguments)
            } catch (failure: InvocationTargetException) {
                throw failure.targetException
            }
        }
        PhoneOperation.error("PHONE_PROTOCOL_UNSUPPORTED", "当前系统的原生接口协议不兼容：$name")
    }
}
