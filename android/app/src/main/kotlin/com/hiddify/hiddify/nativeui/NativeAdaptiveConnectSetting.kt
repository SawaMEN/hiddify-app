package com.hiddify.hiddify.nativeui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

@Composable
internal fun NativeAdaptiveConnectSetting() {
    if (!remember { NativeAdaptiveConnect.supported() }) return
    val context = LocalContext.current
    val status by NativeAdaptiveConnect.status.collectAsState()
    var open by rememberSaveable { mutableStateOf(false) }
    var enabled by rememberSaveable { mutableStateOf(false) }
    var selector by rememberSaveable { mutableStateOf("") }
    var probe by rememberSaveable { mutableStateOf("") }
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
            open = true
        },
        summary,
    )
    if (!open) return

    val value = NativeAdaptiveConnect.Preferences(enabled, selector.trim(), probe.trim())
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
