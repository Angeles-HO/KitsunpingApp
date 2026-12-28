package app.kitsunping

import android.Manifest
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.core.app.NotificationManagerCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.kitsunping.data.files.ModuleFileGateway
import app.kitsunping.data.root.BooleanRootPropSpec
import app.kitsunping.data.root.RootCommandExecutor
import app.kitsunping.data.root.RootBooleanPropStore
import app.kitsunping.data.root.SuProcessLauncher
import app.kitsunping.data.settings.UiSettingsStore
import app.kitsunping.domain.events.PolicyEventDispatcher
import app.kitsunping.feature.speedtest.SpeedTestRunConfig
import app.kitsunping.feature.speedtest.SpeedTestRunner
import app.kitsunping.feature.speedtest.SpeedTestUiState
import app.kitsunping.ui.model.AdvancedDialog
import app.kitsunping.ui.screens.KitsunpingApp
import app.kitsunping.ui.theme.AppThemeMode
import app.kitsunping.ui.theme.KitsunpingTheme
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var eventStore: PolicyEventStore
    private lateinit var repository: ModuleRepository
    private lateinit var uiSettingsStore: UiSettingsStore
    private lateinit var rootCommandExecutor: RootCommandExecutor
    private lateinit var rootBooleanPropStore: RootBooleanPropStore
    private lateinit var moduleFileGateway: ModuleFileGateway
    private lateinit var targetPolicyModelStore: TargetPolicyModelStore
    private lateinit var policyRepository: PolicyRepository
    private lateinit var appScanner: AppScanner
    private lateinit var policyEventDispatcher: PolicyEventDispatcher
    private lateinit var speedTestRunner: SpeedTestRunner
    private var latestSnapshot by mutableStateOf(ModuleSnapshot.empty())
    private var routerFiles by mutableStateOf<List<String>>(emptyList())
    private var advancedDialog by mutableStateOf<AdvancedDialog?>(null)
    private var highlightPulse by mutableStateOf(false)
    private var appThemeMode by mutableStateOf(AppThemeMode.KITSUNPING)
    private var reducedMotionEnabled by mutableStateOf(false)
    private var developerMode by mutableStateOf(false)
    private var foregroundCpusetExperimentalEnabled by mutableStateOf(false)
    private var routerPairing by mutableStateOf(RouterPairingState())
    private var routerSignatureUi by mutableStateOf(RouterSignatureUi())
    private var installedApps by mutableStateOf<List<InstalledAppEntry>>(emptyList())
    private var defaultDns by mutableStateOf("")
    private var dnsRecommendation by mutableStateOf<DnsChoice.Recommendation?>(null)
    private var appPolicies by mutableStateOf<Map<String, TargetPolicyRule>>(emptyMap())
    private var runtimePolicies by mutableStateOf<Map<String, TargetPolicyRule>>(emptyMap())
    private var policySyncSummary by mutableStateOf<List<String>>(emptyList())
    private var policyApplyInProgress by mutableStateOf(false)
    private var policyApplyQueued = false
    private var pendingPolicySyncRunnable: Runnable? = null
    private var moduleIntegrityViewVisible by mutableStateOf(false)
    private var moduleIntegrityViewLoading by mutableStateOf(false)
    private var moduleIntegrityViewReport by mutableStateOf("Verifying integrity of module ...")
    private var scannedPairPayload by mutableStateOf("")
    private var lowNetworkSimulationEnabled by mutableStateOf(false)
    private var onnxEnabled by mutableStateOf(true)
    private var onnxLearningEnabled by mutableStateOf(true)
    private var onnxUseDefaultModel by mutableStateOf(true)
    private var ipv6CalibrationEnabled by mutableStateOf(false)
    private var granularLatencyEnabled by mutableStateOf(false)
    private var lowNetworkTestOffset by mutableStateOf(0)
    private var bootCustomProfile by mutableStateOf("none")
    private var speedTestState by mutableStateOf(SpeedTestUiState())
    private var notificationsDialogShown = false
    private var notificationPermissionRequested = false
    private var lastRouterSyncMs: Long = 0L
    private var lastRouterSyncPayloadHash: Int = 0
    private var routerStatusSeq: Long = 0L
    private var lastProcessedChannelApplyTs: Long = 0L

    private val clearPulse = Runnable { highlightPulse = false }
    private val refreshHandler = Handler(Looper.getMainLooper())
    private var lastBroadcastMs: Long = 0L

    private val refreshRunnable = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            val elapsed = now - lastBroadcastMs
            if (elapsed >= REFRESH_INTERVAL_MS) {
                refreshSnapshot()
                refreshHandler.postDelayed(this, REFRESH_INTERVAL_MS)
            } else {
                val delay = (REFRESH_INTERVAL_MS - elapsed).coerceAtLeast(500L)
                refreshHandler.postDelayed(this, delay)
            }
        }
    }

    private val qrScanLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val data = result.data
        val scanResult = data?.getStringExtra("SCAN_RESULT")
            ?: data?.dataString
            ?: ""
        if (scanResult.isNotBlank()) {
            handlePairPayload(scanResult)
        }
    }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                openQrScannerInternal()
            } else {
                Toast.makeText(this, R.string.camera_permission_required, Toast.LENGTH_LONG).show()
            }
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                notificationsDialogShown = false
            } else {
                promptEnableNotificationsIfNeeded(force = true)
            }
        }

    private val updateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != PolicyEventContract.ACTION_UPDATE) return
            lastBroadcastMs = System.currentTimeMillis()
            val payload = intent.getStringExtra(PolicyEventContract.EXTRA_PAYLOAD)
            if (!payload.isNullOrBlank()) {
                eventStore.saveJson(payload)
            } else {
                val event = intent.getStringExtra(PolicyEventContract.EXTRA_EVENT) ?: "unknown"
                val ts = intent.getStringExtra(PolicyEventContract.EXTRA_TS)?.toLongOrNull()
                    ?: (System.currentTimeMillis() / 1000)
                eventStore.saveJson(
                    PolicyEvent(
                        ts = ts,
                        target = "unknown",
                        appliedProfile = 0,
                        propsApplied = 0,
                        propsFailed = 0,
                        propsFailedList = emptyList(),
                        calibrateState = "unknown",
                        calibrateTs = 0,
                        event = event
                    ).toJsonString()
                )
            }
            refreshSnapshot()
        }
    }

    // M4: Receiver for channel availability notifications
    private val channelNotificationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != "com.kitsunping.ACTION_CHANNEL_AVAILABLE") return
            
            val recommendedChannel = intent.getStringExtra("recommended_channel") ?: return
            val currentChannel = intent.getStringExtra("current_channel") ?: return
            val scoreGap = intent.getIntExtra("score_gap", 0)
            val band = intent.getStringExtra("band") ?: "unknown"
            
            NotificationHelper.showChannelAvailableNotification(
                context,
                recommendedChannel,
                currentChannel,
                scoreGap,
                band
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        eventStore = PolicyEventStore(this)
        repository = ModuleRepository(this)
        uiSettingsStore = UiSettingsStore(this)
        rootCommandExecutor = RootCommandExecutor()
        requestRootAccessOnLaunch()
        rootBooleanPropStore = RootBooleanPropStore(rootCommandExecutor, MODULE_ROOT)
        moduleFileGateway = ModuleFileGateway(MODULE_ROOT)
        targetPolicyModelStore = TargetPolicyModelStore(this)
        policyRepository = PolicyRepository(targetPolicyModelStore, moduleFileGateway, rootCommandExecutor)
        appScanner = AppScanner(this)
        policyEventDispatcher = PolicyEventDispatcher(this)
        speedTestRunner = SpeedTestRunner(applicationContext) { state ->
            speedTestState = state
        }
        appThemeMode = uiSettingsStore.loadThemeMode()
        reducedMotionEnabled = uiSettingsStore.loadReducedMotionEnabled()
        developerMode = uiSettingsStore.loadDeveloperMode()
        foregroundCpusetExperimentalEnabled = loadForegroundCpusetExperimentalState()
        routerPairing = loadRouterPairingState()
        routerStatusSeq = loadRouterStatusSeq()
        handleIncomingPairIntent(intent)
        latestSnapshot = repository.loadSnapshot()
        lowNetworkSimulationEnabled = loadLowNetworkSimulationState()
        onnxEnabled = loadOnnxEnabledState()
        onnxLearningEnabled = loadOnnxLearningEnabledState()
        onnxUseDefaultModel = loadOnnxUseDefaultModelState()
        ipv6CalibrationEnabled = loadIpv6CalibrationState()
        granularLatencyEnabled = loadGranularLatencyState()
        lowNetworkTestOffset = loadLowNetworkTestOffset()
        bootCustomProfile = loadBootCustomProfileState()
        requestNotificationPermissionIfNeeded()
        // requestCameraPermissionIfNeeded() // TODO: disabled for now, QR camera flow not in active use.

        setContent {
            KitsunpingTheme(themeMode = appThemeMode) {
                KitsunpingApp(
                    snapshot = latestSnapshot,
                    highlightPulse = highlightPulse,
                    routerFiles = routerFiles,
                    advancedDialog = advancedDialog,
                    currentThemeMode = appThemeMode,
                    reducedMotionEnabled = reducedMotionEnabled,
                    developerMode = developerMode,
                    routerPaired = routerPairing.paired,
                    routerIp = routerPairing.routerIp,
                    routerId = routerPairing.routerId,
                    routerHasToken = routerPairing.token.isNotBlank(),
                    routerSignatureBssid = routerSignatureUi.bssid,
                    routerSignatureBand = routerSignatureUi.band,
                    routerSignatureChannel = routerSignatureUi.channel,
                    routerSignatureWidth = routerSignatureUi.width,
                    scannedPairPayload = scannedPairPayload,
                    installedApps = installedApps,
                    appPolicies = appPolicies,
                    runtimePolicies = runtimePolicies,
                    policySyncSummary = policySyncSummary,
                    policyApplyInProgress = policyApplyInProgress,
                    moduleIntegrityViewVisible = moduleIntegrityViewVisible,
                    moduleIntegrityViewLoading = moduleIntegrityViewLoading,
                    moduleIntegrityViewReport = moduleIntegrityViewReport,
                    speedTestState = speedTestState,
                    onDismissDialog = { advancedDialog = null },
                    onDismissModuleIntegrityView = { moduleIntegrityViewVisible = false },
                    onRequestCalibrate = {
                        sendPolicyEvent("user_requested_calibrate", null)
                        runRootCommands(
                            listOf(
                                "resetprop persist.kitsunping.user_event user_requested_calibrate || setprop persist.kitsunping.user_event user_requested_calibrate"
                            )
                        )
                        refreshDnsRecommendationLater()
                    },
                    onRequestStart = {
                        startDaemon()
                    },
                    onRequestRestart = {
                        sendPolicyEvent("user_requested_restart", null)
                        runRootCommands(
                            listOf(
                                "resetprop persist.kitsunping.user_event user_requested_restart || setprop persist.kitsunping.user_event user_requested_restart"
                            )
                        )
                        requestSnapshotBurst()
                    },
                    onRequestCheckDaemonPid = {
                        runRootCommandCapture(
                            "Check daemon PID",
                            """
                            PID_FILE=/data/adb/modules/Kitsunping/cache/daemon.pid
                            if [ ! -f "${'$'}PID_FILE" ]; then
                                echo "PID file does not exist: ${'$'}PID_FILE"
                                exit 1
                            fi
                            PID=${'$'}(cat "${'$'}PID_FILE" 2>/dev/null)
                            if ! echo "${'$'}PID" | grep -Eq '^[0-9]+${'$'}'; then
                                echo "Invalid PID: ${'$'}PID"
                                exit 1
                            fi
                            if [ ! -d "/proc/${'$'}PID" ]; then
                                echo "PID is not running: ${'$'}PID"
                                exit 1
                            fi
                            CMD=${'$'}(tr '\000' ' ' < "/proc/${'$'}PID/cmdline" 2>/dev/null)
                            [ -z "${'$'}CMD" ] && CMD=${'$'}(cat "/proc/${'$'}PID/comm" 2>/dev/null)
                            echo "pid=${'$'}PID"
                            echo "cmdline=${'$'}CMD"
                            if echo "${'$'}CMD" | grep -Eiq 'daemon|kitsunping'; then
                                echo "OK: daemon initialized with PID ${'$'}PID"
                                exit 0
                            fi
                            echo "WARN: PID active but name does not match daemon/kitsunping"
                            exit 2
                            """.trimIndent()
                        )
                    },
                    onRequestProfile = { profile ->
                        val payload = "{\"target\":\"$profile\",\"ts\":${System.currentTimeMillis() / 1000}}"
                        sendPolicyEvent("request_profile", payload)
                        runRootCommands(
                            listOf(
                                "resetprop persist.kitsunping.user_event_data $profile || setprop persist.kitsunping.user_event_data $profile",
                                "resetprop persist.kitsunping.user_event request_profile || setprop persist.kitsunping.user_event request_profile"
                            )
                        )
                    },
                    onRequestThemeMode = { updateThemeMode(it) },
                    onRequestReducedMotion = { updateReducedMotion(it) },
                    onRequestDeveloperMode = { updateDeveloperMode(it) },
                    foregroundCpusetExperimentalEnabled = foregroundCpusetExperimentalEnabled,
                    onRequestForegroundCpusetExperimental = { updateForegroundCpusetExperimental(it) },
                    lowNetworkSimulationEnabled = lowNetworkSimulationEnabled,
                    onRequestLowNetworkSimulation = { updateLowNetworkSimulation(it) },
                    onnxEnabled = onnxEnabled,
                    onRequestOnnxEnabled = { updateOnnxEnabled(it) },
                    onnxLearningEnabled = onnxLearningEnabled,
                    onRequestOnnxLearningEnabled = { updateOnnxLearningEnabled(it) },
                    onnxUseDefaultModel = onnxUseDefaultModel,
                    onRequestOnnxUseDefaultModel = { updateOnnxUseDefaultModel(it) },
                    ipv6CalibrationEnabled = ipv6CalibrationEnabled,
                    onRequestIpv6Calibration = { updateIpv6Calibration(it) },
                    granularLatencyEnabled = granularLatencyEnabled,
                    onRequestGranularLatency = { updateGranularLatency(it) },
                    lowNetworkTestOffset = lowNetworkTestOffset,
                    onRequestLowNetworkTestOffset = { updateLowNetworkTestOffset(it) },
                    bootCustomProfile = bootCustomProfile,
                    onRequestBootCustomProfile = { updateBootCustomProfile(it) },
                    onRequestPairRouter = { ip, code -> pairRouter(ip, code) },
                    onRequestUnpairRouter = { unpairRouter() },
                    onRequestScanQr = { launchQrScanner() },
                    onRequestChannelScan = {
                        sendPolicyEvent("request_channel_scan", null)
                        runRootCommands(
                            listOf(
                                "resetprop persist.kitsuneping.user_event_data 2.4GHz || setprop persist.kitsuneping.user_event_data 2.4GHz",
                                "resetprop persist.kitsuneping.user_event request_channel_scan || setprop persist.kitsuneping.user_event request_channel_scan",
                                "resetprop persist.kitsunping.user_event_data 2.4GHz || setprop persist.kitsunping.user_event_data 2.4GHz",
                                "resetprop persist.kitsunping.user_event request_channel_scan || setprop persist.kitsunping.user_event request_channel_scan"
                            )
                        )
                    },
                    onReadChannelCache = {
                        try {
                            // Read from /sdcard which is writable
                            val cachePath = "/sdcard/kitsunping_cache/router_channel_recommendation.json"
                            val result = SuProcessLauncher.start("cat $cachePath").inputStream.bufferedReader().use { it.readText() }
                            if (result.isNotBlank()) result else null
                        } catch (e: Exception) {
                            null
                        }
                    },
                    onApplyChannelChange = { channel, band ->
                        sendPolicyEvent("request_channel_change", "$channel:$band")
                        runRootCommands(
                            listOf(
                                "resetprop persist.kitsuneping.user_event_data $channel:$band || setprop persist.kitsuneping.user_event_data $channel:$band",
                                "resetprop persist.kitsuneping.user_event channel_change_request || setprop persist.kitsuneping.user_event channel_change_request"
                            )
                        )
                        schedulePostChannelChangeRefresh()
                    },
                    onReadChannelApplyStatus = {
                        readChannelApplyStatusRaw()
                    },
                    onRequestOpenAppSettings = { openAppSettings() },
                    onRequestRefreshRouterFiles = { refreshRouterFiles() },
                    onRequestReadFile = { title, path -> openRootFile(title, path) },
                    onRequestViewRouterLast = { showRouterLastView() },
                    onRequestOpenRouterLast = { openRouterLastTarget() },
                    onRequestRunCommand = { title, cmd -> runRootCommandCapture(title, cmd) },
                    onRequestModuleIntegrityCheck = { runModuleIntegrityCheck() },
                    onRequestRunSpeedTest = { config: SpeedTestRunConfig -> speedTestRunner.start(config) },
                    defaultDns = defaultDns,
                    dnsRecommendation = dnsRecommendation,
                    onRequestSaveDefaultDns = { choice ->
                        saveDefaultDns(choice)
                    },
                    onRequestSaveAppPolicy = { packageName, profile, priority, enabled, dns ->
                        saveAppPolicy(packageName, profile, priority, enabled, dns)
                    },
                    onRequestDeleteAppPolicy = { packageName ->
                        deleteAppPolicy(packageName)
                    },
                    onRequestApplyPolicies = {
                        applyPolicyModelToRuntime()
                    }
                )
            }
        }

        refreshSnapshot()
        refreshRouterFiles()
        Thread {
            refreshPolicyState()
            syncTargetPolicyModelToRuntime()
            refreshPolicyState()
        }.start()
    }

    override fun onStart() {
        super.onStart()
        if (!notificationPermissionRequested) {
            promptEnableNotificationsIfNeeded()
        }
        val filter = IntentFilter(PolicyEventContract.ACTION_UPDATE)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(updateReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(updateReceiver, filter)
        }
        
        // M4: Register channel availability receiver
        val channelFilter = IntentFilter("com.kitsunping.ACTION_CHANNEL_AVAILABLE")
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(channelNotificationReceiver, channelFilter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(channelNotificationReceiver, channelFilter)
        }
        
        refreshSnapshot()
        refreshRouterFiles()
        refreshHandler.postDelayed(refreshRunnable, REFRESH_INTERVAL_MS)
    }

    override fun onStop() {
        refreshHandler.removeCallbacks(clearPulse)
        refreshHandler.removeCallbacks(refreshRunnable)
        pendingPolicySyncRunnable?.let { refreshHandler.removeCallbacks(it) }
        pendingPolicySyncRunnable = null
        unregisterReceiver(updateReceiver)
        unregisterReceiver(channelNotificationReceiver)  // M4: Unregister channel receiver
        super.onStop()
    }

    override fun onDestroy() {
        speedTestRunner.shutdown()
        super.onDestroy()
    }

    private fun refreshSnapshot() {
        Thread {
            val snapshot = repository.loadSnapshot().copy(
                daemonRuntime = inspectDaemonRuntime()
            )
            NotificationHelper.handleSnapshot(this@MainActivity, snapshot)
            pushModuleStatusToRouter(snapshot)
            syncRouterPairingFromModule()
            runOnUiThread {
                val previousTs = latestSnapshot.policyEvent.ts
                latestSnapshot = snapshot
                if (snapshot.policyEvent.ts > 0 && snapshot.policyEvent.ts != previousTs) {
                    highlightPulse = true
                    refreshHandler.removeCallbacks(clearPulse)
                    refreshHandler.postDelayed(clearPulse, HIGHLIGHT_DURATION_MS)
                }
            }
        }.start()
    }

    private fun inspectDaemonRuntime(): DaemonRuntimeStatus {
        val output = rootCommandExecutor.runCapture(
            """
            MODDIR=/data/adb/modules/Kitsunping
            PID_FILE="${'$'}MODDIR/cache/daemon.pid"
            pid=""
            cmd=""
            detail="no_pid_file"
            state="STOPPED"
            if [ -f "${'$'}PID_FILE" ]; then
                pid=$(cat "${'$'}PID_FILE" 2>/dev/null | tr -d '\\r\\n')
                detail="pid_file_present"
            fi
            if echo "${'$'}pid" | grep -Eq '^[0-9]+${'$'}'; then
                if [ -d "/proc/${'$'}pid" ]; then
                    cmd=$(tr '\\000' ' ' < "/proc/${'$'}pid/cmdline" 2>/dev/null)
                    [ -z "${'$'}cmd" ] && cmd=$(cat "/proc/${'$'}pid/comm" 2>/dev/null)
                    if echo "${'$'}cmd" | grep -Eiq 'kitsunping|daemon'; then
                        state="RUNNING"
                        detail="process_alive"
                    else
                        state="STALE"
                        detail="pid_reused"
                    fi
                else
                    state="STOPPED"
                    detail="pid_not_running"
                fi
            fi
            echo "state=${'$'}state"
            echo "pid=${'$'}pid"
            echo "detail=${'$'}detail"
            echo "cmd=${'$'}cmd"
            echo "checked_at=$(date +%s 2>/dev/null || echo 0)"
            """.trimIndent()
        )

        val fields = parseKeyValueOutput(output)
        val state = fields["state"].orEmpty().ifBlank { "UNKNOWN" }.uppercase()
        val pid = fields["pid"].orEmpty()
        val command = fields["cmd"].orEmpty()
        val detail = fields["detail"].orEmpty().ifBlank { "no verification" }
        val checkedAt = fields["checked_at"]?.toLongOrNull() ?: 0L

        return DaemonRuntimeStatus(
            state = state,
            isRunning = state == "RUNNING",
            pid = pid,
            command = command,
            detail = detail,
            checkedAt = checkedAt
        )
    }

    private fun parseKeyValueOutput(output: String): Map<String, String> {
        return output
            .lineSequence()
            .map { line -> if (line.startsWith("out:")) line.removePrefix("out:") else line }
            .map { it.trim() }
            .filter { it.contains('=') }
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }
            .toMap(LinkedHashMap())
    }

    private fun startDaemon() {
        sendPolicyEvent("user_requested_start", null)
        Thread {
            val output = rootCommandExecutor.runCapture(
                """
                MODDIR=/data/adb/modules/Kitsunping
                PID_FILE="${'$'}MODDIR/cache/daemon.pid"
                start_script() {
                    script="${'$'}1"
                    [ -f "${'$'}script" ] || return 1
                    chmod 0755 "${'$'}script" 2>/dev/null || true
                    sh "${'$'}script" >/dev/null 2>&1 &
                    return 0
                }
                resetprop persist.kitsunping.user_event user_requested_start >/dev/null 2>&1 || setprop persist.kitsunping.user_event user_requested_start >/dev/null 2>&1 || true
                started_path=""
                for candidate in \
                    "${'$'}MODDIR/installer/service.sh" \
                    "${'$'}MODDIR/service.sh"
                do
                    if start_script "${'$'}candidate"; then
                        started_path="${'$'}candidate"
                        break
                    fi
                done
                sleep 2
                pid=""
                if [ -f "${'$'}PID_FILE" ]; then
                    pid=$(cat "${'$'}PID_FILE" 2>/dev/null | tr -d '\\r\\n')
                fi
                if ! echo "${'$'}pid" | grep -Eq '^[0-9]+${'$'}' || [ ! -d "/proc/${'$'}pid" ]; then
                    for candidate in \
                        "${'$'}MODDIR/addon/daemon/daemon.sh" \
                        "${'$'}MODDIR/addon/daemon.sh"
                    do
                        if start_script "${'$'}candidate"; then
                            started_path="${'$'}candidate"
                            break
                        fi
                    done
                fi
                sleep 2
                pid=""
                cmd=""
                if [ -f "${'$'}PID_FILE" ]; then
                    pid=$(cat "${'$'}PID_FILE" 2>/dev/null | tr -d '\\r\\n')
                fi
                if echo "${'$'}pid" | grep -Eq '^[0-9]+${'$'}' && [ -d "/proc/${'$'}pid" ]; then
                    cmd=$(tr '\\000' ' ' < "/proc/${'$'}pid/cmdline" 2>/dev/null)
                    [ -z "${'$'}cmd" ] && cmd=$(cat "/proc/${'$'}pid/comm" 2>/dev/null)
                    echo "status=RUNNING"
                    echo "pid=${'$'}pid"
                    echo "started_path=${'$'}started_path"
                    echo "cmd=${'$'}cmd"
                    exit 0
                fi
                echo "status=STOPPED"
                echo "pid=${'$'}pid"
                echo "started_path=${'$'}started_path"
                exit 1
                """.trimIndent()
            )

            requestSnapshotBurst()
            val parsed = parseKeyValueOutput(output)
            val status = parsed["status"].orEmpty().ifBlank { "UNKNOWN" }
            val pid = parsed["pid"].orEmpty().ifBlank { getString(R.string.no_data) }
            val startedPath = parsed["started_path"].orEmpty().ifBlank { getString(R.string.no_data) }

            runOnUiThread {
                Toast.makeText(
                    this,
                    getString(R.string.daemon_start_result, when (status.uppercase()) {
                        "RUNNING" -> getString(R.string.value_running)
                        "STOPPED" -> getString(R.string.value_stopped)
                        else -> getString(R.string.value_unknown)
                    }, pid, startedPath),
                    Toast.LENGTH_LONG
                ).show()
            }
        }.start()
    }

    private fun requestSnapshotBurst() {
        refreshSnapshot()
        refreshHandler.postDelayed({ refreshSnapshot() }, 1500L)
        refreshHandler.postDelayed({ refreshSnapshot() }, 4500L)
    }

    private fun schedulePostChannelChangeRefresh() {
        refreshSnapshot()
        refreshRouterFiles()
        refreshHandler.postDelayed({
            refreshSnapshot()
            refreshRouterFiles()
        }, 3000L)
        refreshHandler.postDelayed({
            refreshSnapshot()
            refreshRouterFiles()
        }, 9000L)
        refreshHandler.postDelayed({
            refreshSnapshot()
            refreshRouterFiles()
        }, 15000L)
    }

    private fun normalizeRouterBand(raw: String): String {
        return when (raw.trim().lowercase()) {
            "2.4g", "2.4ghz", "2g" -> "2g"
            "5ghz", "5g" -> "5g"
            else -> raw.trim()
        }
    }

    private fun readChannelApplyStatusRaw(): String? {
        return try {
            val statusPath = "/sdcard/kitsunping_cache/router_channel_apply_response.json"
            val result = SuProcessLauncher.start("cat $statusPath").inputStream.bufferedReader().use { it.readText() }
            if (result.isBlank()) {
                null
            } else {
                onChannelApplyStatusObserved(result)
                result
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun onChannelApplyStatusObserved(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        if (!json.optString("status", "").equals("ok", ignoreCase = true)) return

        val ts = json.optLong("ts", 0L)
        if (ts > 0 && ts <= lastProcessedChannelApplyTs) return
        if (ts > 0) {
            lastProcessedChannelApplyTs = ts
        }

        val appliedChannel = json.optInt("channel", -1).takeIf { it > 0 }
        val appliedBand = normalizeRouterBand(json.optString("band", ""))

        runOnUiThread {
            routerSignatureUi = routerSignatureUi.copy(
                band = if (appliedBand.isNotBlank()) appliedBand else routerSignatureUi.band,
                channel = appliedChannel?.toString() ?: routerSignatureUi.channel
            )
        }

        schedulePostChannelChangeRefresh()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionRequested = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                notificationsDialogShown = false
            }
        }
    }

    private fun promptEnableNotificationsIfNeeded(force: Boolean = false) {
        val enabled = NotificationManagerCompat.from(this).areNotificationsEnabled()
        if (enabled) {
            notificationsDialogShown = false
            return
        }
        if (!force && notificationsDialogShown) return
        notificationsDialogShown = true

        AlertDialog.Builder(this)
            .setTitle(R.string.notifications_disabled)
            .setMessage(R.string.enable_notifications_message)
            .setPositiveButton(R.string.open_settings) { _, _ ->
                runCatching {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    }
                    startActivity(intent)
                }
            }
            .setNegativeButton(R.string.not_now, null)
            .show()
    }

    private fun requestCameraPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) return
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingPairIntent(intent)
    }

    private fun loadLowNetworkSimulationState(): Boolean {
        return rootBooleanPropStore.read(PROP_LOW_NETWORK_SIMULATION)
    }

    private fun updateLowNetworkSimulation(enabled: Boolean) {
        lowNetworkSimulationEnabled = enabled
        val commands = rootBooleanPropStore.writeCommands(PROP_LOW_NETWORK_SIMULATION, enabled) + listOf(
            "resetprop persist.kitsunping.dev_score_divisor 2 || setprop persist.kitsunping.dev_score_divisor 2"
        )
        runRootCommands(commands)
    }

    private fun loadForegroundCpusetExperimentalState(): Boolean {
        val contents = moduleFileGateway.read("$MODULE_CACHE_DIR/kitsunpingd.env")
        return contents.lineSequence().any { it.trim() == "KITSUNPINGD_FOREGROUND_SOURCE=cpuset_experimental" }
    }

    private fun updateForegroundCpusetExperimental(enabled: Boolean) {
        foregroundCpusetExperimentalEnabled = enabled
        val command = if (enabled) {
            """
            cache_dir=$MODULE_CACHE_DIR
            env_file=${'$'}cache_dir/kitsunpingd.env
            tmp_file=${'$'}env_file.tmp.${'$'}${'$'}
            mkdir -p "${'$'}cache_dir" &&
            (umask 077; printf '%s\n' 'KITSUNPINGD_FOREGROUND_SOURCE=cpuset_experimental' 'KITSUNPINGD_FOREGROUND_DEBUG=1' > "${'$'}tmp_file") &&
            mv -f "${'$'}tmp_file" "${'$'}env_file" &&
            chmod 0600 "${'$'}env_file"
            """.trimIndent()
        } else {
            "rm -f $MODULE_CACHE_DIR/kitsunpingd.env $MODULE_CACHE_DIR/foreground.cpuset.metrics"
        }
        runRootCommands(listOf(command))
    }

    private fun loadOnnxEnabledState(): Boolean {
        return rootBooleanPropStore.read(PROP_ONNX_ENABLED)
    }

    private fun updateOnnxEnabled(enabled: Boolean) {
        onnxEnabled = enabled
        runRootCommands(rootBooleanPropStore.writeCommands(PROP_ONNX_ENABLED, enabled))
    }

    private fun loadOnnxLearningEnabledState(): Boolean {
        return rootBooleanPropStore.read(PROP_ONNX_LEARNING_ENABLED)
    }

    private fun updateOnnxLearningEnabled(enabled: Boolean) {
        onnxLearningEnabled = enabled
        runRootCommands(rootBooleanPropStore.writeCommands(PROP_ONNX_LEARNING_ENABLED, enabled))
    }

    private fun loadOnnxUseDefaultModelState(): Boolean {
        return rootBooleanPropStore.read(PROP_ONNX_USE_DEFAULT_MODEL)
    }

    private fun updateOnnxUseDefaultModel(enabled: Boolean) {
        onnxUseDefaultModel = enabled
        runRootCommands(rootBooleanPropStore.writeCommands(PROP_ONNX_USE_DEFAULT_MODEL, enabled))
    }

    private fun loadLowNetworkTestOffset(): Int {
        val raw = rootCommandExecutor.runCapture(
            "if [ -f /data/local/tmp/lownet.test ]; then cat /data/local/tmp/lownet.test; " +
                "elif [ -f /debug_ramdisk/.magisk/modules/Kitsunping/cache/lownet.test ]; then cat /debug_ramdisk/.magisk/modules/Kitsunping/cache/lownet.test; " +
                "elif [ -f /data/adb/modules/Kitsunping/cache/lownet.test ]; then cat /data/adb/modules/Kitsunping/cache/lownet.test; else echo 0; fi | tr -d '\\r\\n'"
        )
        val token = raw.lineSequence().lastOrNull()?.trim().orEmpty()
        return token.toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    private fun loadIpv6CalibrationState(): Boolean {
        return rootBooleanPropStore.read(PROP_IPV6_CALIBRATION)
    }

    private fun updateIpv6Calibration(enabled: Boolean) {
        ipv6CalibrationEnabled = enabled
        runRootCommands(rootBooleanPropStore.writeCommands(PROP_IPV6_CALIBRATION, enabled))
    }

    private fun loadGranularLatencyState(): Boolean {
        return rootBooleanPropStore.read(PROP_GRANULAR_LATENCY)
    }

    private fun updateGranularLatency(enabled: Boolean) {
        granularLatencyEnabled = enabled
        runRootCommands(rootBooleanPropStore.writeCommands(PROP_GRANULAR_LATENCY, enabled))
    }

    private fun updateLowNetworkTestOffset(value: Int) {
        val safeValue = value.coerceAtLeast(0)
        lowNetworkTestOffset = safeValue
        lowNetworkSimulationEnabled = false
        val commands = listOf(
            "mkdir -p /data/local/tmp",
            "echo $safeValue > /data/local/tmp/lownet.test",
            "mkdir -p /data/adb/modules/Kitsunping/cache",
            "mkdir -p /debug_ramdisk/.magisk/modules/Kitsunping/cache",
            "resetprop persist.kitsunping.dev_score_sim_enable 0 || setprop persist.kitsunping.dev_score_sim_enable 0",
            "echo $safeValue > /data/adb/modules/Kitsunping/cache/lownet.test || true",
            "echo $safeValue > /debug_ramdisk/.magisk/modules/Kitsunping/cache/lownet.test || true"
        )
        runRootCommands(commands)
    }

    private fun loadBootCustomProfileState(): String {
        val raw = rootCommandExecutor.runCapture("getprop persist.kitsunping.boot_profile 2>/dev/null | tr -d '\\r\\n'")
        return normalizeBootCustomProfile(raw.lineSequence().lastOrNull()?.trim().orEmpty())
    }

    private fun normalizeBootCustomProfile(value: String): String {
        return when (value.trim().lowercase()) {
            "stable", "speed", "gaming", "benchmark", "benchmark_gaming", "benchmark_speed", "benchmarks" -> value.trim().lowercase()
            else -> "none"
        }
    }

    private fun updateBootCustomProfile(value: String) {
        val normalized = normalizeBootCustomProfile(value)
        bootCustomProfile = normalized
        val propValue = when (normalized) {
            "benchmarks", "benchmark" -> "benchmark_gaming"
            else -> normalized
        }
        runRootCommands(
            listOf(
                "resetprop persist.kitsunping.boot_profile $propValue || setprop persist.kitsunping.boot_profile $propValue"
            )
        )
    }

    private fun sendPolicyEvent(event: String, payload: String?) {
        try {
            policyEventDispatcher.dispatch(event, payload)
            Toast.makeText(this, getString(R.string.event_sent, event), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.event_send_failed, e.message), Toast.LENGTH_LONG).show()
        }
    }

    private fun requestRootAccessOnLaunch() {
        Thread {
            rootCommandExecutor.runCapture("id >/dev/null 2>&1")
        }.start()
    }

    private fun runRootCommands(cmds: List<String>) {
        Thread {
            val message = rootCommandExecutor.runCommands(cmds)
            runOnUiThread {
                Toast.makeText(this, message.lines().take(6).joinToString("\n"), Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun openRootFile(title: String, path: String) {
        Thread {
            val content = moduleFileGateway.read(path)
            runOnUiThread { advancedDialog = AdvancedDialog(title, if (content.isBlank()) getString(R.string.no_data) else content) }
        }.start()
    }

    private fun runRootCommandCapture(title: String, cmd: String) {
        Thread {
            val output = rootCommandExecutor.runCapture(cmd)
            runOnUiThread { advancedDialog = AdvancedDialog(title, output.ifBlank { getString(R.string.no_output) }) }
        }.start()
    }

    private fun runModuleIntegrityCheck() {
        moduleIntegrityViewVisible = true
        moduleIntegrityViewLoading = true
        moduleIntegrityViewReport = "Verifying integrity of module ..."
        Thread {
            val output = rootCommandExecutor.runCapture(
                """
                MODDIR=/data/adb/modules/Kitsunping
                STATE_FILE="${'$'}MODDIR/cache/daemon.state"
                LINK_FILE="${'$'}MODDIR/cache/link_context.state"
                LOG_FILE="${'$'}MODDIR/logs/daemon.log"
                SAFE_FLAG="${'$'}MODDIR/cache/daemon.safe_mode"
                RESCUE_FLAG="${'$'}MODDIR/cache/daemon.rescue_requested"
                VALIDATION_FAIL_FILE="${'$'}MODDIR/cache/daemon.validation_fail_count"
                issues=0
                cause="desconocida"
                safe_active=0

                print_header() {
                    echo "========================================"
                    echo "Kitsunping - Verificacion de integridad"
                    echo "========================================"
                }

                check_presence() {
                    local label="${'$'}1" path="${'$'}2"
                    if [ -e "${'$'}path" ]; then
                        echo "[OK] ${'$'}label existe: ${'$'}path"
                    else
                        echo "[WARN] ${'$'}label no existe: ${'$'}path"
                        issues=$((issues + 1))
                    fi
                }

                check_format_daemon_state() {
                    if [ ! -f "${'$'}STATE_FILE" ]; then
                        echo "[WARN] daemon.state ausente (arranque limpio o fallo de escritura)"
                        issues=$((issues + 1))
                        return 0
                    fi
                    if grep -q '^[a-z_]*\.[a-z_]*=' "${'$'}STATE_FILE" 2>/dev/null; then
                        echo "[OK] daemon.state formato dotted key=value valido"
                    else
                        echo "[ERROR] daemon.state formato invalido (failsafe trigger)"
                        echo "       Muestra (primeras lineas):"
                        sed -n '1,8p' "${'$'}STATE_FILE" | sed 's/^/       /'
                        issues=$((issues + 1))
                    fi
                }

                check_format_link_context() {
                    if [ ! -f "${'$'}LINK_FILE" ]; then
                        echo "[WARN] link_context.state ausente"
                        issues=$((issues + 1))
                        return 0
                    fi
                    if grep -qE '^[a-z_]+=' "${'$'}LINK_FILE" 2>/dev/null; then
                        echo "[OK] link_context.state formato key=value valido"
                    else
                        echo "[ERROR] link_context.state formato invalido"
                        echo "       Muestra (primeras lineas):"
                        sed -n '1,8p' "${'$'}LINK_FILE" | sed 's/^/       /'
                        issues=$((issues + 1))
                    fi
                }

                check_writable() {
                    local path="${'$'}1" label="${'$'}2"
                    if [ -w "${'$'}path" ]; then
                        echo "[OK] escribible: ${'$'}label"
                    else
                        echo "[WARN] no escribible: ${'$'}label (${ '$'}path)"
                        issues=$((issues + 1))
                    fi
                }

                print_header
                echo ""
                if [ -f "${'$'}SAFE_FLAG" ]; then
                    echo "Estado: SAFE_MODE activo"
                    echo "Recomendacion: revisar detalle y ejecutar rescue si corresponde"
                    safe_active=1
                else
                    echo "Estado: modo normal"
                fi
                if [ -f "${'$'}RESCUE_FLAG" ]; then
                    echo "Nota: rescue pendiente detectado"
                fi
                if [ -f "${'$'}VALIDATION_FAIL_FILE" ]; then
                    echo "Contador de fallos de validacion: $(cat "${'$'}VALIDATION_FAIL_FILE" 2>/dev/null | tr -d '\r\n')"
                fi

                echo ""
                echo "[Archivos criticos]"
                check_presence "daemon.state" "${'$'}STATE_FILE"
                check_presence "link_context.state" "${'$'}LINK_FILE"
                check_presence "daemon.log" "${'$'}LOG_FILE"
                check_presence "module.prop" "${'$'}MODDIR/module.prop"

                echo ""
                echo "[Formato]"
                check_format_daemon_state
                check_format_link_context

                echo ""
                echo "[Permisos de escritura]"
                check_writable "${'$'}MODDIR/cache" "cache dir"
                check_writable "${'$'}STATE_FILE" "daemon.state"
                check_writable "${'$'}LINK_FILE" "link_context.state"
                check_writable "${'$'}MODDIR/module.prop" "module.prop"

                echo ""
                echo "[Ultimos eventos failsafe]"
                if [ -f "${'$'}LOG_FILE" ]; then
                    grep -Ei 'failsafe|safe_mode|rescue|format invalid|cannot write' "${'$'}LOG_FILE" | tail -n 20 || echo "(sin eventos failsafe recientes)"
                    if grep -Eiq 'STATE_FILE format invalid|daemon\.state format invalid' "${'$'}LOG_FILE"; then
                        cause="daemon.state corrupto o truncado"
                    elif grep -Eiq 'LINK_CONTEXT_FILE format invalid|link_context\.state format invalid' "${'$'}LOG_FILE"; then
                        cause="link_context.state corrupto o truncado"
                    elif grep -Eiq 'Cannot write to cache directory|cannot write' "${'$'}LOG_FILE"; then
                        cause="fallo de permisos/escritura en cache"
                    elif grep -Eiq 'RESCUE TRIGGERED|rescue_requested' "${'$'}LOG_FILE"; then
                        cause="rescue manual solicitado"
                    fi
                else
                    echo "(daemon.log no encontrado)"
                fi

                echo ""
                echo "[Diagnostico de causa]"
                echo "Causa probable de SAFE_MODE: ${'$'}cause"
                if [ "${'$'}safe_active" -eq 1 ] && [ "${'$'}issues" -eq 0 ]; then
                    echo "[POTENCIAL FALSO POSITIVO] safe_mode activo sin fallos actuales"
                    echo "Sugerencia: revisar si quedo flag stale y reiniciar daemon"
                fi

                echo ""
                echo "[Prevencion recomendada]"
                echo "- Mantener /cache con escritura valida y espacio libre"
                echo "- Evitar editar daemon.state/link_context.state manualmente"
                echo "- Si hubo corte abrupto, reiniciar daemon para permitir auto-heal"
                echo "- Si persiste SAFE_MODE, usar rescue controlado en lugar de reinstalar"

                echo ""
                if [ "${'$'}issues" -gt 0 ]; then
                    echo "Resultado: INTEGRIDAD CON ALERTAS (${ '$'}issues)"
                    exit 2
                fi
                echo "Resultado: INTEGRIDAD OK"
                exit 0
                """.trimIndent()
            )
            runOnUiThread {
                moduleIntegrityViewLoading = false
                moduleIntegrityViewReport = output.ifBlank { getString(R.string.no_output) }
            }
        }.start()
    }

    private fun showRouterLastView() {
        Thread {
            val content = moduleFileGateway.readRouterLastView()
            runOnUiThread { advancedDialog = AdvancedDialog("router.last", content.ifBlank { getString(R.string.no_data) }) }
        }.start()
    }

    private fun openRouterLastTarget() {
        Thread {
            val content = moduleFileGateway.readRouterLastTarget()
            runOnUiThread { advancedDialog = AdvancedDialog("router.last target", content.ifBlank { getString(R.string.no_data) }) }
        }.start()
    }

    private fun refreshRouterFiles() {
        Thread {
            val files = moduleFileGateway.listRouterFiles()
            val signature = moduleFileGateway.readRouterSignatureRaw()
            val signatureUi = parseRouterSignature(signature)
            runOnUiThread {
                routerFiles = files
                routerSignatureUi = signatureUi
            }
        }.start()
    }

    private fun parseRouterSignature(signature: String): RouterSignatureUi {
        if (signature.isBlank()) return RouterSignatureUi()
        val parts = signature.split('|')
        val bssid = parts.getOrNull(0).orEmpty().trim()
        val band = parts.getOrNull(1).orEmpty().trim()
        val channel = parts.getOrNull(2).orEmpty().trim()
        val width = parts.getOrNull(4).orEmpty().trim()
        return RouterSignatureUi(
            bssid = bssid,
            band = band,
            channel = channel,
            width = width
        )
    }

    private fun clearRouterCacheArtifacts() {
        val cmd = "rm -f $MODULE_CACHE_DIR/router.last $MODULE_CACHE_DIR/router.dni $MODULE_CACHE_DIR/router_*.info"
        rootCommandExecutor.runCapture(cmd)
    }

    private fun loadRouterPairingState(): RouterPairingState {
        val moduleRaw = moduleFileGateway.read(ROUTER_PAIRING_CACHE_PATH)
        if (moduleRaw.isNotBlank()) {
            val moduleState = parseRouterPairingStateFromJson(moduleRaw)
            if (moduleState != null) {
                saveRouterPairingState(moduleState, persistToModule = false)
                return moduleState
            }
        }

        val prefs = getSharedPreferences(PREFS_ROUTER, MODE_PRIVATE)
        val localState = RouterPairingState(
            routerIp = prefs.getString(KEY_ROUTER_IP, "").orEmpty(),
            token = prefs.getString(KEY_ROUTER_TOKEN, "").orEmpty(),
            routerId = prefs.getString(KEY_ROUTER_ID, "").orEmpty(),
            paired = prefs.getBoolean(KEY_ROUTER_PAIRED, false)
        )

        if (localState.paired || localState.routerIp.isNotBlank() || localState.token.isNotBlank()) {
            return localState
        }

        val moduleState = loadRouterPairingStateFromModule()
        if (moduleState.paired || moduleState.routerIp.isNotBlank() || moduleState.token.isNotBlank()) {
            saveRouterPairingState(moduleState, persistToModule = false)
            return moduleState
        }

        return localState
    }

    private fun saveRouterPairingState(state: RouterPairingState, persistToModule: Boolean = true) {
        getSharedPreferences(PREFS_ROUTER, MODE_PRIVATE)
            .edit()
            .putString(KEY_ROUTER_IP, state.routerIp)
            .putString(KEY_ROUTER_TOKEN, state.token)
            .putString(KEY_ROUTER_ID, state.routerId)
            .putBoolean(KEY_ROUTER_PAIRED, state.paired)
            .apply()
        routerPairing = state
        if (persistToModule) {
            Thread { saveRouterPairingStateToModule(state) }.start()
        }
    }

    private fun loadRouterPairingStateFromModule(): RouterPairingState {
        val raw = moduleFileGateway.read(ROUTER_PAIRING_CACHE_PATH)
        if (raw.isBlank()) return RouterPairingState()
        return parseRouterPairingStateFromJson(raw) ?: RouterPairingState()
    }

    private fun parseRouterPairingStateFromJson(raw: String): RouterPairingState? {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        return RouterPairingState(
            routerIp = json.optString("router_ip").orEmpty(),
            token = json.optString("token").orEmpty(),
            routerId = json.optString("router_id").orEmpty(),
            paired = json.optBoolean("paired", false)
        )
    }

    private fun syncRouterPairingFromModule() {
        val raw = moduleFileGateway.read(ROUTER_PAIRING_CACHE_PATH)
        if (raw.isBlank()) return
        val moduleState = parseRouterPairingStateFromJson(raw) ?: return
        if (moduleState == routerPairing) return
        runOnUiThread {
            saveRouterPairingState(moduleState, persistToModule = false)
        }
    }

    private fun saveRouterPairingStateToModule(state: RouterPairingState) {
        val payload = JSONObject()
            .put("router_ip", state.routerIp)
            .put("token", state.token)
            .put("router_id", state.routerId)
            .put("paired", state.paired)
            .put("updated_ts", System.currentTimeMillis() / 1000)
            .toString()

        val cmd = "mkdir -p ${shQuote(MODULE_CACHE_DIR)} && printf %s ${shQuote(payload)} > ${shQuote(ROUTER_PAIRING_CACHE_PATH)} && chmod 600 ${shQuote(ROUTER_PAIRING_CACHE_PATH)}"
        rootCommandExecutor.runCapture(cmd)
    }

    private fun shQuote(value: String): String {
        return "'" + value.replace("'", "'\"'\"'") + "'"
    }

    private fun loadRouterStatusSeq(): Long {
        val prefs = getSharedPreferences(PREFS_ROUTER, MODE_PRIVATE)
        return prefs.getLong(KEY_ROUTER_STATUS_SEQ, 0L).coerceAtLeast(0L)
    }

    @Synchronized
    private fun nextRouterStatusSeq(): Long {
        routerStatusSeq = (routerStatusSeq + 1L).coerceAtLeast(1L)
        getSharedPreferences(PREFS_ROUTER, MODE_PRIVATE)
            .edit()
            .putLong(KEY_ROUTER_STATUS_SEQ, routerStatusSeq)
            .apply()
        return routerStatusSeq
    }

    private fun readPolicyVersionFromModule(): Long {
        val raw = moduleFileGateway.read(MODULE_POLICY_VERSION_PATH)
        return raw.trim().toLongOrNull()?.coerceAtLeast(1L) ?: 1L
    }

    private fun syncTargetPolicyModelToRuntime() {
        val model = policyRepository.loadPolicies()
        if (model.isEmpty()) return
        policyRepository.syncToRuntime(model)
    }

    private fun refreshPolicyState() {
        val apps = appScanner.getLaunchableApps()
        val storedPolicies = policyRepository.loadPolicies()
        val runtimeTargetRaw = moduleFileGateway.read(MODULE_TARGET_PROP_PATH)
        val runtimeModel = targetPolicyModelStore.importFromTargetProp(runtimeTargetRaw)
        val dnsMode = rootCommandExecutor.runCapture("getprop persist.kitsunping.dns_mode").toString()
        val recommendation = readDnsRecommendation()
        runOnUiThread {
            dnsRecommendation = recommendation
            defaultDns = DnsChoice.normalize(dnsMode)
            installedApps = apps
            appPolicies = storedPolicies
            runtimePolicies = runtimeModel
        }
    }

    private fun readDnsRecommendation(): DnsChoice.Recommendation? =
        DnsChoice.parseRecommendation(moduleFileGateway.read(MODULE_DNS_RECOMMENDED_PATH))

    /** The module measures in the background after Calibrate; look again while it does. */
    private fun refreshDnsRecommendationLater() {
        Thread {
            repeat(8) {
                Thread.sleep(8_000)
                val recommendation = readDnsRecommendation()
                runOnUiThread { dnsRecommendation = recommendation }
            }
        }.start()
    }

    private fun saveDefaultDns(choice: String) {
        val value = DnsChoice.normalize(choice).ifBlank { "system" }
        defaultDns = value
        Thread {
            // Choosing here turns the feature back on if a manual change had disabled it.
            rootCommandExecutor.runCapture(
                "setprop persist.kitsunping.dns_mode ${shQuote(value)}; " +
                    "setprop persist.kitsunping.dns_apply ''; " +
                    "[ -f $MODULE_AUTO_DNS_PATH ] && sh $MODULE_AUTO_DNS_PATH select"
            )
            runOnUiThread { Toast.makeText(this, "Default DNS saved", Toast.LENGTH_SHORT).show() }
        }.start()
    }

    private fun saveAppPolicy(packageName: String, profile: String, priority: String, enabled: Boolean, dns: String) {
        val pkg = packageName.trim().lowercase()
        if (pkg.isBlank()) return
        val updated = appPolicies.toMutableMap().apply {
            this[pkg] = TargetPolicyRule(profile = profile, priority = priority, enabled = enabled, dns = dns)
        }
        appPolicies = updated
        Thread {
            policyRepository.savePolicies(updated)
            val reloaded = policyRepository.loadPolicies()
            runOnUiThread {
                appPolicies = reloaded
                schedulePolicyRuntimeSync()
            }
        }.start()
    }

    private fun deleteAppPolicy(packageName: String) {
        val pkg = packageName.trim().lowercase()
        if (pkg.isBlank()) return
        val updated = appPolicies.toMutableMap().apply { remove(pkg) }
        appPolicies = updated
        Thread {
            policyRepository.savePolicies(updated)
            val reloaded = policyRepository.loadPolicies()
            runOnUiThread {
                appPolicies = reloaded
                schedulePolicyRuntimeSync()
            }
        }.start()
    }

    private fun applyPolicyModelToRuntime() {
        pendingPolicySyncRunnable?.let { refreshHandler.removeCallbacks(it) }
        pendingPolicySyncRunnable = null
        if (policyApplyInProgress) {
            policyApplyQueued = true
            return
        }
        val model = appPolicies
        if (model.isEmpty() && !policyRepository.hasSavedPolicies()) return
        policyApplyInProgress = true
        Thread {
            val result = syncPoliciesToRuntime(model)
            runOnUiThread {
                policyApplyInProgress = false
                when (result) {
                    is SyncResult.Success -> {
                        runtimePolicies = result.runtimeModel
                        policySyncSummary = result.summary
                        Toast.makeText(this, R.string.runtime_synced, Toast.LENGTH_SHORT).show()
                    }

                    is SyncResult.RouterFailed -> {
                        runtimePolicies = result.runtimeModel
                        policySyncSummary = result.summary
                        Toast.makeText(this, R.string.runtime_synced_router_disconnected, Toast.LENGTH_SHORT).show()
                    }

                    is SyncResult.RuntimeFailed -> {
                        policySyncSummary = listOf(getString(R.string.sync_failed_reason, result.reason))
                        Toast.makeText(this, R.string.runtime_sync_failed, Toast.LENGTH_SHORT).show()
                    }
                }
                if (policyApplyQueued) {
                    policyApplyQueued = false
                    schedulePolicyRuntimeSync(delayMs = POLICY_SYNC_DEBOUNCE_MS)
                }
            }
        }.start()
    }

    private fun schedulePolicyRuntimeSync(delayMs: Long = POLICY_SYNC_DEBOUNCE_MS) {
        pendingPolicySyncRunnable?.let { refreshHandler.removeCallbacks(it) }
        val runnable = Runnable {
            pendingPolicySyncRunnable = null
            if (policyApplyInProgress) {
                policyApplyQueued = true
                return@Runnable
            }
            val model = appPolicies
            if (model.isEmpty() && !policyRepository.hasSavedPolicies()) return@Runnable
            policyApplyInProgress = true
            Thread {
                val result = syncPoliciesToRuntime(model)
                runOnUiThread {
                    when (result) {
                        is SyncResult.Success -> {
                            runtimePolicies = result.runtimeModel
                            policySyncSummary = result.summary
                        }

                        is SyncResult.RouterFailed -> {
                            runtimePolicies = result.runtimeModel
                            policySyncSummary = result.summary
                        }

                        is SyncResult.RuntimeFailed -> {
                            policySyncSummary = listOf(getString(R.string.sync_failed_reason, result.reason))
                        }
                    }
                    policyApplyInProgress = false
                    if (policyApplyQueued) {
                        policyApplyQueued = false
                        schedulePolicyRuntimeSync(delayMs = POLICY_SYNC_DEBOUNCE_MS)
                    }
                }
            }.start()
        }
        pendingPolicySyncRunnable = runnable
        refreshHandler.postDelayed(runnable, delayMs.coerceAtLeast(150L))
    }

    private fun syncPoliciesToRuntime(model: Map<String, TargetPolicyRule>): SyncResult {
        return runCatching {
            policyRepository.syncToRuntime(model)
            val runtimeTargetRaw = moduleFileGateway.read(MODULE_TARGET_PROP_PATH)
            val runtimeModel = targetPolicyModelStore.importFromTargetProp(runtimeTargetRaw)
            val runtimeMatches = model.all { (pkg, rule) ->
                val runtimeRule = runtimeModel[pkg]
                if (rule.enabled) {
                    runtimeRule != null &&
                        runtimeRule.profile == rule.profile &&
                        runtimeRule.priority == rule.priority
                } else {
                    runtimeRule == null
                }
            }
            if (!runtimeMatches) {
                return SyncResult.RuntimeFailed(getString(R.string.runtime_model_mismatch))
            }
            val summary = mutableListOf(
                getString(R.string.sync_target_reloaded),
                getString(R.string.sync_runtime_updated)
            )
            if (routerPairing.paired) {
                summary += getString(R.string.sync_router_qos_queued)
                SyncResult.Success(runtimeModel, summary)
            } else {
                summary += getString(R.string.router_not_connected)
                SyncResult.RouterFailed(runtimeModel, summary)
            }
        }.getOrElse {
            SyncResult.RuntimeFailed(it.message ?: getString(R.string.unexpected_error))
        }
    }

    private fun extractPairCode(rawInput: String): String {
        val raw = rawInput.trim()
        if (raw.isBlank()) return ""

        if (raw.startsWith("kitsunping://pair", ignoreCase = true)) {
            val uri = Uri.parse(raw)
            return uri.getQueryParameter("pc")
                ?: uri.getQueryParameter("pair_code")
                ?: uri.getQueryParameter("code")
                ?: ""
        }

        if (raw.startsWith("{")) {
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (json != null) {
                return json.optString("pc")
                    .ifBlank { json.optString("pair_code") }
                    .ifBlank { json.optString("code") }
                    .trim()
            }
        }

        if (raw.contains('=')) {
            val parsed = runCatching { Uri.parse("x://x?$raw") }.getOrNull()
            if (parsed != null) {
                return parsed.getQueryParameter("pc")
                    ?: parsed.getQueryParameter("pair_code")
                    ?: parsed.getQueryParameter("code")
                    ?: raw.substringAfter('=').trim()
            }
        }

        return raw
    }

    private fun extractRouterIdFromPairUri(rawInput: String): String {
        val raw = rawInput.trim()
        if (raw.isBlank() || !raw.startsWith("kitsunping://pair", ignoreCase = true)) return ""
        return Uri.parse(raw).getQueryParameter("rid").orEmpty()
    }

    private fun extractRouterIpFromPairUri(rawInput: String): String {
        val raw = rawInput.trim()
        if (raw.isBlank() || !raw.startsWith("kitsunping://pair", ignoreCase = true)) return ""
        val uri = Uri.parse(raw)
        return uri.getQueryParameter("ip")
            ?: uri.getQueryParameter("router_ip")
            ?: uri.getQueryParameter("host")
            ?: ""
    }

    private fun extractPairExpiryEpoch(rawInput: String): Long? {
        val raw = rawInput.trim()
        if (raw.isBlank()) return null

        if (raw.startsWith("kitsunping://pair", ignoreCase = true)) {
            return Uri.parse(raw).getQueryParameter("exp")?.toLongOrNull()
        }

        if (raw.startsWith("{")) {
            val json = runCatching { JSONObject(raw) }.getOrNull()
            return json?.optString("exp")?.toLongOrNull()
        }

        if (raw.contains('=')) {
            val parsed = runCatching { Uri.parse("x://x?$raw") }.getOrNull()
            return parsed?.getQueryParameter("exp")?.toLongOrNull()
        }

        return null
    }

    private fun handlePairPayload(rawInput: String) {
        val payload = rawInput.trim()
        if (payload.isBlank()) return
        scannedPairPayload = payload

        val routerIpFromQr = extractRouterIpFromPairUri(payload)
        if (routerIpFromQr.isNotBlank() && routerPairing.routerIp != routerIpFromQr) {
            saveRouterPairingState(routerPairing.copy(routerIp = routerIpFromQr), persistToModule = false)
        }

        // Auto-pair when QR provides both IP and pair code
        val pairCode = extractPairCode(payload)
        val effectiveIp = routerIpFromQr.ifBlank { routerPairing.routerIp }
        if (effectiveIp.isNotBlank() && pairCode.isNotBlank()) {
            pairRouter(effectiveIp, payload)
        }
    }

    private fun handleIncomingPairIntent(intent: Intent?) {
        val dataUri = intent?.data ?: return
        if (!dataUri.toString().startsWith("kitsunping://pair")) return
        handlePairPayload(dataUri.toString())
        Toast.makeText(this, R.string.pairing_qr_received, Toast.LENGTH_SHORT).show()
    }

    private fun isValidRouterToken(token: String): Boolean {
        if (token.length != 32) return false
        return token.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    private fun postPairValidate(endpoint: String, payload: JSONObject, authToken: String? = null): Pair<Int, String> {
        return runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 3000
                readTimeout = 3000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (!authToken.isNullOrBlank()) {
                    setRequestProperty("X-Auth-Token", authToken)
                }
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray()) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to body
        }.getOrElse {
            val kind = it::class.java.simpleName
            val msg = it.message.orEmpty().ifBlank { "network_error" }
            val cause = it.cause?.message.orEmpty()
            val detail = buildString {
                append(kind)
                append(": ")
                append(msg)
                if (cause.isNotBlank()) {
                    append(" | cause=")
                    append(cause)
                }
            }
            -1 to detail
        }
    }

    private fun buildRouterBases(routerInput: String): List<String> {
        val raw = routerInput.trim().removeSuffix("/")
        if (raw.isBlank()) return emptyList()

        val bases = linkedSetOf<String>()
        fun addBase(scheme: String, host: String, port: Int? = null) {
            if (host.isBlank()) return
            val normalizedScheme = scheme.lowercase()
            val normalizedHost = host.trim().trim('/').removePrefix("//")
            if (normalizedHost.isBlank()) return
            val base = if (port != null && port > 0) {
                "$normalizedScheme://$normalizedHost:$port"
            } else {
                "$normalizedScheme://$normalizedHost"
            }
            bases += base
        }

        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            val parsed = Uri.parse(raw)
            val scheme = parsed.scheme ?: "http"
            val host = parsed.host.orEmpty()
            val explicitPort = parsed.port.takeIf { it > 0 }
            addBase(scheme, host, explicitPort)
            if (explicitPort == null) {
                addBase("http", host)
                addBase("http", host, 8080)
                addBase("https", host)
                addBase("https", host, 8443)
            }
        } else {
            val hostPort = raw.removePrefix("//")
            val portText = hostPort.substringAfter(':', "")
            val hasSingleColon = hostPort.count { it == ':' } == 1
            val hasExplicitPort = hasSingleColon && portText.all { it.isDigit() }
            if (hasExplicitPort) {
                val host = hostPort.substringBefore(':')
                val port = portText.toIntOrNull()
                addBase("http", host, port)
                addBase("https", host, port)
            } else {
                addBase("http", hostPort)
                addBase("http", hostPort, 8080)
                addBase("https", hostPort)
                addBase("https", hostPort, 8443)
            }
        }

        return bases.toList()
    }

    private fun buildRouterEndpoints(routerIp: String, paths: List<String>): List<String> {
        val endpoints = mutableListOf<String>()
        for (base in buildRouterBases(routerIp)) {
            for (path in paths) {
                endpoints += "$base$path"
            }
        }
        return endpoints.distinct()
    }

    private fun pairValidateWithFallback(
        routerIp: String,
        payloads: List<JSONObject>,
        authToken: String?
    ): Triple<String, Int, String> {
        val endpoints = buildRouterEndpoints(
            routerIp,
            listOf("/cgi-bin/router-pair-validate", "/router_agent/pair_validate")
        )

        if (endpoints.isEmpty()) {
            return Triple("", -1, "router_ip_invalid")
        }

        var lastEndpoint = endpoints.first()
        var lastResponse: Pair<Int, String> = -1 to "network_error"
        var bestEndpoint = lastEndpoint
        var bestResponse: Pair<Int, String>? = null

        val validToken = authToken?.trim()?.lowercase()?.takeIf { isValidRouterToken(it) }
        val authVariants = if (validToken != null) listOf<String?>(null, validToken) else listOf<String?>(null)

        for (endpoint in endpoints) {
            payloads.forEachIndexed { _, payload ->
                for (token in authVariants) {
                    val response = postPairValidate(endpoint, payload, token)
                    lastEndpoint = endpoint
                    lastResponse = response
                    val code = response.first

                    // Prefer any concrete HTTP response over transport-level failures.
                    if (code != -1) {
                        bestEndpoint = endpoint
                        bestResponse = response
                    }

                    if (code in 200..299) {
                        return Triple(lastEndpoint, code, response.second)
                    }
                    // Stop only on strict malformed/unsupported request.
                    if (code in listOf(400, 415)) {
                        break
                    }

                    // If canonical endpoint already gave a deterministic pair/auth outcome,
                    // do not continue into HTTPS fallbacks that can end in SSL -1 noise.
                    if (
                        endpoint.contains("/cgi-bin/router-pair-validate") &&
                        code in listOf(401, 403, 409, 410)
                    ) {
                        return Triple(endpoint, code, response.second)
                    }
                }
            }
        }
        val finalEndpoint = bestResponse?.let { bestEndpoint } ?: lastEndpoint
        val finalResponse = bestResponse ?: lastResponse
        return Triple(finalEndpoint, finalResponse.first, finalResponse.second)
    }

    private fun buildPairErrorMessage(
        code: Int,
        endpointUsed: String,
        body: String,
        pairExpiryEpoch: Long? = null
    ): String {
        val detail = body.trim()
        if (code == -1 && detail.contains("trust anchor", ignoreCase = true)) {
            return getString(R.string.pair_untrusted_certificate)
        }
        if (code == -1 && detail.contains("cleartext", ignoreCase = true)) {
            return getString(R.string.pair_cleartext_blocked)
        }

        if (code == 410) {
            val normalized = detail.lowercase()
            val nowSec = System.currentTimeMillis() / 1000
            val qrHint = when {
                pairExpiryEpoch == null -> ""
                pairExpiryEpoch <= nowSec -> {
                    val delta = (nowSec - pairExpiryEpoch).coerceAtLeast(0)
                    " " + getString(R.string.pair_qr_expired_ago, delta)
                }
                else -> {
                    val delta = (pairExpiryEpoch - nowSec).coerceAtLeast(0)
                    " " + getString(R.string.pair_qr_time_remaining, delta)
                }
            }
            val hint = when {
                normalized.contains("pair_expired") -> getString(R.string.pair_code_expired, qrHint)
                normalized.contains("pair_not_requested") -> getString(R.string.pair_not_requested)
                else -> getString(R.string.pair_code_no_longer_valid, qrHint)
            }
            return getString(R.string.pair_failure_hint, 410, hint)
        }

        if (code == 403) {
            val normalized = detail.lowercase()
            val hint = when {
                normalized.contains("missing_token") || normalized.contains("forbidden") || normalized.contains("invalid_token_format") ->
                    getString(R.string.pair_endpoint_denied)
                normalized.contains("localhost_only") ->
                    getString(R.string.pair_endpoint_local_only)
                else ->
                    getString(R.string.pair_request_refused)
            }
            val extra = detail.take(80)
            return getString(R.string.pair_failure_endpoint, 403, hint, endpointUsed, extra)
        }

        return getString(R.string.pair_failure_detail, code, endpointUsed, detail.take(160))
    }

    private fun setPairedProperty(value: Boolean) {
        val propValue = if (value) "1" else "0"
        rootCommandExecutor.runCapture(
            "resetprop persist.kitsunrouter.paired $propValue || setprop persist.kitsunrouter.paired $propValue"
        )
    }

    private fun pushModuleStatusToRouter(snapshot: ModuleSnapshot) {
        val state = routerPairing
        if (!state.paired) return
        val routerIp = state.routerIp.trim()
        val token = state.token.trim().lowercase()
        if (routerIp.isBlank() || !isValidRouterToken(token)) return

        val daemon = snapshot.daemonState
        val policyVersion = readPolicyVersionFromModule()
        val priorityTarget = resolvePriorityTargetForSnapshot(snapshot)
        val profileCurrentForRouter = normalizeProfileForRouter(snapshot.policyCurrent)
        val profileTargetForRouter = normalizeProfileForRouter(snapshot.policyTarget)
        val profileRequestForRouter = normalizeProfileForRouter(snapshot.policyRequest)
        val payload = JSONObject()
            .put("event", "MODULE_STATUS")
            .put("router_id", state.routerId)
            .put("version", policyVersion)
            .put("paired", state.paired)
            .put("profile_current", profileCurrentForRouter)
            .put("profile_target", profileTargetForRouter)
            .put("profile_request", profileRequestForRouter)
            .put("priority_target", priorityTarget)
            .put("transport", daemon["transport"].orEmpty())
            .put("iface", daemon["iface"].orEmpty())
            .put("wifi_state", daemon["wifi.state"].orEmpty())
            .put("wifi_score", daemon["wifi.score"].orEmpty())
            .put("mobile_score", daemon["mobile.score"].orEmpty())
            .put("bssid", daemon["wifi.bssid"].orEmpty())
            .put("band", daemon["wifi.band"].orEmpty())
            .put("width", daemon["wifi.width"].orEmpty())
            .put("last_event", snapshot.lastEvent.event)
            .put("last_event_ts", snapshot.lastEvent.ts)
            .put("app_ts", System.currentTimeMillis() / 1000)

        val payloadText = payload.toString()
        val payloadHash = payloadText.hashCode()
        val now = System.currentTimeMillis()
        val isSamePayload = payloadHash == lastRouterSyncPayloadHash
        if (isSamePayload && now - lastRouterSyncMs < ROUTER_STATUS_PUSH_INTERVAL_MS) {
            return
        }

        val endpoints = buildRouterEndpoints(
            routerIp,
            listOf("/cgi-bin/router-event", "/router_agent/router-event")
        )
        if (endpoints.isEmpty()) return

        for (endpoint in endpoints) {
            val statusSeq = nextRouterStatusSeq()
            payload.put("seq", statusSeq)
            val payloadTextWithSeq = payload.toString()
            val response = runCatching {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2500
                    readTimeout = 2500
                    doOutput = true
                    setRequestProperty("X-Auth-Token", token)
                    setRequestProperty("Content-Type", "application/json")
                }
                conn.outputStream.use { it.write(payloadTextWithSeq.toByteArray()) }
                conn.responseCode
            }.getOrElse { -1 }

            if (response in 200..299) {
                lastRouterSyncMs = now
                lastRouterSyncPayloadHash = payloadHash
                return
            }

            if (response in listOf(400, 401, 403, 415)) {
                return
            }
        }
    }

    private fun resolvePriorityTargetForSnapshot(snapshot: ModuleSnapshot): String {
        val targetProfile = snapshot.policyTarget.ifBlank {
            snapshot.policyRequest.ifBlank { snapshot.policyCurrent }
        }.let { normalizeProfileForPolicyMatch(it) }
        if (targetProfile.isBlank()) return "medium"

        val candidates = buildList {
            runtimePolicies.values.forEach { rule ->
                if (
                    rule.enabled &&
                    normalizeProfileForPolicyMatch(rule.profile) == targetProfile
                ) {
                    add(rule.priority)
                }
            }
            appPolicies.values.forEach { rule ->
                if (
                    rule.enabled &&
                    normalizeProfileForPolicyMatch(rule.profile) == targetProfile
                ) {
                    add(rule.priority)
                }
            }
        }

        if (candidates.isEmpty()) return "medium"

        val normalized = candidates.mapNotNull { normalizePriorityValue(it) }
        if (normalized.isEmpty()) return "medium"

        return when {
            normalized.contains("high") -> "high"
            normalized.contains("medium") -> "medium"
            else -> "low"
        }
    }

    private fun normalizePriorityValue(value: String?): String? {
        return when (value.orEmpty().trim().lowercase()) {
            "low", "medium", "high" -> value.orEmpty().trim().lowercase()
            else -> null
        }
    }

    private fun normalizeProfileForPolicyMatch(value: String?): String {
        val normalized = value.orEmpty()
            .trim()
            .lowercase()
            .replace(' ', '_')
            .replace('-', '_')
        return when (normalized) {
            "benchmark", "benchmark_gaming", "bench_ping", "benchmarkping" -> "benchmark_gaming"
            "benchmark_speed", "bench_speed", "benchmarks", "benchmarkspeed" -> "benchmark_speed"
            "normal" -> "stable"
            "stable", "speed", "gaming" -> normalized
            else -> normalized
        }
    }

    private fun normalizeProfileForRouter(value: String?): String {
        return when (normalizeProfileForPolicyMatch(value)) {
            "benchmark_gaming", "benchmark_speed" -> "benchmark"
            else -> value.orEmpty().trim().lowercase().replace(' ', '_').replace('-', '_')
        }
    }

    private fun pairRouter(routerIp: String, qrOrCode: String) {
        val ip = routerIp.trim().ifBlank {
            extractRouterIpFromPairUri(qrOrCode).ifBlank { routerPairing.routerIp.trim() }
        }
        val pairCode = extractPairCode(qrOrCode)
        val routerIdFromQr = extractRouterIdFromPairUri(qrOrCode)
        val pairExpiryEpoch = extractPairExpiryEpoch(qrOrCode)
        if (ip.isBlank()) {
            runOnUiThread { Toast.makeText(this, R.string.router_ip_required, Toast.LENGTH_LONG).show() }
            return
        }
        if (pairCode.isBlank()) {
            runOnUiThread { Toast.makeText(this, R.string.invalid_pair_code, Toast.LENGTH_LONG).show() }
            return
        }

        Thread {
            val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
                ?: Build.MODEL ?: "android"
            val payload = JSONObject()
                .put("pair_code", pairCode)
                .put("code", pairCode)
                .put("device_id", deviceId)
            val payloadWithRouterId = JSONObject(payload.toString()).apply {
                if (routerIdFromQr.isNotBlank()) {
                    put("router_id", routerIdFromQr)
                    put("rid", routerIdFromQr)
                }
            }
            val legacyPayload = JSONObject()
                .put("code", pairCode)
                .put("device_id", deviceId)

            val response = pairValidateWithFallback(
                ip,
                listOf(payload, payloadWithRouterId, legacyPayload),
                routerPairing.token
            )

            runOnUiThread {
                val (endpointUsed, code, body) = response
                if (code !in 200..299) {
                    val errorMsg = buildPairErrorMessage(code, endpointUsed, body, pairExpiryEpoch)
                    Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }

                val json = runCatching { JSONObject(body) }.getOrNull()
                val status = json?.optString("status").orEmpty()
                if (status == "PAIR_OK") {
                    val token = json?.optString("token").orEmpty().trim().lowercase()
                    if (!isValidRouterToken(token)) {
                        Toast.makeText(this, R.string.pair_invalid_token, Toast.LENGTH_LONG).show()
                        return@runOnUiThread
                    }
                    val routerId = json?.optString("router_id").orEmpty().ifBlank { routerIdFromQr }
                    saveRouterPairingState(
                        RouterPairingState(
                            routerIp = ip,
                            token = token,
                            routerId = routerId,
                            paired = true
                        )
                    )
                    Thread {
                        clearRouterCacheArtifacts()
                        setPairedProperty(true)
                        refreshRouterFiles()
                    }.start()
                    Toast.makeText(this, R.string.pairing_confirmed, Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, getString(R.string.invalid_pair_response, status.ifBlank { body }), Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun unpairRouter() {
        saveRouterPairingState(
            RouterPairingState(
                routerIp = routerPairing.routerIp,
                token = "",
                routerId = "",
                paired = false
            )
        )
        Thread {
            clearRouterCacheArtifacts()
            setPairedProperty(false)
            refreshRouterFiles()
        }.start()
        Toast.makeText(this, R.string.router_unpaired, Toast.LENGTH_SHORT).show()
    }

    private fun openPairingDialog() {
        val ipInput = EditText(this).apply {
            hint = getString(R.string.router_ip_example)
            inputType = InputType.TYPE_CLASS_TEXT
            setText(routerPairing.routerIp)
        }
        val qrInput = EditText(this).apply {
            hint = getString(R.string.qr_or_pair_code)
            inputType = InputType.TYPE_CLASS_TEXT
            setText(scannedPairPayload)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 0)
            addView(ipInput)
            addView(qrInput)
        }

        val statusText = if (routerPairing.paired) {
            getString(R.string.current_state_paired, routerPairing.routerIp)
        } else {
            getString(R.string.current_state_unpaired)
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.kitsunrouter_pairing)
            .setMessage(statusText)
            .setView(container)
            .setPositiveButton(R.string.pair) { _, _ ->
                pairRouter(ipInput.text?.toString().orEmpty(), qrInput.text?.toString().orEmpty())
            }
            .setNeutralButton(R.string.unpair) { _, _ ->
                unpairRouter()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateThemeMode(mode: AppThemeMode) {
        appThemeMode = mode
        uiSettingsStore.saveThemeMode(mode)
    }

    private fun updateDeveloperMode(enabled: Boolean) {
        developerMode = enabled
        uiSettingsStore.saveDeveloperMode(enabled)
    }

    private fun updateReducedMotion(enabled: Boolean) {
        reducedMotionEnabled = enabled
        uiSettingsStore.saveReducedMotionEnabled(enabled)
    }

    private fun launchQrScanner() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
        ) {
            requestCameraPermissionIfNeeded()
            return
        }
        openQrScannerInternal()
    }

    private fun openQrScannerInternal() {
        val intent = Intent(this, QrScanActivity::class.java)
        runCatching {
            qrScanLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(this, R.string.qr_scanner_open_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun openAppSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
        }.onFailure {
            Toast.makeText(this, R.string.settings_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val REFRESH_INTERVAL_MS = 10000L
        private const val HIGHLIGHT_DURATION_MS = 700L
        private const val ROUTER_STATUS_PUSH_INTERVAL_MS = 15000L
        private const val POLICY_SYNC_DEBOUNCE_MS = 750L
        private const val MODULE_ROOT = "/data/adb/modules/Kitsunping"
        private const val MODULE_CACHE_DIR = "$MODULE_ROOT/cache"
        private const val MODULE_TARGET_PROP_PATH = "$MODULE_ROOT/target.prop"
        private const val MODULE_AUTO_DNS_PATH = "$MODULE_ROOT/network/dns/auto_dns.sh"
        private const val MODULE_DNS_RECOMMENDED_PATH = "$MODULE_ROOT/cache/dns.recommended"
        private const val MODULE_TARGET_MODEL_JSON_PATH = "$MODULE_CACHE_DIR/target.model.json"
        private const val MODULE_POLICY_VERSION_PATH = "$MODULE_CACHE_DIR/policy.version"
        private const val ROUTER_PAIRING_CACHE_PATH = "$MODULE_CACHE_DIR/router.pairing.json"
        private const val PREFS_ROUTER = "kitsunrouter_pairing"
        private const val KEY_ROUTER_IP = "router_ip"
        private const val KEY_ROUTER_TOKEN = "router_token"
        private const val KEY_ROUTER_ID = "router_id"
        private const val KEY_ROUTER_PAIRED = "router_paired"
        private const val KEY_ROUTER_STATUS_SEQ = "router_status_seq"

        private val PROP_LOW_NETWORK_SIMULATION = BooleanRootPropSpec(
            persistProp = "persist.kitsunping.dev_score_sim_enable",
            defaultValue = false
        )

        private val PROP_ONNX_ENABLED = BooleanRootPropSpec(
            persistProp = "persist.kitsunping.onnx.enable",
            runtimeProp = "kitsunping.onnx.enable",
            defaultValue = true,
            syncSystemProp = true
        )

        private val PROP_ONNX_LEARNING_ENABLED = BooleanRootPropSpec(
            persistProp = "persist.kitsunping.onnx.learning_enable",
            runtimeProp = "kitsunping.onnx.learning_enable",
            defaultValue = true,
            syncSystemProp = true
        )

        private val PROP_ONNX_USE_DEFAULT_MODEL = BooleanRootPropSpec(
            persistProp = "persist.kitsunping.onnx.use_default_model",
            runtimeProp = "kitsunping.onnx.use_default_model",
            defaultValue = true,
            syncSystemProp = true
        )

        private val PROP_IPV6_CALIBRATION = BooleanRootPropSpec(
            persistProp = "persist.kitsunping.calibrate_ipv6_enable",
            defaultValue = false
        )

        private val PROP_GRANULAR_LATENCY = BooleanRootPropSpec(
            persistProp = "persist.kitsunping.calibrate_granular_latency_enable",
            defaultValue = false
        )
    }
}

private sealed class SyncResult {
    data class Success(
        val runtimeModel: Map<String, TargetPolicyRule>,
        val summary: List<String>
    ) : SyncResult()

    data class RouterFailed(
        val runtimeModel: Map<String, TargetPolicyRule>,
        val summary: List<String>
    ) : SyncResult()

    data class RuntimeFailed(val reason: String) : SyncResult()
}

private data class RouterPairingState(
    val routerIp: String = "",
    val token: String = "",
    val routerId: String = "",
    val paired: Boolean = false
)

private data class RouterSignatureUi(
    val bssid: String = "",
    val band: String = "",
    val channel: String = "",
    val width: String = ""
)
