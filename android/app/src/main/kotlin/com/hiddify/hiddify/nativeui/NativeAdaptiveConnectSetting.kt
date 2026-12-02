package com.hiddify.hiddify.nativeui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hiddify.hiddify.R
import com.hiddify.hiddify.bg.BoxService
import com.hiddify.hiddify.nativecore.NativeAdaptiveConnect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun NativeAdaptiveConnectSetting() {
    if (!remember { NativeAdaptiveConnect.supported() }) return
    val context = LocalContext.current
    val status by NativeAdaptiveConnect.status.collectAsState()
    val history by NativeAdaptiveConnect.history.collectAsState()
    var open by rememberSaveable { mutableStateOf(false) }
    var enabled by rememberSaveable { mutableStateOf(false) }
    var selector by rememberSaveable { mutableStateOf("") }
    var probe by rememberSaveable { mutableStateOf("") }
    var recordHistory by rememberSaveable { mutableStateOf(false) }
    val summary = when (status) {
        NativeAdaptiveConnect.Status.IDLE -> R.string.native_adaptive_summary
        NativeAdaptiveConnect.Status.ACTIVE -> R.string.native_adaptive_running
        NativeAdaptiveConnect.Status.UNAVAILABLE -> R.string.native_adaptive_unavailable
    }
    NativeSettingsLink(
        R.string.native_adaptive_title,
        R.drawable.native_route,
        {
            val saved = NativeAdaptiveConnect.load(context)
            enabled = saved.enabled
            selector = saved.selector
            probe = saved.probe
            recordHistory = saved.recordHistory
            if (saved.recordHistory) BoxService.requestAdaptiveHistory(clear = false)
            open = true
        },
        summary,
    )
    if (!open) return

    val value = NativeAdaptiveConnect.Preferences(enabled, selector.trim(), probe.trim(), recordHistory)
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.native_adaptive_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.native_adaptive_enable))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedTextField(
                    value = selector, onValueChange = { selector = it }, singleLine = true,
                    label = { Text(stringResource(R.string.native_adaptive_selector)) },
                )
                OutlinedTextField(
                    value = probe, onValueChange = { probe = it }, singleLine = true,
                    label = { Text(stringResource(R.string.native_adaptive_probe)) },
                )
                Text(stringResource(R.string.native_adaptive_help))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.native_adaptive_history_opt_in), Modifier.weight(1f))
                    Switch(checked = recordHistory, onCheckedChange = { recordHistory = it })
                }
                if (status == NativeAdaptiveConnect.Status.ACTIVE && recordHistory) {
                    Row {
                        NativeTextButton(onClick = { BoxService.requestAdaptiveHistory(clear = false) }) {
                            Text(stringResource(R.string.native_adaptive_history_refresh))
                        }
                        NativeTextButton(onClick = { BoxService.requestAdaptiveHistory(clear = true) }) {
                            Text(stringResource(R.string.native_adaptive_history_clear))
                        }
                    }
                    history?.let { snapshot ->
                        Text(stringResource(R.string.native_adaptive_history_active, snapshot.activeTag))
                        snapshot.rows.forEach { row ->
                            Text(stringResource(R.string.native_adaptive_history_row, row.tag, row.passed, row.failed))
                        }
                    }
                }
                if (status == NativeAdaptiveConnect.Status.ACTIVE) AdaptiveConnectivitySetting()
            }
        },
        confirmButton = {
            NativeTextButton(
                enabled = !enabled || value.valid(),
                onClick = {
                    NativeAdaptiveConnect.save(context, value)
                    BoxService.refreshAdaptiveConnect()
                    open = false
                },
            ) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = {
            NativeTextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun AdaptiveConnectivitySetting() {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var resolverIP by remember { mutableStateOf("") }
    var resolverName by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<NativeAdaptiveConnect.ConnectivityReport?>(null) }
    var exportReport by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<Int?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val json = exportReport
        exportReport = null
        if (uri != null && json != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val output = resolver.openOutputStream(uri, "wt") ?: error("No output stream")
                        output.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
                    }
                    message = R.string.native_connectivity_saved
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    message = R.string.native_connectivity_save_failed
                }
            }
        }
    }

    Text(stringResource(R.string.native_connectivity_title))
    OutlinedTextField(host, { host = it }, singleLine = true,
        label = { Text(stringResource(R.string.native_connectivity_host)) })
    OutlinedTextField(resolverIP, { resolverIP = it }, singleLine = true,
        label = { Text(stringResource(R.string.native_connectivity_dns_ip)) })
    OutlinedTextField(resolverName, { resolverName = it }, singleLine = true,
        label = { Text(stringResource(R.string.native_connectivity_dns_name)) })
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = consent, onCheckedChange = { consent = it })
        Text(stringResource(R.string.native_connectivity_consent))
    }
    Row {
        NativeTextButton(
            enabled = consent && !busy && exportReport == null &&
                listOf(host, resolverIP, resolverName).all { it.trim().length in 1..253 },
            onClick = {
                val target = host.trim()
                val dnsIP = resolverIP.trim()
                val dnsName = resolverName.trim().lowercase()
                consent = false
                busy = true
                report = null
                message = null
                scope.launch {
                    try {
                        report = BoxService.checkAdaptiveConnectivity(target, dnsIP, dnsName)
                        message = when (report?.complete) {
                            true -> R.string.native_connectivity_ready
                            false -> R.string.native_connectivity_partial
                            null -> R.string.native_connectivity_failed
                        }
                    } finally {
                        busy = false
                    }
                }
            },
        ) { Text(stringResource(if (busy) R.string.native_connectivity_running else R.string.native_connectivity_check)) }
        report?.let { result ->
            NativeTextButton(enabled = exportReport == null, onClick = {
                exportReport = result.json
                try {
                    export.launch("VetrOFF-connectivity.json")
                } catch (_: android.content.ActivityNotFoundException) {
                    exportReport = null
                    message = R.string.native_connectivity_save_failed
                }
            }) { Text(stringResource(R.string.native_connectivity_export)) }
        }
    }
    message?.let { Text(stringResource(it)) }
}
