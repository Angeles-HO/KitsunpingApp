package app.kitsunping.ui.screens.panels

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
import app.kitsunping.ui.components.CardHeaderWithInfo
import app.kitsunping.ui.components.HighlightCard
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
    HighlightCard(modifier = Modifier.fillMaxWidth(), highlight = highlightPulse) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = lowNetworkSimulationEnabled,
                enter = expandVertically(AppMotion.visibilityExpandSpec(reducedMotionEnabled)) +
                    fadeIn(AppMotion.visibilityFadeInSpec(reducedMotionEnabled)),
                exit = shrinkVertically(AppMotion.visibilityShrinkSpec(reducedMotionEnabled)) +
                    fadeOut(AppMotion.visibilityFadeOutSpec(reducedMotionEnabled))
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = stringResource(R.string.low_net_active, lowNetDivisor),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            CardHeaderWithInfo(
                title = stringResource(R.string.daemon_status),
                infoText = stringResource(R.string.daemon_status_info)
            )
            Text(text = displayModuleValue(daemonStateLabel), style = MaterialTheme.typography.bodyMedium)
            if (daemonPid.isNotBlank()) {
                Text(text = "PID: $daemonPid", style = MaterialTheme.typography.bodySmall)
            }
            Text(text = stringResource(R.string.last_event_value, displayModuleValue(policyEventName)), style = MaterialTheme.typography.bodySmall)
            Text(text = stringResource(R.string.last_update_value, daemonUpdated), style = MaterialTheme.typography.bodySmall)
            Text(text = stringResource(R.string.calibration_status_value, displayModuleValue(calibrateState)), style = MaterialTheme.typography.bodySmall)
            Text(text = stringResource(R.string.process_verification_value, daemonCheckedAt), style = MaterialTheme.typography.bodySmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRequestStart, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.start)) }
                Button(onClick = onRequestRestart, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.restart)) }
            }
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
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CardHeaderWithInfo(
                title = stringResource(R.string.quality_connection),
                infoText = stringResource(R.string.quality_connection_info)
            )
            gaugeContent()
            Text(stringResource(R.string.transport_value, displayModuleValue(transport)), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.applied_profile_value, displayModuleValue(profileCurrent)), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.next_profile_value, displayModuleValue(profileTarget)), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun HomeConflictPanel(conflictStatus: ConflictStatus) {
    val highestConflictRisk = conflictStatus.highestRisk.lowercase()
    val conflictRiskColor = riskColor(highestConflictRisk)
    val conflictRiskLabel = riskLabel(highestConflictRisk)

    Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, conflictRiskColor.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CardHeaderWithInfo(
                title = stringResource(R.string.module_conflicts),
                infoText = stringResource(R.string.module_conflicts_info)
            )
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
}

@Composable
fun HomeActiveTransportPanel(transport: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CardHeaderWithInfo(
                title = stringResource(R.string.active_transport),
                infoText = stringResource(R.string.active_transport_info)
            )
            Text(text = displayModuleValue(transport.ifBlank { "none" }), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun HomeQuickActionsPanel(
    onRequestCalibrate: () -> Unit,
    onRequestProfile: (String) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CardHeaderWithInfo(
                title = stringResource(R.string.quick_actions),
                infoText = stringResource(R.string.quick_actions_info)
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.maintenance), style = MaterialTheme.typography.labelMedium)
                    Button(onClick = onRequestCalibrate, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.calibrate_now))
                    }
                    Text(
                        text = stringResource(R.string.measure_dns_notice),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.profiles), style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onRequestProfile("stable") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.boot_stable))
                        }
                        OutlinedButton(
                            onClick = { onRequestProfile("speed") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.boot_speed))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onRequestProfile("gaming") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.boot_gaming))
                        }
                        OutlinedButton(
                            onClick = { onRequestProfile("benchmark_gaming") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(text = "Bench Ping")
                        }
                    }
                    OutlinedButton(
                        onClick = { onRequestProfile("benchmark_speed") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(text = "Bench Speed")
                    }
                }
            }
            Text(
                text = stringResource(R.string.benchmark_info),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
