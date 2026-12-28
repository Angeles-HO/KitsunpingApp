package app.kitsunping.ui.screens.panels

import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.Icons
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.ConfigurationCompat
import androidx.core.os.LocaleListCompat
import app.kitsunping.R
import app.kitsunping.ui.screens.SelectBoxField
import app.kitsunping.ui.theme.AppThemeMode
import app.kitsunping.ui.utils.displayName

// ─────────────────────────────────────────────────────────────
// 1. Apariencia
// ─────────────────────────────────────────────────────────────

@Composable
fun SettingsThemePanel(
    currentThemeMode: AppThemeMode,
    reducedMotionEnabled: Boolean,
    onRequestThemeMode: (AppThemeMode) -> Unit,
    onRequestReducedMotion: (Boolean) -> Unit
) {
    var themePickerOpen by rememberSaveable { mutableStateOf(false) }
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language
    val darkThemes = listOf(
        AppThemeMode.KITSUNPING,
        AppThemeMode.DARK,
        AppThemeMode.AMOLED,
        AppThemeMode.TERMINAL,
        AppThemeMode.CRIMSON,
        AppThemeMode.SOLARIZED,
        AppThemeMode.MODERN,
        AppThemeMode.FOREST,
        AppThemeMode.OCEAN,
        AppThemeMode.SUNSET,
        AppThemeMode.MONOCHROME,
        AppThemeMode.DRACULA,
        AppThemeMode.NORD
    )
    val lightThemes = listOf(
        AppThemeMode.LIGHT,
        AppThemeMode.ARCTIC,
        AppThemeMode.ROSE,
        AppThemeMode.MODERN_INVERTED,
        AppThemeMode.PASTEL
    )
    val experimentalThemes = listOf(
        AppThemeMode.SYSTEM,
        AppThemeMode.MONO_BLUEPRINT
    )

    val themeName = @Composable { mode: AppThemeMode ->
        if (mode == AppThemeMode.SYSTEM) stringResource(R.string.system_theme) else mode.displayName()
    }
    KitsuneCard(
        title = stringResource(R.string.appearance),
        info = stringResource(R.string.appearance_description)
    ) {
        Text(stringResource(R.string.language), style = MaterialTheme.typography.bodyLarge)
        KitsuneChoice(
            options = listOf("en", "es-419"),
            selected = if (language == "es") "es-419" else "en",
            label = { stringResource(if (it == "en") R.string.language_english else R.string.language_spanish) },
            onSelected = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(it)) },
            perRow = 2
        )
        KitsuneActionRow(
            label = stringResource(R.string.theme),
            description = themeName(currentThemeMode),
            icon = Icons.Outlined.Palette,
            onClick = { themePickerOpen = true }
        )
        KitsuneSwitchRow(
            label = stringResource(R.string.reduced_motion),
            checked = reducedMotionEnabled,
            onCheckedChange = onRequestReducedMotion
        )
    }

    if (themePickerOpen) {
        KitsuneDialog(title = stringResource(R.string.theme), onDismiss = { themePickerOpen = false }) {
            listOf(
                stringResource(R.string.themes_dark) to darkThemes,
                stringResource(R.string.themes_light) to lightThemes,
                stringResource(R.string.themes_experimental) to experimentalThemes
            ).forEach { (group, themes) ->
                Text(group, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                KitsuneChoice(
                    options = themes,
                    selected = currentThemeMode,
                    label = { themeName(it) },
                    onSelected = {
                        onRequestThemeMode(it)
                        themePickerOpen = false
                    },
                    perRow = 2
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// 2. Módulo
// ─────────────────────────────────────────────────────────────

@Composable
fun SettingsModulePanel(
    bootCustomProfile: String,
    onRequestBootCustomProfile: (String) -> Unit,
    onRequestOpenAppSettings: () -> Unit
) {
    KitsuneCard(
        title = stringResource(R.string.module),
        info = stringResource(R.string.module_description)
    ) {
        SelectBoxField(
            label = stringResource(R.string.boot_profile),
            selectedValue = when (bootCustomProfile) {
                "benchmark" -> "benchmark_gaming"
                else -> bootCustomProfile
            },
            options = listOf("none", "stable", "speed", "gaming", "benchmark_gaming", "benchmark_speed"),
            optionDescriptions = mapOf(
                "none" to stringResource(R.string.boot_none),
                "stable" to stringResource(R.string.boot_stable),
                "speed" to stringResource(R.string.boot_speed),
                "gaming" to stringResource(R.string.boot_gaming),
                "benchmark_gaming" to stringResource(R.string.boot_benchmark_gaming),
                "benchmark_speed" to stringResource(R.string.boot_benchmark_speed)
            ),
            onSelect = onRequestBootCustomProfile
        )
        KitsuneActionRow(
            label = stringResource(R.string.open_app_settings),
            description = stringResource(R.string.permissions_description),
            icon = Icons.Outlined.Security,
            onClick = onRequestOpenAppSettings
        )
    }
}

// ─────────────────────────────────────────────────────────────
// 3. Desarrollador
// ─────────────────────────────────────────────────────────────

@Composable
fun SettingsDeveloperPanel(
    developerMode: Boolean,
    onnxEnabled: Boolean,
    onRequestOnnxEnabled: (Boolean) -> Unit,
    foregroundCpusetExperimentalEnabled: Boolean,
    lowNetworkSimulationEnabled: Boolean,
    onnxLearningEnabled: Boolean,
    onnxUseDefaultModel: Boolean,
    lowNetworkTestOffset: Int,
    routerFiles: List<String>,
    onRequestDeveloperMode: (Boolean) -> Unit,
    onRequestForegroundCpusetExperimental: (Boolean) -> Unit,
    onRequestLowNetworkSimulation: (Boolean) -> Unit,
    onRequestOnnxLearningEnabled: (Boolean) -> Unit,
    onRequestOnnxUseDefaultModel: (Boolean) -> Unit,
    onRequestLowNetworkTestOffset: (Int) -> Unit,
    onRequestCheckDaemonPid: () -> Unit,
    onRequestRefreshRouterFiles: () -> Unit,
    onRequestReadFile: (String, String) -> Unit,
    onRequestViewRouterLast: () -> Unit,
    onRequestOpenRouterLast: () -> Unit,
    onRequestRunCommand: (String, String) -> Unit,
    onRequestModuleIntegrityCheck: () -> Unit
) {
    var toolsExpanded by rememberSaveable { mutableStateOf(false) }
    var lowNetOffsetInput by rememberSaveable { mutableStateOf(lowNetworkTestOffset.toString()) }

    LaunchedEffect(lowNetworkTestOffset) {
        lowNetOffsetInput = lowNetworkTestOffset.toString()
    }

    KitsuneCard(
        title = stringResource(R.string.advanced),
        subtitle = stringResource(R.string.developer_description),
        collapsible = true
    ) {
            KitsuneSwitchRow(
                label = stringResource(R.string.adaptive_onnx),
                checked = onnxEnabled,
                onCheckedChange = onRequestOnnxEnabled
            )
            KitsuneSwitchRow(
                label = stringResource(R.string.developer_mode),
                checked = developerMode,
                onCheckedChange = onRequestDeveloperMode
            )

            if (developerMode) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                Text(
                    text = stringResource(R.string.experimental_foreground),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                KitsuneSwitchRow(
                    label = stringResource(R.string.experimental_cpuset),
                    checked = foregroundCpusetExperimentalEnabled,
                    onCheckedChange = onRequestForegroundCpusetExperimental
                )
                Text(
                    text = if (foregroundCpusetExperimentalEnabled) {
                        stringResource(R.string.cpuset_experimental_description)
                    } else {
                        stringResource(R.string.cpuset_default_description)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // ── Simulación de red ──
                Text(
                    text = stringResource(R.string.network_simulation),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                KitsuneSwitchRow(
                    label = stringResource(R.string.simulate_low_network),
                    checked = lowNetworkSimulationEnabled,
                    onCheckedChange = onRequestLowNetworkSimulation
                )

                KitsuneSwitchRow(
                    label = stringResource(R.string.onnx_learning),
                    checked = onnxLearningEnabled,
                    onCheckedChange = onRequestOnnxLearningEnabled
                )

                KitsuneSwitchRow(
                    label = stringResource(R.string.onnx_default_model),
                    checked = onnxUseDefaultModel,
                    onCheckedChange = onRequestOnnxUseDefaultModel
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = lowNetOffsetInput,
                        onValueChange = { raw ->
                            lowNetOffsetInput = raw.filter { it.isDigit() }
                        },
                        label = { Text(stringResource(R.string.low_net_offset)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val value = lowNetOffsetInput.toIntOrNull() ?: 0
                            onRequestLowNetworkTestOffset(value.coerceAtLeast(0))
                        }
                    ) {
                        Text(stringResource(R.string.apply))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // ── Diagnóstico ──
                Text(
                    text = stringResource(R.string.diagnostics),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Button(
                    onClick = onRequestModuleIntegrityCheck,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.check_module_integrity))
                }

                OutlinedButton(
                    onClick = { toolsExpanded = !toolsExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(if (toolsExpanded) R.string.hide_tools else R.string.more_tools))
                }

                if (toolsExpanded) {
                    val testWifiParsingTitle = stringResource(R.string.test_wifi_parsing)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRequestCheckDaemonPid, modifier = Modifier.weight(1f)) { Text("PID") }
                        Button(onClick = onRequestRefreshRouterFiles, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.refresh)) }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onRequestRunCommand(
                                    testWifiParsingTitle,
                                    "sh /data/adb/modules/Kitsunping/tools/test_wifi_parsing.sh"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.test_parsing)) }
                        Button(
                            onClick = { onRequestReadFile("daemon.state", "/data/adb/modules/Kitsunping/cache/daemon.state") },
                            modifier = Modifier.weight(1f)
                        ) { Text("daemon.state") }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRequestViewRouterLast, modifier = Modifier.weight(1f)) { Text("router.last") }
                        Button(onClick = onRequestOpenRouterLast, modifier = Modifier.weight(1f)) { Text("target") }
                    }

                    if (routerFiles.isEmpty()) {
                        Text(text = stringResource(R.string.no_router_files), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            routerFiles.forEach { path ->
                                val name = path.substringAfterLast('/')
                                OutlinedButton(
                                    onClick = {
                                        if (name == "router.last") onRequestOpenRouterLast() else onRequestReadFile(name, path)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(text = name)
                                }
                            }
                        }
                    }
                }
            }
    }
}
