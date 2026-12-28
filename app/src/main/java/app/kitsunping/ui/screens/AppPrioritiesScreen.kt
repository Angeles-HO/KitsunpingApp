package app.kitsunping.ui.screens

import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.Add
import app.kitsunping.ui.components.KitsuneChoice
import app.kitsunping.ui.components.KitsuneNotice
import app.kitsunping.ui.components.KitsuneActionRow
import app.kitsunping.ui.components.KitsuneValueRow
import app.kitsunping.ui.components.KitsuneDialog
import app.kitsunping.ui.components.KitsuneScreen
import app.kitsunping.ui.components.CardTone
import app.kitsunping.ui.components.KitsuneCard
import android.text.format.DateUtils
import android.net.NetworkCapabilities
import android.net.ConnectivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.kitsunping.DnsChoice
import app.kitsunping.InstalledAppEntry
import app.kitsunping.R
import app.kitsunping.TargetPolicyRule
import app.kitsunping.ui.animation.AppMotion
import java.util.Locale

private data class AppRuleUiModel(
    val packageName: String,
    val appLabel: String,
    val iconBitmap: Bitmap?,
    val profile: String,
    val priority: String,
    val enabled: Boolean,
    val dns: String,
    val state: RuleStatus,
    val routerConnected: Boolean
)

private enum class RuleStatus { RUNTIME_SYNCED, PENDING_SYNC, ROUTER_FAILED }

private enum class EditorMode { ADD, EDIT }

private data class TargetTransitionEntry(
    val tsSec: Long,
    val fromState: String,
    val toState: String,
    val reason: String
)

private val appIconFallbackCache = mutableMapOf<String, Bitmap?>()

