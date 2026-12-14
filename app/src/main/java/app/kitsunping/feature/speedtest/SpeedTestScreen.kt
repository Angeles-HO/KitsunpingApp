package app.kitsunping.feature.speedtest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kitsunping.R
import app.kitsunping.ui.components.CardHeaderWithInfo
import app.kitsunping.ui.screens.displayModuleValue
import app.kitsunping.ui.utils.formatEpoch
import java.util.Locale

@Composable
fun SpeedTestScreen(
    contentPadding: PaddingValues,
    state: SpeedTestUiState,
    onRequestRunSpeedTest: (SpeedTestRunConfig) -> Unit
) {
    var showConfigDialog by rememberSaveable { mutableStateOf(false) }
    var selectedParallelStreams by rememberSaveable { mutableStateOf(state.parallelStreams.coerceIn(1, 6)) }
    var selectedDurationSec by rememberSaveable { mutableStateOf(state.testDurationSec.coerceIn(5, 20)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CardHeaderWithInfo(
                    title = stringResource(R.string.speed_test),
                    infoText = stringResource(R.string.speed_test_info)
                )
                Text(
                    text = if (state.phase == SpeedTestPhase.IDLE) stringResource(R.string.ready_to_measure) else state.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                if (state.isRunning) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator()
                            Text(text = phaseLabel(state.phase), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Button(
                    onClick = { showConfigDialog = true },
                    enabled = !state.isRunning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(if (state.isRunning) R.string.measuring else R.string.run_speed_test))
                }
                Text(
                    text = stringResource(R.string.speed_test_config_value, state.parallelStreams, state.testDurationSec),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CardHeaderWithInfo(
                    title = stringResource(R.string.server),
                    infoText = stringResource(R.string.server_info)
                )
                val pending = stringResource(R.string.pending)
                val noData = stringResource(R.string.no_data)
                MetricRow(label = stringResource(R.string.provider), value = state.serverLabel.ifBlank { pending })
                MetricRow(label = "ID", value = state.serverId.ifBlank { pending })
                MetricRow(label = "Host", value = state.serverHost.ifBlank { pending })
                MetricRow(label = stringResource(R.string.server_country), value = state.serverCountry.ifBlank { noData })
                MetricRow(label = stringResource(R.string.sim_country), value = state.countryHint.ifBlank { noData })
                MetricRow(label = stringResource(R.string.carrier), value = state.operatorHint.ifBlank { noData })
                MetricRow(label = stringResource(R.string.network), value = if (state.networkTypeLabel.isBlank()) noData else displayModuleValue(state.networkTypeLabel))
                MetricRow(label = stringResource(R.string.source), value = selectionSourceLabel(state.selectionSource))
                MetricRow(label = stringResource(R.string.parallel_streams), value = state.parallelStreams.toString())
                MetricRow(label = stringResource(R.string.duration), value = "${state.testDurationSec}s")
                MetricRow(
                    label = stringResource(R.string.last_run),
                    value = state.lastUpdatedAtMs?.let { formatEpoch(it / 1000, noData) } ?: noData
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CardHeaderWithInfo(
                    title = stringResource(R.string.results),
                    infoText = stringResource(R.string.results_info)
                )
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = stringResource(R.string.speed_test_reference),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                MetricsStrip(
                    pingMs = state.pingMs,
                    jitterMs = state.jitterMs,
                    downloadMbps = state.downloadMbps,
                    uploadMbps = state.uploadMbps
                )
                state.errorMessage?.takeIf { it.isNotBlank() }?.let { message ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }

    if (showConfigDialog) {
        SpeedTestConfigDialog(
            selectedParallelStreams = selectedParallelStreams,
            selectedDurationSec = selectedDurationSec,
            onDismiss = { showConfigDialog = false },
            onConfirm = { parallelStreams, durationSec ->
                selectedParallelStreams = parallelStreams
                selectedDurationSec = durationSec
                showConfigDialog = false
                onRequestRunSpeedTest(SpeedTestRunConfig(parallelStreams, durationSec))
            }
        )
    }
}

@Composable
private fun SpeedTestConfigDialog(
    selectedParallelStreams: Int,
    selectedDurationSec: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var parallelStreams by rememberSaveable { mutableStateOf(selectedParallelStreams) }
    var durationSec by rememberSaveable { mutableStateOf(selectedDurationSec) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = { onConfirm(parallelStreams, durationSec) }) {
                Text(stringResource(R.string.start))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
        title = { Text(stringResource(R.string.configure_speed_test)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.parallel_streams))
                    OptionRow(
                        options = listOf(1, 2, 3, 4, 5, 6),
                        selected = parallelStreams,
                        label = { it.toString() },
                        onSelected = { parallelStreams = it }
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.final_test_duration))
                    OptionRow(
                        options = listOf(5, 10, 15, 20),
                        selected = durationSec,
                        label = { "${it}s" },
                        onSelected = { durationSec = it }
                    )
                }
            }
        }
    )
}

@Composable
private fun <T> OptionRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(3).forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowOptions.forEach { option ->
                    val buttonModifier = Modifier.weight(1f)
                    if (option == selected) {
                        Button(onClick = { onSelected(option) }, modifier = buttonModifier) {
                            Text(label(option))
                        }
                    } else {
                        OutlinedButton(onClick = { onSelected(option) }, modifier = buttonModifier) {
                            Text(label(option))
                        }
                    }
                }
                repeat(3 - rowOptions.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MetricsStrip(
    pingMs: Double?,
    jitterMs: Double?,
    downloadMbps: Double?,
    uploadMbps: Double?
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                label = "Ping",
                value = pingMs?.let { formatMs(it) } ?: "-",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "Jitter",
                value = jitterMs?.let { formatMs(it) } ?: "-",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(label = stringResource(R.string.download), value = downloadMbps?.let { formatMbps(it) } ?: "-", modifier = Modifier.weight(1f))
            MetricCard(label = stringResource(R.string.upload), value = uploadMbps?.let { formatMbps(it) } ?: "-", modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, supporting: String? = null, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Box(modifier = Modifier.padding(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = label, style = MaterialTheme.typography.labelMedium)
                Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                supporting?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall)
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun phaseLabel(phase: SpeedTestPhase): String = stringResource(when (phase) {
    SpeedTestPhase.IDLE -> R.string.test_ready
    SpeedTestPhase.SELECTING_SERVER -> R.string.selecting_server
    SpeedTestPhase.MEASURING_LATENCY -> R.string.measuring_latency
    SpeedTestPhase.MEASURING_DOWNLOAD -> R.string.measuring_download
    SpeedTestPhase.MEASURING_UPLOAD -> R.string.measuring_upload
    SpeedTestPhase.COMPLETED -> R.string.test_completed
    SpeedTestPhase.FAILED -> R.string.test_failed
})

private fun formatMs(value: Double): String {
    return String.format(Locale.US, "%.0f ms", value)
}

private fun formatMbps(value: Double): String {
    return String.format(Locale.US, "%.2f Mbps", value)
}

@Composable
private fun selectionSourceLabel(source: String): String {
    return when (source.lowercase(Locale.US)) {
        "cache" -> stringResource(R.string.source_cache)
        "discovery" -> stringResource(R.string.source_discovery)
        "fallback_public" -> stringResource(R.string.source_public_fallback)
        else -> source.ifBlank { stringResource(R.string.no_data) }
    }
}