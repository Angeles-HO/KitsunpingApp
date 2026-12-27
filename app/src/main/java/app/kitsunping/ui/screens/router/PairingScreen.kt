package app.kitsunping.ui.screens.router

import android.R as AndroidR
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kitsunping.R
import app.kitsunping.ui.components.CardHeaderWithInfo
import app.kitsunping.ui.screens.displayModuleValue

@Composable
fun PairingScreen(
    contentPadding: PaddingValues,
    paired: Boolean,
    policyEventName: String,
    suggestedRouterIp: String,
    routerIp: String,
    routerId: String,
    hasToken: Boolean,
    scannedPairPayload: String,
    hideIp: Boolean,
    onToggleHideIp: () -> Unit,
    onRequestPairRouter: (String, String) -> Unit,
    onRequestUnpairRouter: () -> Unit,
    onRequestScanQr: () -> Unit
) {
    var ipInput by rememberSaveable { mutableStateOf("") }
    var codeInput by rememberSaveable(scannedPairPayload) { mutableStateOf(scannedPairPayload) }
    var showIpInput by rememberSaveable { mutableStateOf(false) }
    var showCodeInput by rememberSaveable { mutableStateOf(false) }
    val daemonPairConfirmed = policyEventName == "ROUTER_PAIRED"
    val pulse = rememberInfiniteTransition(label = "pairPulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pairScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CardHeaderWithInfo(
                    title = stringResource(R.string.current_status),
                    infoText = stringResource(R.string.pairing_status_info)
                )
                if (daemonPairConfirmed && paired) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = stringResource(R.string.pairing_confirmed),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(64.dp)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                            }
                            .align(Alignment.CenterHorizontally)
                    )
                    Text(
                        text = stringResource(R.string.pairing_confirmed_daemon),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(text = stringResource(if (paired) R.string.paired else R.string.unpaired), style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.saved_ip, if (hideIp) stringResource(R.string.hidden) else routerIp.ifBlank { "-" }),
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

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CardHeaderWithInfo(
                    title = stringResource(R.string.pairing),
                    infoText = stringResource(R.string.pairing_info)
                )
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it },
                    label = { Text(stringResource(R.string.router_ip)) },
                    visualTransformation = if (showIpInput) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showIpInput = !showIpInput }) {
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
                    Button(
                        onClick = {
                            if (suggestedRouterIp.isNotBlank()) {
                                ipInput = suggestedRouterIp
                                showIpInput = false
                            }
                        }
                    ) {
                        Text(stringResource(R.string.auto_detect))
                    }
                }
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    label = { Text(stringResource(R.string.qr_or_pair_code)) },
                    visualTransformation = if (showCodeInput) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showCodeInput = !showCodeInput }) {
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
                    Button(onClick = { onRequestPairRouter(ipInput.ifBlank { routerIp }, codeInput) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Settings, contentDescription = null)
                        Text(" " + stringResource(R.string.pair))
                    }
                }
            }
        }
    }
}