@Composable
fun AppPrioritiesScreen(
    contentPadding: PaddingValues,
    installedApps: List<InstalledAppEntry>,
    appPolicies: Map<String, TargetPolicyRule>,
    runtimePolicies: Map<String, TargetPolicyRule>,
    syncSummary: List<String>,
    targetState: String,
    targetStateReason: String,
    targetStateHistory: List<String>,
    policyRequest: String,
    routerPaired: Boolean,
    reducedMotionEnabled: Boolean,
    applyInProgress: Boolean,
    defaultDns: String,
    dnsRecommendation: DnsChoice.Recommendation?,
    onRequestSaveDefaultDns: (String) -> Unit,
    onRequestSaveAppPolicy: (String, String, String, Boolean, String) -> Unit,
    onRequestDeleteAppPolicy: (String) -> Unit,
    onRequestApplyPolicies: () -> Unit
) {
    var editorVisible by rememberSaveable { mutableStateOf(false) }
    var editorMode by rememberSaveable { mutableStateOf(EditorMode.ADD) }
    var search by rememberSaveable { mutableStateOf("") }
    var selectedPackage by rememberSaveable { mutableStateOf("") }
    var selectedProfile by rememberSaveable { mutableStateOf("stable") }
    var selectedPriority by rememberSaveable { mutableStateOf("medium") }
    var selectedEnabled by rememberSaveable { mutableStateOf(true) }
    var selectedDns by rememberSaveable { mutableStateOf("default") }
    var selectedDnsHost by rememberSaveable { mutableStateOf("") }
    var globalDns by rememberSaveable(defaultDns) {
        mutableStateOf(DnsChoice.optionOf(defaultDns.ifBlank { "system" }))
    }
    var globalDnsHost by rememberSaveable(defaultDns) {
        mutableStateOf(defaultDns.removePrefix(DnsChoice.CUSTOM_PREFIX).takeIf { defaultDns.startsWith(DnsChoice.CUSTOM_PREFIX) }.orEmpty())
    }

    val normalizedSearch = search.trim().lowercase()
    val appEntryByPackage = remember(installedApps) {
        installedApps.associateBy { it.packageName.lowercase() }
    }
    val appLabelByPackage = remember(installedApps) {
        installedApps.associate { it.packageName.lowercase() to it.label }
    }
    val filteredApps = remember(installedApps, normalizedSearch) {
        installedApps
            .filter {
                if (normalizedSearch.isBlank()) return@filter true
                it.label.lowercase().contains(normalizedSearch) ||
                    it.packageName.lowercase().contains(normalizedSearch)
            }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
    }

    val appCards = appPolicies.entries.sortedWith(
        compareBy<Map.Entry<String, TargetPolicyRule>> {
            appLabelByPackage[it.key.lowercase()].orEmpty().ifBlank { it.key }
        }.thenBy { it.key }
    ).map { (pkg, rule) ->
        val normalizedPackage = pkg.lowercase()
        val appEntry = appEntryByPackage[normalizedPackage]
        val label = appEntry?.label.orEmpty().ifBlank { pkg }
        AppRuleUiModel(
            packageName = pkg,
            appLabel = label,
            iconBitmap = appEntry?.iconBitmap,
            profile = rule.profile,
            priority = rule.priority,
            enabled = rule.enabled,
            dns = rule.dns,
            state = resolveRuleState(
                routerConnected = routerPaired,
                rule = rule,
                runtimeRule = runtimePolicies[pkg]
            ),
            routerConnected = routerPaired
        )
    }

    val pendingChanges = appCards.count { it.state == RuleStatus.PENDING_SYNC }
    val normalizedTargetState = normalizeTargetTransitionState(targetState)
    val normalizedTargetReason = targetStateReason.ifBlank { "none" }
    val terminalPolicyRequest = policyRequest.ifBlank { "none" }
    val terminalSyncStatus = syncSummary.firstOrNull().orEmpty().ifBlank { "waiting_sync" }
    val parsedTransitionHistory = remember(targetStateHistory) {
        targetStateHistory.mapNotNull { parseTargetTransitionEntry(it) }
    }
    val stickyVisible = applyInProgress || pendingChanges > 0

    fun openAddEditor() {
        editorMode = EditorMode.ADD
        search = ""
        selectedPackage = ""
        selectedProfile = "stable"
        selectedPriority = "medium"
        selectedEnabled = true
        selectedDns = "default"
        selectedDnsHost = ""
        editorVisible = true
    }

    fun openEditEditor(packageName: String, rule: TargetPolicyRule) {
        editorMode = EditorMode.EDIT
        search = ""
        val normalizedPackage = packageName.trim().lowercase()
        selectedPackage = normalizedPackage
        selectedProfile = rule.profile
        selectedPriority = rule.priority
        selectedEnabled = rule.enabled
        selectedDns = DnsChoice.optionOf(rule.dns)
        selectedDnsHost = if (selectedDns == "custom") rule.dns.removePrefix(DnsChoice.CUSTOM_PREFIX) else ""
        editorVisible = true
    }

    val pendingLabel = stringResource(R.string.pending)
    val pausedLabel = stringResource(R.string.apps_rule_off)
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .padding(contentPadding)
            .fillMaxSize()
    ) {
        KitsuneScreen(
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.padding(bottom = if (stickyVisible) 108.dp else 0.dp)
        ) {
            KitsuneCard(
                title = stringResource(R.string.apps_yours),
                info = stringResource(R.string.profiles_per_app_info),
                spacing = 8.dp
            ) {
                if (appCards.isEmpty()) {
                    Text(stringResource(R.string.apps_empty), style = MaterialTheme.typography.bodyMedium)
                }
                appCards.forEach { card ->
                    val rule = TargetPolicyRule(
                        profile = card.profile,
                        priority = card.priority,
                        enabled = card.enabled,
                        dns = card.dns
                    )
                    val summary = listOfNotNull(
                        profileDisplayName(card.profile),
                        pausedLabel.takeIf { !card.enabled },
                        pendingLabel.takeIf { card.routerConnected && card.state == RuleStatus.PENDING_SYNC }
                    ).joinToString(" · ")
                    val icon = remember(card.packageName, card.iconBitmap) {
                        resolveRuleIconBitmap(context, card.packageName, card.iconBitmap)
                    }
                    KitsuneActionRow(
                        label = card.appLabel,
                        description = summary,
                        leading = { AppIcon(icon, card.appLabel) },
                        onClick = { openEditEditor(card.packageName, rule) },
                        trailing = {
                            Switch(
                                checked = card.enabled,
                                onCheckedChange = { enabled ->
                                    onRequestSaveAppPolicy(card.packageName, card.profile, card.priority, enabled, card.dns)
                                }
                            )
                        }
                    )
                }
                Button(
                    onClick = { openAddEditor() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.apps_add))
                }
            }

            KitsuneCard(
                title = stringResource(R.string.dns_default_title),
                subtitle = dnsLabel(DnsChoice.optionOf(defaultDns.ifBlank { "system" })),
                info = stringResource(R.string.dns_default_info),
                collapsible = true,
                spacing = 10.dp
            ) {
                DnsRecommendationBlock(dnsRecommendation, defaultDns, onRequestSaveDefaultDns)
                DnsSelector(
                    option = globalDns,
                    options = DnsChoice.globalOptions,
                    host = globalDnsHost,
                    onOptionChange = { globalDns = it },
                    onHostChange = { globalDnsHost = it }
                )
                Button(
                    onClick = { onRequestSaveDefaultDns(dnsValue(globalDns, globalDnsHost)) },
                    enabled = dnsInputValid(globalDns, globalDnsHost),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.dns_save_default))
                }
            }

            KitsuneCard(
                title = stringResource(R.string.details_show),
                collapsible = true,
                spacing = 8.dp
            ) {
                KitsuneValueRow(
                    stringResource(R.string.target_transition),
                    normalizedTargetState
                )
                KitsuneValueRow("policy.request", terminalPolicyRequest)
                KitsuneValueRow("reason", normalizedTargetReason)
                KitsuneValueRow("sync", terminalSyncStatus)
                Text(
                    stringResource(if (routerPaired) R.string.router_connected else R.string.router_not_connected),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(stringResource(R.string.last_transitions), style = MaterialTheme.typography.titleSmall)
                if (parsedTransitionHistory.isEmpty()) {
                    Text(stringResource(R.string.no_transitions), style = MaterialTheme.typography.bodySmall)
                }
                parsedTransitionHistory.take(4).forEach { entry ->
                    Text(
                        "${targetTransitionDisplayLabel(entry.fromState)} → ${targetTransitionDisplayLabel(entry.toState)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (syncSummary.size > 1) {
                    Text(stringResource(R.string.last_sync), style = MaterialTheme.typography.titleSmall)
                    syncSummary.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        if (editorVisible) {
            KitsuneDialog(
                title = stringResource(if (editorMode == EditorMode.ADD) R.string.add_profile else R.string.edit_profile),
                onDismiss = { editorVisible = false },
                confirmText = stringResource(R.string.save),
                confirmEnabled = selectedPackage.isNotBlank() && dnsInputValid(selectedDns, selectedDnsHost),
                onConfirm = {
                    onRequestSaveAppPolicy(
                        selectedPackage,
                        selectedProfile,
                        selectedPriority,
                        selectedEnabled,
                        dnsValue(selectedDns, selectedDnsHost)
                    )
                    editorVisible = false
                }
            ) {
                if (editorMode == EditorMode.ADD) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text(stringResource(R.string.search_app)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredApps.isEmpty()) {
                        Text(stringResource(R.string.no_apps_found), style = MaterialTheme.typography.bodySmall)
                    }
                    // The chosen app stays on top so the mode buttons are not far below it.
                    val chosen = appEntryByPackage[selectedPackage]
                    val shown = if (chosen != null) listOf(chosen) else filteredApps.take(5)
                    shown.forEach { entry ->
                        val pkg = entry.packageName.lowercase()
                        val selected = selectedPackage == pkg
                        KitsuneActionRow(
                            label = entry.label,
                            leading = { AppIcon(entry.iconBitmap, entry.label) },
                            onClick = {
                                if (selected) {
                                    selectedPackage = ""
                                } else {
                                    val current = appPolicies[pkg]
                                    selectedPackage = pkg
                                    selectedProfile = current?.profile ?: selectedProfile
                                    selectedPriority = current?.priority ?: selectedPriority
                                    selectedEnabled = current?.enabled ?: true
                                }
                            },
                            trailing = {
                                if (selected) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        )
                    }
                } else {
                    Text(
                        appLabelByPackage[selectedPackage].orEmpty().ifBlank { selectedPackage },
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Text(stringResource(R.string.profile_label), style = MaterialTheme.typography.titleSmall)
                KitsuneChoice(
                    options = listOf("stable", "speed", "gaming"),
                    selected = selectedProfile,
                    label = { profileDisplayName(it) },
                    onSelected = { selectedProfile = it }
                )

                KitsuneCard(
                    title = stringResource(R.string.advanced_options),
                    tone = CardTone.Subtle,
                    collapsible = true,
                    spacing = 10.dp
                ) {
                    SelectBoxField(
                        label = stringResource(R.string.priority_label),
                        selectedValue = selectedPriority,
                        options = listOf("low", "medium", "high"),
                        optionDescriptions = mapOf(
                            "low" to stringResource(R.string.priority_low_info),
                            "medium" to stringResource(R.string.priority_medium_info),
                            "high" to stringResource(R.string.priority_high_info)
                        ),
                        onSelect = { selectedPriority = it }
                    )
                    DnsSelector(
                        option = selectedDns,
                        options = DnsChoice.appOptions,
                        host = selectedDnsHost,
                        onOptionChange = { selectedDns = it },
                        onHostChange = { selectedDnsHost = it }
                    )
                    KitsuneChoice(
                        options = listOf("benchmark_gaming", "benchmark_speed"),
                        selected = selectedProfile,
                        label = { profileDisplayName(it) },
                        onSelected = { selectedProfile = it },
                        perRow = 2
                    )
                }

                if (editorMode == EditorMode.EDIT) {
                    TextButton(
                        onClick = {
                            onRequestDeleteAppPolicy(selectedPackage)
                            editorVisible = false
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.delete_rule))
                    }
                }
            }
        }

        if (stickyVisible) {
            KitsuneCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                tone = CardTone.Accent,
                spacing = 8.dp
            ) {
                Text(
                    if (applyInProgress) stringResource(R.string.syncing_runtime) else stringResource(R.string.pending_changes, pendingChanges),
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = onRequestApplyPolicies,
                    enabled = pendingChanges > 0 && !applyInProgress,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(if (applyInProgress) R.string.applying else R.string.apply_now))
                }
            }
        }
    }
}

@Composable
private fun AppIcon(bitmap: Bitmap?, label: String) {
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.size(40.dp).clip(CircleShape),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(label.take(2).uppercase(), style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun dnsValue(option: String, host: String): String = when (option) {
    "default" -> ""
    "custom" -> DnsChoice.CUSTOM_PREFIX + host.trim().lowercase()
    else -> option
}

private fun dnsInputValid(option: String, host: String): Boolean =
    option != "custom" || DnsChoice.isValidHost(host)

@Composable
private fun dnsLabel(option: String): String = stringResource(
    when (option) {
        "default" -> R.string.dns_option_default
        "auto" -> R.string.dns_option_auto
        "cloudflare" -> R.string.dns_option_cloudflare
        "google" -> R.string.dns_option_google
        "quad9" -> R.string.dns_option_quad9
        "system" -> R.string.dns_option_system
        else -> R.string.dns_option_custom
    }
)

@Composable
private fun dnsDescription(option: String): String = stringResource(
    when (option) {
        "default" -> R.string.dns_desc_default
        "auto" -> R.string.dns_desc_auto
        "cloudflare" -> R.string.dns_desc_cloudflare
        "google" -> R.string.dns_desc_google
        "quad9" -> R.string.dns_desc_quad9
        "system" -> R.string.dns_desc_system
        else -> R.string.dns_desc_custom
    }
)

@Composable
private fun DnsSelector(
    option: String,
    options: List<String>,
    host: String,
    onOptionChange: (String) -> Unit,
    onHostChange: (String) -> Unit
) {
    val labels = options.associateWith { dnsLabel(it) }
    SelectBoxField(
        label = "DNS",
        selectedValue = option,
        options = options,
        optionDescriptions = options.associateWith { dnsDescription(it) },
        displayName = { labels.getValue(it) },
        onSelect = onOptionChange
    )
    if (option == "custom") {
        OutlinedTextField(
            value = host,
            onValueChange = onHostChange,
            label = { Text(stringResource(R.string.dns_custom_host)) },
            singleLine = true,
            isError = host.isNotBlank() && !DnsChoice.isValidHost(host),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(R.string.dns_custom_warning),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
fun SelectBoxField(
    label: String,
    selectedValue: String,
    options: List<String>,
    optionDescriptions: Map<String, String> = emptyMap(),
    displayName: ((String) -> String)? = null,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var infoVisible by remember { mutableStateOf(false) }
    // profileDisplayName is composable, so the names are resolved up front.
    val names = (options + selectedValue).associateWith { displayName?.invoke(it) ?: profileDisplayName(it) }
    val nameOf: (String) -> String = { names[it] ?: it }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (optionDescriptions.isNotEmpty()) {
                Text(
                    text = if (infoVisible) stringResource(R.string.hide_info) else "(i)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { infoVisible = !infoVisible }
                )
            }
        }

        if (infoVisible && optionDescriptions.isNotEmpty()) {
            KitsuneNotice(options.joinToString("\n") { "${nameOf(it)}: ${optionDescriptions[it].orEmpty()}" })
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Text(
                    text = nameOf(selectedValue),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("▼", style = MaterialTheme.typography.labelSmall)
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(nameOf(option)) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun profileDisplayName(value: String): String = when (value.lowercase()) {
    "stable" -> stringResource(R.string.quality_stable)
    "speed" -> stringResource(R.string.quality_speed)
    "gaming" -> stringResource(R.string.profile_gaming_name)
    "low" -> stringResource(R.string.risk_low)
    "medium" -> stringResource(R.string.risk_medium)
    "high" -> stringResource(R.string.risk_high)
    "none" -> stringResource(R.string.boot_none)
    "benchmark", "benchmark_gaming" -> "Bench Ping"
    "benchmark_speed" -> "Bench Speed"
    else -> value
        .replace('_', ' ')
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
}

private fun resolveRuleState(
    routerConnected: Boolean,
    rule: TargetPolicyRule,
    runtimeRule: TargetPolicyRule?
): RuleStatus {
    if (!routerConnected) return RuleStatus.ROUTER_FAILED

    val applied = if (rule.enabled) {
        runtimeRule != null && runtimeRule.profile == rule.profile && runtimeRule.priority == rule.priority
    } else {
        runtimeRule == null
    }
    return if (applied) RuleStatus.RUNTIME_SYNCED else RuleStatus.PENDING_SYNC
}

private fun normalizeTargetTransitionState(state: String): String {
    return when (state.trim().uppercase(Locale.ROOT)) {
        "IDLE", "APP_OVERRIDE", "NETWORK_DECISION", "REQUEST_WRITTEN" -> state.trim().uppercase(Locale.ROOT)
        "POLICY_APPLIED" -> "REQUEST_WRITTEN"
        else -> "IDLE"
    }
}

private fun targetTransitionDisplayLabel(state: String): String {
    return when (normalizeTargetTransitionState(state)) {
        "IDLE" -> "IDLE"
        "APP_OVERRIDE" -> "APP_OVERRIDE"
        "NETWORK_DECISION" -> "NETWORK_DECISION"
        "REQUEST_WRITTEN" -> "REQUEST_WRITTEN"
        else -> "IDLE"
    }
}

private fun parseTargetTransitionEntry(raw: String): TargetTransitionEntry? {
    val parts = raw.split('|')
    if (parts.size < 4) return null
    val ts = parts[0].trim().toLongOrNull() ?: 0L
    val from = normalizeTargetTransitionState(parts[1])
    val to = normalizeTargetTransitionState(parts[2])
    val reason = parts.drop(3).joinToString("|").trim().ifBlank { "none" }
    return TargetTransitionEntry(tsSec = ts, fromState = from, toState = to, reason = reason)
}

private fun resolveRuleIconBitmap(
    context: android.content.Context,
    packageName: String,
    preloaded: Bitmap?
): Bitmap? {
    if (preloaded != null) return preloaded
    val cacheKey = packageName.lowercase(Locale.ROOT)
    if (appIconFallbackCache.containsKey(cacheKey)) {
        return appIconFallbackCache[cacheKey]
    }

    val loaded = runCatching {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        convertDrawableToBitmap(drawable, width = 96, height = 96)
    }.getOrNull()

    appIconFallbackCache[cacheKey] = loaded
    return loaded
}

private fun convertDrawableToBitmap(drawable: Drawable, width: Int, height: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        val bitmap = drawable.bitmap
        return if (bitmap.width != width || bitmap.height != height) {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        } else {
            bitmap
        }
    }

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

/** The calibration's suggestion, offered only on the kind of network it was measured on. */
@Composable
private fun DnsRecommendationBlock(
    recommendation: DnsChoice.Recommendation?,
    currentDns: String,
    onUse: (String) -> Unit
) {
    if (recommendation == null) {
        Text(stringResource(R.string.dns_recommended_none), style = MaterialTheme.typography.bodySmall)
        return
    }
    val context = LocalContext.current
    val age = DateUtils.getRelativeTimeSpanString(
        recommendation.measuredAtSec * 1000,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS
    )
    Text(
        stringResource(
            R.string.dns_recommended,
            recommendation.choice.replaceFirstChar(Char::uppercase),
            recommendation.millis,
            stringResource(networkLabel(recommendation.network)),
            age
        ),
        style = MaterialTheme.typography.bodySmall
    )
    var mismatch by remember(recommendation) {
        mutableStateOf(recommendation.network != currentNetworkKind(context))
    }
    if (mismatch) {
        Text(
            stringResource(R.string.dns_recommended_other_network),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    } else if (recommendation.choice != currentDns) {
        OutlinedButton(
            onClick = {
                // The network may have changed while the screen was open.
                if (recommendation.network == currentNetworkKind(context)) {
                    onUse(recommendation.choice)
                } else {
                    mismatch = true
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.dns_use_recommended))
        }
    }
}

private fun networkLabel(kind: String): Int = when (kind) {
    "wifi" -> R.string.dns_network_wifi
    "mobile" -> R.string.dns_network_mobile
    else -> R.string.dns_network_other
}

/** Same names the module writes: wifi, mobile or other (VPN and the rest). */
private fun currentNetworkKind(context: Context): String {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return "other"
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return "other"
    return when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "other"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
        else -> "other"
    }
}
