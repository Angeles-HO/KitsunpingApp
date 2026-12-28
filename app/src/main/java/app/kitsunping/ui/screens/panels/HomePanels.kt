package app.kitsunping.ui.screens.panels

import app.kitsunping.ui.components.KitsuneChoice
import app.kitsunping.ui.components.KitsuneNotice
import app.kitsunping.ui.components.KitsuneActionRow
import app.kitsunping.ui.components.KitsuneSwitchRow
import app.kitsunping.ui.components.KitsuneValueRow
import app.kitsunping.ui.components.KitsuneDialog
import app.kitsunping.ui.components.KitsuneScreen
import app.kitsunping.ui.components.CardTone
import app.kitsunping.ui.components.KitsuneCard
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kitsunping.ConflictStatus
import app.kitsunping.R
import app.kitsunping.ui.animation.AppMotion
import app.kitsunping.ui.screens.displayModuleValue

@Composable
fun HomeDaemonStatusPanel(
    highlightPulse: Boolean,
    reducedMotionEnabled: Boolean,
    lowNetworkSimulationEnabled: Boolean,
    lowNetDivisor: Int,
    daemonStateLabel: String,
    daemonPid: String,
    policyEventName: String,
    daemonUpdated: String,
    calibrateState: String,
    daemonCheckedAt: String,
    onRequestStart: () -> Unit,
    onRequestRestart: () -> Unit
) {
    KitsuneCard(
        title = stringResource(R.string.daemon_status),
        info = stringResource(R.string.daemon_status_info),
        highlight = highlightPulse,
        spacing = 8.dp
    ) {
        AnimatedVisibility(
            visible = lowNetworkSimulationEnabled,
            enter = expandVertically(AppMotion.visibilityExpandSpec(reducedMotionEnabled)) +
                fadeIn(AppMotion.visibilityFadeInSpec(reducedMotionEnabled)),
            exit = shrinkVertically(AppMotion.visibilityShrinkSpec(reducedMotionEnabled)) +
                fadeOut(AppMotion.visibilityFadeOutSpec(reducedMotionEnabled))
        ) {
            KitsuneNotice(stringResource(R.string.low_net_active, lowNetDivisor), CardTone.Warning)
        }
        Text(text = displayModuleValue(daemonStateLabel), style = MaterialTheme.typography.titleSmall)
        if (daemonPid.isNotBlank()) {
            Text(text = "PID: $daemonPid", style = MaterialTheme.typography.bodySmall)
        }
        Text(text = stringResource(R.string.last_event_value, displayModuleValue(policyEventName)), style = MaterialTheme.typography.bodySmall)
        Text(text = stringResource(R.string.last_update_value, daemonUpdated), style = MaterialTheme.typography.bodySmall)
        Text(text = stringResource(R.string.calibration_status_value, displayModuleValue(calibrateState)), style = MaterialTheme.typography.bodySmall)
        Text(text = stringResource(R.string.process_verification_value, daemonCheckedAt), style = MaterialTheme.typography.bodySmall)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRequestStart, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.start)) }
            OutlinedButton(onClick = onRequestRestart, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.restart)) }
        }
    }
}

@Composable
fun HomeQualityProfilePanel(
    transport: String,
    profileCurrent: String,
    profileTarget: String,
    gaugeContent: @Composable () -> Unit
) {
    KitsuneCard(
        title = stringResource(R.string.quality_connection),
        info = stringResource(R.string.quality_connection_info),
        spacing = 8.dp
    ) {
        gaugeContent()
        Text(stringResource(R.string.transport_value, displayModuleValue(transport)), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.applied_profile_value, displayModuleValue(profileCurrent)), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.next_profile_value, displayModuleValue(profileTarget)), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun HomeConflictPanel(conflictStatus: ConflictStatus) {
    val highestConflictRisk = conflictStatus.highestRisk.lowercase()
    val conflictRiskColor = riskColor(highestConflictRisk)
    val conflictRiskLabel = riskLabel(highestConflictRisk)

    KitsuneCard(
        title = stringResource(R.string.module_conflicts),
        info = stringResource(R.string.module_conflicts_info),
        tone = CardTone.Subtle,
        spacing = 8.dp
    ) {
            Text(
                text = stringResource(R.string.highest_risk_value, conflictRiskLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = conflictRiskColor
            )
            Text(
                text = stringResource(R.string.conflict_summary, conflictStatus.modulesScanned, conflictStatus.highModules, conflictStatus.mediumModules, conflictStatus.lowModules),
                style = MaterialTheme.typography.bodySmall
            )

            if (conflictStatus.topModules.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_module_conflicts),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                conflictStatus.topModules.forEach { hit ->
                    val moduleRiskLabel = riskLabel(hit.risk.ifBlank { "low" })
                    Text(
                        text = stringResource(R.string.module_risk_value, hit.module, moduleRiskLabel, hit.highHits, hit.mediumHits),
                        style = MaterialTheme.typography.bodySmall,
                        color = riskColor(hit.risk)
                    )
                }
            }
    }
}

@Composable
fun HomeActiveTransportPanel(transport: String) {
    KitsuneCard(
        title = stringResource(R.string.active_transport),
        info = stringResource(R.string.active_transport_info)
    ) {
        Text(text = displayModuleValue(transport.ifBlank { "none" }), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun HomeQuickActionsPanel(onRequestProfile: (String) -> Unit) {
    KitsuneCard(
        title = stringResource(R.string.advanced_tests),
        info = stringResource(R.string.benchmark_info)
    ) {
        KitsuneChoice(
            options = listOf("benchmark_gaming", "benchmark_speed"),
            selected = "",
            label = { if (it == "benchmark_gaming") "Bench Ping" else "Bench Speed" },
            onSelected = onRequestProfile,
            perRow = 2
        )
    }
}

@Composable
private fun riskLabel(risk: String): String = stringResource(
    when (risk.lowercase()) {
        "high" -> R.string.risk_high
        "medium" -> R.string.risk_medium
        "low" -> R.string.risk_low
        else -> R.string.risk_none
    }
)

@Composable
private fun riskColor(risk: String): Color {
    return when (risk.lowercase()) {
        "high" -> MaterialTheme.colorScheme.error
        "medium" -> MaterialTheme.colorScheme.tertiary
        "low" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}
