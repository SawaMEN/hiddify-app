package com.hiddify.hiddify.nativecore

import android.content.Context
import com.hiddify.core.mobile.Mobile
import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal object NativeAdaptiveConnect {
    data class Preferences(val enabled: Boolean = false, val selector: String = "", val probe: String = "") {
        fun valid(): Boolean {
            if (selector.isBlank() || selector != selector.trim()) return false
            val uri = try { URI(probe) } catch (_: java.net.URISyntaxException) { return false }
            return uri.scheme == "https" && !uri.host.isNullOrBlank() &&
                uri.rawUserInfo == null && uri.rawFragment == null && uri.port in listOf(-1, 443)
        }
    }

    enum class Status { IDLE, ACTIVE, UNAVAILABLE }
    private val currentStatus = MutableStateFlow(Status.IDLE)
    val status = currentStatus.asStateFlow()

    private val attachMethod by lazy {
        try {
            Mobile::class.java.getMethod(
                "attachAdaptiveConnect", String::class.java, String::class.java, String::class.java,
                Int::class.javaPrimitiveType!!, Boolean::class.javaPrimitiveType!!, Boolean::class.javaPrimitiveType!!,
            )
        } catch (_: NoSuchMethodException) {
            null
        } catch (_: LinkageError) {
            null
        }
    }

    fun supported(): Boolean = attachMethod != null

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences("local_adaptive_connect", Context.MODE_PRIVATE)

    fun load(context: Context): Preferences = preferences(context).let {
        Preferences(it.getBoolean("enabled", false), it.getString("selector", "").orEmpty(), it.getString("probe", "").orEmpty())
    }

    fun save(context: Context, value: Preferences) {
        preferences(context).edit().putBoolean("enabled", value.enabled)
            .putString("selector", value.selector).putString("probe", value.probe).apply()
    }

    fun attach(value: Preferences): Session? {
        if (!value.enabled) {
            currentStatus.value = Status.IDLE
            return null
        }
        val method = attachMethod
        if (method == null || !value.valid()) {
            unavailable()
            return null
        }
        try {
            val policy = """{"version":1,"enabled":true,"failureThreshold":2,"recoveryThreshold":3,"cooldownSeconds":30,"maxAgeSeconds":90,"failback":false}"""
            val handle = method.invoke(null, policy, value.selector, value.probe, 30, false, false)
            if (handle != null) {
                currentStatus.value = Status.ACTIVE
                return Session(handle)
            }
        } catch (_: ReflectiveOperationException) {
            // The capability is optional; do not interrupt a connected VPN.
        } catch (_: LinkageError) {
            // An experimental SDK with incompatible JNI bindings remains optional.
        }
        unavailable()
        return null
    }

    fun unavailable() { currentStatus.value = Status.UNAVAILABLE }
    fun stopped() { currentStatus.value = Status.IDLE }

    class Session(private val handle: Any) {
        fun close() {
            try {
                handle.javaClass.getMethod("close").invoke(handle)
            } catch (_: ReflectiveOperationException) {
                // Core teardown also cancels the session via its instance context.
            } catch (_: LinkageError) {
                // Continue ordinary Core teardown.
            } finally {
                stopped()
            }
        }
    }
}
