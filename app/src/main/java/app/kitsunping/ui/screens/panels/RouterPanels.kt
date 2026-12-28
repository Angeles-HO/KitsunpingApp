package app.kitsunping.ui.screens.panels

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.CheckCircle
import app.kitsunping.ui.components.KitsuneChoice
import app.kitsunping.ui.components.KitsuneNotice
import app.kitsunping.ui.components.KitsuneActionRow
import app.kitsunping.ui.components.KitsuneSwitchRow
import app.kitsunping.ui.components.KitsuneValueRow
import app.kitsunping.ui.components.KitsuneDialog
import app.kitsunping.ui.components.KitsuneScreen
import app.kitsunping.ui.components.CardTone
import app.kitsunping.ui.components.KitsuneCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.kitsunping.R
import app.kitsunping.ui.screens.displayModuleValue

/** Shown once a router is linked. */
@Composable
fun RouterStatusPanel(
    hideIp: Boolean,
    routerIp: String,
    routerId: String,
    hasToken: Boolean,
    policyEventName: String,
    onToggleHideIp: () -> Unit,
    onRequestUnpairRouter: () -> Unit
) {
    val hidden = stringResource(R.string.hidden)
    KitsuneCard(
        title = stringResource(R.string.paired),
        icon = Icons.Outlined.CheckCircle,
        info = stringResource(R.string.router_status_info),
        tone = CardTone.Accent,
        spacing = 8.dp,
        action = {
            IconButton(onClick = onToggleHideIp) {
                Icon(
                    imageVector = if (hideIp) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = stringResource(if (hideIp) R.string.show_sensitive_data else R.string.hide_sensitive_data)
                )
            }
        }
    ) {
        Text(stringResource(R.string.ip_value, if (hideIp) hidden else routerIp.ifBlank { "-" }), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.router_id, if (hideIp) hidden else routerId.ifBlank { "-" }), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.token_status, if (hasToken) "OK" else stringResource(R.string.no)), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.daemon_event, displayModuleValue(policyEventName)), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
            onClick = onRequestUnpairRouter,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Text(stringResource(R.string.unpair))
        }
    }
}

/** QR first; typing the code is the fallback. */
@Composable
fun RouterPairingPanel(
    ipInput: String,
    onIpInputChange: (String) -> Unit,
    showIpInput: Boolean,
    onToggleShowIpInput: () -> Unit,
    suggestedRouterIp: String,
    onAutoDetect: () -> Unit,
    codeInput: String,
    onCodeInputChange: (String) -> Unit,
    showCodeInput: Boolean,
    onToggleShowCodeInput: () -> Unit,
    onRequestScanQr: () -> Unit,
    onRequestPairRouter: () -> Unit
) {
    var manual by rememberSaveable { mutableStateOf(false) }
    KitsuneCard(
        title = stringResource(R.string.pairing),
        subtitle = stringResource(R.string.router_optional),
        icon = Icons.Outlined.Wifi,
        info = stringResource(R.string.pairing_info)
    ) {
        Text(stringResource(R.string.router_scan_step), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onRequestScanQr, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.scan_qr))
        }
        // A scanned code opens the form so the last step is in sight.
        if (!manual && codeInput.isBlank()) {
            TextButton(onClick = { manual = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.router_manual))
            }
        } else {
            OutlinedTextField(
                value = ipInput,
                onValueChange = onIpInputChange,
                label = { Text(stringResource(R.string.router_ip)) },
                visualTransformation = if (showIpInput) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = onToggleShowIpInput) {
                        Icon(
                            imageVector = if (showIpInput) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(if (showIpInput) R.string.hide_ip else R.string.show_ip)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
            )
            TextButton(onClick = onAutoDetect, enabled = suggestedRouterIp.isNotBlank()) {
                Text(stringResource(R.string.auto_detect))
            }
            OutlinedTextField(
                value = codeInput,
                onValueChange = onCodeInputChange,
                label = { Text(stringResource(R.string.qr_or_pair_code)) },
                visualTransformation = if (showCodeInput) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = onToggleShowCodeInput) {
                        Icon(
                            imageVector = if (showCodeInput) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(if (showCodeInput) R.string.hide_pair_code else R.string.show_pair_code)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = onRequestPairRouter,
                enabled = codeInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.pair))
            }
        }
    }
}

@Composable
fun RouterNetworkSignaturePanel(
    hideIp: Boolean,
    bssid: String,
    band: String,
    channel: String,
    width: String,
    widthIsInferred: Boolean
) {
    KitsuneCard(
        title = stringResource(R.string.wifi_data),
        subtitle = stringResource(R.string.network_signature_info),
        collapsible = true,
        spacing = 8.dp
    ) {
        Text(
            stringResource(R.string.bssid_value, if (hideIp) stringResource(R.string.hidden) else bssid.ifBlank { "-" }),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(stringResource(R.string.band_value, band.ifBlank { "-" }), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.channel_value, channel.ifBlank { "-" }), style = MaterialTheme.typography.bodySmall)
        Text(
            stringResource(R.string.width_value, width.ifBlank { "-" }) +
                if (widthIsInferred) " (${stringResource(R.string.inferred)})" else "",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun RouterChannelAnalysisPanel(onRequestChannelScan: () -> Unit) {
    KitsuneCard(
        title = stringResource(R.string.channel_analysis),
        info = stringResource(R.string.channel_analysis_info)
    ) {
        Button(onClick = onRequestChannelScan, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Wifi, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.analyze_channels))
        }
    }
}
