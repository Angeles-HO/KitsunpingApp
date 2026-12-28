package app.kitsunping.feature.speedtest

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.Icons
import androidx.compose.material3.TextButton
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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

    KitsuneScreen(contentPadding) {
        KitsuneCard(
            title = if (state.phase == SpeedTestPhase.IDLE) stringResource(R.string.ready_to_measure) else state.statusMessage,
            subtitle = stringResource(R.string.speed_test_config_value, state.parallelStreams, state.testDurationSec),
            icon = Icons.Outlined.Speed,
            info = stringResource(R.string.speed_test_info)
        ) {
            if (state.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(text = phaseLabel(state.phase), style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    onRequestRunSpeedTest(SpeedTestRunConfig(selectedParallelStreams, selectedDurationSec))
                },
                enabled = !state.isRunning,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
            ) {
                Text(
                    stringResource(if (state.isRunning) R.string.measuring else R.string.run_speed_test),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
            TextButton(
                onClick = { showConfigDialog = true },
                enabled = !state.isRunning,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.speed_options))
            }
        }

        KitsuneCard(
            title = stringResource(R.string.results),
            info = stringResource(R.string.results_info) + "\n\n" + stringResource(R.string.speed_test_reference)
        ) {
            MetricsStrip(
                pingMs = state.pingMs,
                jitterMs = state.jitterMs,
                downloadMbps = state.downloadMbps,
                uploadMbps = state.uploadMbps
            )
            state.errorMessage?.takeIf { it.isNotBlank() }?.let { KitsuneNotice(it, CardTone.Warning) }
        }

        val pending = stringResource(R.string.pending)
        val noData = stringResource(R.string.no_data)
        KitsuneCard(
            title = stringResource(R.string.server_details),
            subtitle = state.serverLabel.ifBlank { pending },
            collapsible = true,
            spacing = 8.dp
        ) {
            KitsuneValueRow("ID", state.serverId.ifBlank { pending })
            KitsuneValueRow("Host", state.serverHost.ifBlank { pending })
            KitsuneValueRow(stringResource(R.string.server_country), state.serverCountry.ifBlank { noData })
            KitsuneValueRow(stringResource(R.string.sim_country), state.countryHint.ifBlank { noData })
            KitsuneValueRow(stringResource(R.string.carrier), state.operatorHint.ifBlank { noData })
            KitsuneValueRow(stringResource(R.string.network), if (state.networkTypeLabel.isBlank()) noData else displayModuleValue(state.networkTypeLabel))
            KitsuneValueRow(stringResource(R.string.source), selectionSourceLabel(state.selectionSource))
            KitsuneValueRow(
                stringResource(R.string.last_run),
                state.lastUpdatedAtMs?.let { formatEpoch(it / 1000, noData) } ?: noData
            )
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

    KitsuneDialog(
        title = stringResource(R.string.configure_speed_test),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.start),
        onConfirm = { onConfirm(parallelStreams, durationSec) }
    ) {
        Text(stringResource(R.string.parallel_streams))
        KitsuneChoice(
            options = listOf(1, 2, 3, 4, 5, 6),
            selected = parallelStreams,
            label = { it.toString() },
            onSelected = { parallelStreams = it }
        )
        Text(stringResource(R.string.final_test_duration))
        KitsuneChoice(
            options = listOf(5, 10, 15, 20),
            selected = durationSec,
            label = { "${it}s" },
            onSelected = { durationSec = it },
            perRow = 4
        )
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
    KitsuneCard(modifier = modifier, tone = CardTone.Subtle, spacing = 4.dp) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        supporting?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall)
        }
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