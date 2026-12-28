package app.kitsunping.ui.screens.panels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kitsunping.R
import app.kitsunping.ui.animation.AppMotion

/** The one thing to read first: how the connection is, in words. */
@Composable
fun HomeStatusHero(
    stopped: Boolean,
    score: Int?,
    transport: String,
    latency: String?,
    onRequestStart: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val title = when {
        stopped -> R.string.hero_stopped
        score == null -> R.string.hero_loading
        score > 75 -> R.string.hero_good
        score >= 40 -> R.string.hero_ok
        else -> R.string.hero_bad
    }
    val container by animateColorAsState(
        targetValue = when {
            stopped || (score != null && score < 40) -> colors.errorContainer
            else -> colors.primaryContainer
        },
        animationSpec = tween(400),
        label = "heroColor"
    )
    val content = if (container == colors.errorContainer) colors.onErrorContainer else colors.onPrimaryContainer
    val icon = when {
        stopped -> Icons.Outlined.PowerSettingsNew
        transport == "wifi" -> Icons.Outlined.Wifi
        else -> Icons.Outlined.SignalCellularAlt
    }
    val network = when (transport) {
        "wifi" -> stringResource(R.string.hero_wifi)
        "mobile" -> stringResource(R.string.hero_mobile)
        else -> ""
    }
    val ping = latency?.let { stringResource(R.string.hero_ping, it) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content)
    ) {
        val subtitle = if (stopped) {
            stringResource(R.string.hero_stopped_hint)
        } else {
            listOfNotNull(network.ifBlank { null }, ping).joinToString(" · ")
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (stopped) {
                Button(onClick = onRequestStart, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.start))
                }
            }
        }
    }
}

private data class Mode(val id: String, val icon: ImageVector, val title: Int, val description: Int)

private val modes = listOf(
    Mode("auto", Icons.Outlined.AutoAwesome, R.string.mode_auto, R.string.mode_auto_desc),
    Mode("stable", Icons.Outlined.Shield, R.string.mode_stable, R.string.mode_stable_desc),
    Mode("speed", Icons.Outlined.RocketLaunch, R.string.mode_speed, R.string.mode_speed_desc),
    Mode("gaming", Icons.Outlined.SportsEsports, R.string.mode_gaming, R.string.mode_gaming_desc)
)

/** One tap changes the mode. Tiles in a row share their height, so long text never gets cut. */
@Composable
fun HomeModeSelector(
    currentProfile: String,
    manual: Boolean,
    reducedMotionEnabled: Boolean,
    onSelect: (String) -> Unit
) {
    // Shown at once on tap; the module's answer replaces it when it arrives.
    var pending by remember { mutableStateOf<String?>(null) }
    val applied = if (manual) currentProfile else "auto"
    LaunchedEffect(applied) { pending = null }
    val selected = pending ?: applied
    val running = modes.firstOrNull { it.id == currentProfile }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.mode_title), style = MaterialTheme.typography.titleMedium)
        modes.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { mode ->
                    val description = if (mode.id == "auto" && selected == "auto" && running != null) {
                        stringResource(R.string.mode_now, stringResource(running.title))
                    } else {
                        stringResource(mode.description)
                    }
                    ModeTile(
                        mode = mode,
                        description = description,
                        isSelected = mode.id == selected,
                        duration = if (reducedMotionEnabled) 0 else 220,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            pending = mode.id
                            onSelect(mode.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeTile(
    mode: Mode,
    description: String,
    isSelected: Boolean,
    duration: Int,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (isSelected) colors.primary else colors.surfaceVariant, tween(duration), label = "tile"
    )
    val content by animateColorAsState(
        if (isSelected) colors.onPrimary else colors.onSurfaceVariant, tween(duration), label = "tileText"
    )
    Card(
        onClick = onClick,
        modifier = modifier.semantics { selected = isSelected },
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        border = if (isSelected) null else BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(mode.icon, contentDescription = null, modifier = Modifier.size(28.dp))
            Text(stringResource(mode.title), style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun HomeShortcuts(onSpeedTest: () -> Unit, onMeasureDns: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ShortcutButton(Icons.Outlined.Speed, R.string.shortcut_speed, onSpeedTest, Modifier.weight(1f).fillMaxHeight())
            ShortcutButton(Icons.Outlined.Dns, R.string.calibrate_now, onMeasureDns, Modifier.weight(1f).fillMaxHeight())
        }
        Text(
            stringResource(R.string.measure_dns_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShortcutButton(icon: ImageVector, label: Int, onClick: () -> Unit, modifier: Modifier) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}

/** Everything a curious or technical user wants, out of the way of everyone else. */
@Composable
fun HomeDetailsSection(reducedMotionEnabled: Boolean, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Icon(
                if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null
            )
            Text(stringResource(if (expanded) R.string.details_hide else R.string.details_show))
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(AppMotion.visibilityExpandSpec(reducedMotionEnabled)) +
                fadeIn(AppMotion.visibilityFadeInSpec(reducedMotionEnabled)),
            exit = shrinkVertically(AppMotion.visibilityShrinkSpec(reducedMotionEnabled)) +
                fadeOut(AppMotion.visibilityFadeOutSpec(reducedMotionEnabled))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
        }
    }
}
