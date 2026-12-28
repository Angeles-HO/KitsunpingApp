package app.kitsunping.ui.screens

import app.kitsunping.ui.components.KitsuneScreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.kitsunping.ui.screens.panels.SettingsDeveloperPanel
import app.kitsunping.ui.screens.panels.SettingsModulePanel
import app.kitsunping.ui.screens.panels.SettingsThemePanel
import app.kitsunping.ui.theme.AppThemeMode
import app.kitsunping.update.AppUpdateSettingsCard

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    currentThemeMode: AppThemeMode,
    reducedMotionEnabled: Boolean,
    developerMode: Boolean,
    foregroundCpusetExperimentalEnabled: Boolean,
    lowNetworkSimulationEnabled: Boolean,
    onnxEnabled: Boolean,
    onnxLearningEnabled: Boolean,
    onnxUseDefaultModel: Boolean,
    ipv6CalibrationEnabled: Boolean,
    granularLatencyEnabled: Boolean,
    lowNetworkTestOffset: Int,
    bootCustomProfile: String,
    routerFiles: List<String>,
    onRequestThemeMode: (AppThemeMode) -> Unit,
    onRequestReducedMotion: (Boolean) -> Unit,
    onRequestDeveloperMode: (Boolean) -> Unit,
    onRequestForegroundCpusetExperimental: (Boolean) -> Unit,
    onRequestLowNetworkSimulation: (Boolean) -> Unit,
    onRequestOnnxEnabled: (Boolean) -> Unit,
    onRequestOnnxLearningEnabled: (Boolean) -> Unit,
    onRequestOnnxUseDefaultModel: (Boolean) -> Unit,
    onRequestIpv6Calibration: (Boolean) -> Unit,
    onRequestGranularLatency: (Boolean) -> Unit,
    onRequestLowNetworkTestOffset: (Int) -> Unit,
    onRequestBootCustomProfile: (String) -> Unit,
    onRequestOpenAppSettings: () -> Unit,
    onRequestCheckDaemonPid: () -> Unit,
    onRequestRefreshRouterFiles: () -> Unit,
    onRequestReadFile: (String, String) -> Unit,
    onRequestViewRouterLast: () -> Unit,
    onRequestOpenRouterLast: () -> Unit,
    onRequestRunCommand: (String, String) -> Unit,
    onRequestModuleIntegrityCheck: () -> Unit
) {
    KitsuneScreen(contentPadding) {
        SettingsThemePanel(
            currentThemeMode = currentThemeMode,
            reducedMotionEnabled = reducedMotionEnabled,
            onRequestThemeMode = onRequestThemeMode,
            onRequestReducedMotion = onRequestReducedMotion
        )

        SettingsModulePanel(
            bootCustomProfile = bootCustomProfile,
            onRequestBootCustomProfile = onRequestBootCustomProfile,
            onRequestOpenAppSettings = onRequestOpenAppSettings
        )

        AppUpdateSettingsCard()

        SettingsDeveloperPanel(
            developerMode = developerMode,
            onnxEnabled = onnxEnabled,
            onRequestOnnxEnabled = onRequestOnnxEnabled,
            foregroundCpusetExperimentalEnabled = foregroundCpusetExperimentalEnabled,
            lowNetworkSimulationEnabled = lowNetworkSimulationEnabled,
            onnxLearningEnabled = onnxLearningEnabled,
            onnxUseDefaultModel = onnxUseDefaultModel,
            lowNetworkTestOffset = lowNetworkTestOffset,
            routerFiles = routerFiles,
            onRequestDeveloperMode = onRequestDeveloperMode,
            onRequestForegroundCpusetExperimental = onRequestForegroundCpusetExperimental,
            onRequestLowNetworkSimulation = onRequestLowNetworkSimulation,
            onRequestOnnxLearningEnabled = onRequestOnnxLearningEnabled,
            onRequestOnnxUseDefaultModel = onRequestOnnxUseDefaultModel,
            onRequestLowNetworkTestOffset = onRequestLowNetworkTestOffset,
            onRequestCheckDaemonPid = onRequestCheckDaemonPid,
            onRequestRefreshRouterFiles = onRequestRefreshRouterFiles,
            onRequestReadFile = onRequestReadFile,
            onRequestViewRouterLast = onRequestViewRouterLast,
            onRequestOpenRouterLast = onRequestOpenRouterLast,
            onRequestRunCommand = onRequestRunCommand,
            onRequestModuleIntegrityCheck = onRequestModuleIntegrityCheck
        )
    }
}
