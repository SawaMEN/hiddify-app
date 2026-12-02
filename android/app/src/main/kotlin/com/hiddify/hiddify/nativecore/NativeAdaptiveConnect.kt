package com.hiddify.hiddify.nativecore

import android.content.Context
import com.hiddify.core.mobile.Mobile
import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

internal object NativeAdaptiveConnect {
    data class Preferences(
        val enabled: Boolean = false,
        val selector: String = "",
        val probe: String = "",
        val recordHistory: Boolean = false,
    ) {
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
    data class HistoryRow(val tag: String, val passed: Int, val failed: Int)
    data class HistorySnapshot(val activeTag: String, val rows: List<HistoryRow>)
    private val historySnapshot = MutableStateFlow<HistorySnapshot?>(null)
    val history = historySnapshot.asStateFlow()

    data class ConnectivityReport(val json: String, val complete: Boolean)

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
        Preferences(
            it.getBoolean("enabled", false),
            it.getString("selector", "").orEmpty(),
            it.getString("probe", "").orEmpty(),
            it.getBoolean("recordHistory", false),
        )
    }

    fun save(context: Context, value: Preferences) {
        preferences(context).edit().putBoolean("enabled", value.enabled)
            .putString("selector", value.selector).putString("probe", value.probe)
            .putBoolean("recordHistory", value.recordHistory).apply()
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
            val handle = method.invoke(null, policy, value.selector, value.probe, 30, false, value.recordHistory)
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
    fun stopped() {
        historySnapshot.value = null
        currentStatus.value = Status.IDLE
    }

    class Session(private val handle: Any) {
        fun checkConnectivity(host: String, resolverIP: String, resolverName: String): ConnectivityReport? {
            return try {
                val method = handle.javaClass.getMethod(
                    "checkConnectivityJSON", String::class.java, String::class.java,
                    String::class.java, Boolean::class.javaPrimitiveType!!,
                )
                val raw = method.invoke(handle, host, resolverIP, resolverName, true) as? String ?: return null
                if (raw.toByteArray(Charsets.UTF_8).size > 65536) return null
                val report = JSONObject(raw)
                val complete = report.opt("complete") as? Boolean ?: return null
                if (report.optInt("version") != 1 || report.optString("kind") != "connectivity" ||
                    report.optString("scope") != "client-tunnel"
                ) return null
                ConnectivityReport(raw, complete)
            } catch (_: Exception) {
                null
            } catch (_: LinkageError) {
                null
            }
        }

        fun updateHistory(clear: Boolean) {
            try {
                if (clear) handle.javaClass.getMethod("clearHistory").invoke(handle)
                val raw = handle.javaClass.methods.first { it.name.equals("stateJSON", ignoreCase = true) && it.parameterCount == 0 }
                    .invoke(handle) as String
                val snapshot = JSONObject(raw)
                if (snapshot.optInt("version") != 1) {
                    historySnapshot.value = null
                    return
                }
                val history = snapshot.optJSONObject("history")
                val rows = history?.keys()?.asSequence()?.sorted()?.mapNotNull { key ->
                    history.optJSONObject(key)?.let { HistoryRow(key, it.optInt("Passed"), it.optInt("Failed")) }
                }?.toList().orEmpty()
                historySnapshot.value = HistorySnapshot(snapshot.optString("activeTag"), rows)
            } catch (_: Exception) {
                historySnapshot.value = null
            } catch (_: LinkageError) {
                historySnapshot.value = null
            }
        }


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
