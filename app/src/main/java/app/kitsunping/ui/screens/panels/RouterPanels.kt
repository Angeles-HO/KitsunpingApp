package app.kitsunping.ui.screens.panels

import android.R as AndroidR
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.kitsunping.R
import app.kitsunping.ui.components.CardHeaderWithInfo
import app.kitsunping.ui.screens.displayModuleValue

@Composable
fun RouterStatusPanel(
    paired: Boolean,
    hideIp: Boolean,
    routerIp: String,
    routerId: String,
    hasToken: Boolean,
    policyEventName: String,
    onToggleHideIp: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CardHeaderWithInfo(
                title = stringResource(R.string.router_status),
                infoText = stringResource(R.string.router_status_info)
            )
            Text(text = stringResource(if (paired) R.string.paired else R.string.unpaired), style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ip_value, if (hideIp) stringResource(R.string.hidden) else routerIp.ifBlank { "-" }),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onToggleHideIp) {
                    Icon(
                        imageVector = if (hideIp) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = stringResource(if (hideIp) R.string.show_sensitive_data else R.string.hide_sensitive_data)
                    )
                }
            }
            Text(
                text = stringResource(R.string.router_id, if (hideIp) stringResource(R.string.hidden) else routerId.ifBlank { "-" }),
                style = MaterialTheme.typography.bodySmall
            )
            Text(text = stringResource(R.string.token_status, if (hasToken) "OK" else stringResource(R.string.no)), style = MaterialTheme.typography.bodySmall)
            Text(text = stringResource(R.string.daemon_event, displayModuleValue(policyEventName)), style = MaterialTheme.typography.bodySmall)
        }
    }
}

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
    onRequestUnpairRouter: () -> Unit,
    onRequestPairRouter: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardHeaderWithInfo(
                title = stringResource(R.string.pairing),
                infoText = stringResource(R.string.pairing_info)
            )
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(onClick = onAutoDetect, enabled = suggestedRouterIp.isNotBlank()) {
                    Text(stringResource(R.string.auto_detect))
                }
            }
            OutlinedTextField(
                value = codeInput,
                onValueChange = onCodeInputChange,
                label = { Text(stringResource(R.string.qr_or_pair_code)) },
                visualTransformation = if (showCodeInput) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleShowCodeInput) {
                            Icon(
                                imageVector = if (showCodeInput) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(if (showCodeInput) R.string.hide_pair_code else R.string.show_pair_code)
                            )
                        }
                        IconButton(onClick = onRequestScanQr) {
                            Icon(
                                painter = painterResource(id = AndroidR.drawable.ic_menu_camera),
                                contentDescription = stringResource(R.string.scan_qr)
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRequestUnpairRouter,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.unpair))
                }
                Button(onClick = onRequestPairRouter, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.pair))
                }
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
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CardHeaderWithInfo(
                title = stringResource(R.string.network_signature),
                infoText = stringResource(R.string.network_signature_info)
            )
            Text(
                stringResource(R.string.bssid_value, if (hideIp) stringResource(R.string.hidden) else bssid.ifBlank { "-" }),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(stringResource(R.string.band_value, band.ifBlank { "-" }), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.channel_value, channel.ifBlank { "-" }), style = MaterialTheme.typography.bodySmall)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.width_value, width.ifBlank { "-" }), style = MaterialTheme.typography.bodySmall)
                if (widthIsInferred) {
                    Icon(
                        painter = painterResource(id = AndroidR.drawable.ic_menu_view),
                        contentDescription = stringResource(R.string.inferred_width),
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(stringResource(R.string.inferred), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun RouterChannelAnalysisPanel(
    paired: Boolean,
    onRequestChannelScan: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CardHeaderWithInfo(
                title = stringResource(R.string.channel_analysis),
                infoText = stringResource(R.string.channel_analysis_info)
            )
            Button(
                onClick = onRequestChannelScan,
                modifier = Modifier.fillMaxWidth(),
                enabled = paired
            ) {
                Icon(Icons.Outlined.Wifi, contentDescription = null)
                Text("  " + stringResource(R.string.analyze_channels))
            }
            if (!paired) {
                Text(
                    stringResource(R.string.pair_to_analyze_channels),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
