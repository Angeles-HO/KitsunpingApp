package app.kitsunping.ui.screens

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
import app.kitsunping.ui.components.CardHeaderWithInfo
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
    var syncLogExpanded by rememberSaveable { mutableStateOf(false) }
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
    val cardEntries = appCards.map { it }
    val cardRows = remember(cardEntries) {
        cardEntries.chunked(2)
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

    Box(
        modifier = Modifier
            .padding(contentPadding)
            .fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = if (stickyVisible) 84.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CardHeaderWithInfo(
                        title = stringResource(R.string.profiles_per_app),
                        infoText = stringResource(R.string.profiles_per_app_info)
                    )
                    Text(
                        text = stringResource(if (applyInProgress) R.string.runtime_syncing_status else R.string.runtime_synced_status),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = stringResource(if (routerPaired) R.string.router_connected else R.string.router_not_connected),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (routerPaired) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    Text(
                        text = stringResource(R.string.saved_rules, appPolicies.size),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(stringResource(R.string.runtime_match), style = MaterialTheme.typography.labelSmall)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary)
                            )
                            Text(stringResource(R.string.pending), style = MaterialTheme.typography.labelSmall)
                        }

                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CardHeaderWithInfo(
                        title = stringResource(R.string.dns_default_title),
                        infoText = stringResource(R.string.dns_default_info)
                    )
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
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CardHeaderWithInfo(
                        title = stringResource(R.string.target_transition),
                        infoText = stringResource(R.string.target_transition_info)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.last_transitions),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (parsedTransitionHistory.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.no_transitions),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                parsedTransitionHistory.take(4).forEachIndexed { index, entry ->
                                    val isCurrent = index == 0
                                    val accentColor = if (isCurrent) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(accentColor)
                                        )
                                        Text(
                                            text = "${targetTransitionDisplayLabel(entry.fromState)} -> ${targetTransitionDisplayLabel(entry.toState)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCurrent) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Card(
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "terminal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "> target.state=${normalizedTargetState}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "> policy.request=${terminalPolicyRequest}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "> sync=${terminalSyncStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "> transitions=${parsedTransitionHistory.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "> reason=${normalizedTargetReason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CardHeaderWithInfo(
                        title = stringResource(R.string.rule_cards),
                        infoText = stringResource(R.string.rule_cards_info)
                    )
                    if (appCards.isEmpty()) {
                        Text(stringResource(R.string.no_rules), style = MaterialTheme.typography.bodySmall)
                    }

                    cardRows.forEach { rowCards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowCards.forEach { cardEntry ->
                                AppRuleCard(
                                    rule = cardEntry,
                                    onEdit = {
                                        openEditEditor(
                                            cardEntry.packageName,
                                            TargetPolicyRule(
                                                profile = cardEntry.profile,
                                                priority = cardEntry.priority,
                                                enabled = cardEntry.enabled,
                                                dns = cardEntry.dns
                                            )
                                        )
                                    },
                                    onDelete = {
                                        onRequestDeleteAppPolicy(cardEntry.packageName)
                                    },
                                    onToggleEnabled = { nowEnabled ->
                                        onRequestSaveAppPolicy(
                                            cardEntry.packageName,
                                            cardEntry.profile,
                                            cardEntry.priority,
                                            nowEnabled,
                                            cardEntry.dns
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowCards.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (syncSummary.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .animateContentSize(AppMotion.contentSizeSpec(reducedMotionEnabled)),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CardHeaderWithInfo(
                            title = stringResource(R.string.last_sync),
                            infoText = stringResource(R.string.last_sync_info)
                        )
                        Button(
                            onClick = { syncLogExpanded = !syncLogExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(if (syncLogExpanded) R.string.hide_details else R.string.view_details))
                        }
                        if (syncLogExpanded) {
                            syncSummary.forEach { line ->
                                Text(line, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        if (editorVisible) {
            AlertDialog(
                onDismissRequest = { editorVisible = false },
                // Keeps the buttons clear of the system bars; the content scrolls.
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp),
                properties = DialogProperties(usePlatformDefaultWidth = false),
                title = {
                    Text(stringResource(if (editorMode == EditorMode.ADD) R.string.add_profile else R.string.edit_profile))
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(if (editorMode == EditorMode.ADD) R.string.add_profile_info else R.string.edit_profile_info),
                            style = MaterialTheme.typography.bodySmall
                        )

                        if (editorMode == EditorMode.ADD) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = search,
                                        onValueChange = { search = it },
                                        label = { Text(stringResource(R.string.search_app)) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.Search,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (filteredApps.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.no_apps_found),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Column(
                                            modifier = Modifier.heightIn(max = 240.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            filteredApps.take(6).forEach { entry ->
                                                val pkg = entry.packageName.lowercase()
                                                val isSelected = selectedPackage.equals(pkg, ignoreCase = true)
                                                Card(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            val current = appPolicies[pkg]
                                                            selectedPackage = pkg
                                                            selectedProfile = current?.profile ?: selectedProfile
                                                            selectedPriority = current?.priority ?: selectedPriority
                                                            selectedEnabled = current?.enabled ?: true
                                                        },
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isSelected) {
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                                        } else {
                                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                                        }
                                                    ),
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = if (isSelected) {
                                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surface
                                                        }
                                                    ),
                                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Card(
                                                            shape = CircleShape,
                                                            colors = CardDefaults.cardColors(
                                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                                            ),
                                                            border = BorderStroke(
                                                                1.dp,
                                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                                            )
                                                        ) {
                                                            if (entry.iconBitmap != null) {
                                                                Image(
                                                                    bitmap = entry.iconBitmap.asImageBitmap(),
                                                                    contentDescription = null,
                                                                    modifier = Modifier
                                                                        .size(28.dp)
                                                                        .clip(CircleShape),
                                                                    contentScale = ContentScale.Crop
                                                                )
                                                            } else {
                                                                Text(
                                                                    text = entry.label.take(2).uppercase(),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                                )
                                                            }
                                                        }

                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = entry.label,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = entry.packageName,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }

                                                        if (isSelected) {
                                                            Icon(
                                                                Icons.Outlined.CheckCircle,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (selectedPackage.isNotBlank()) {
                                Text(
                                    text = stringResource(R.string.selected_package, selectedPackage),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = selectedPackage,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(stringResource(R.string.package_label)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        SelectBoxField(
                            label = stringResource(R.string.profile_label),
                            selectedValue = selectedProfile,
                            options = listOf("stable", "speed", "gaming", "benchmark_gaming", "benchmark_speed"),
                            optionDescriptions = mapOf(
                                "stable" to stringResource(R.string.profile_stable_info),
                                "speed" to stringResource(R.string.profile_speed_info),
                                "gaming" to stringResource(R.string.profile_gaming_info),
                                "benchmark_gaming" to stringResource(R.string.profile_benchmark_gaming_info),
                                "benchmark_speed" to stringResource(R.string.profile_benchmark_speed_info)
                            ),
                            onSelect = { selectedProfile = it }
                        )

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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.enabled), style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = selectedEnabled, onCheckedChange = { selectedEnabled = it })
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onRequestSaveAppPolicy(
                                selectedPackage,
                                selectedProfile,
                                selectedPriority,
                                selectedEnabled,
                                dnsValue(selectedDns, selectedDnsHost)
                            )
                            editorVisible = false
                        },
                        enabled = selectedPackage.isNotBlank() && dnsInputValid(selectedDns, selectedDnsHost)
                    ) {
                        Text(stringResource(R.string.save))
                    }
                },
                dismissButton = {
                    Button(onClick = { editorVisible = false }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            )
        }

        Card(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = if (stickyVisible) 94.dp else 20.dp)
                .size(56.dp)
                .clickable(onClick = { openAddEditor() }),
            shape = RoundedCornerShape(14.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        if (stickyVisible) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEach { option ->
                        val description = optionDescriptions[option].orEmpty()
                        Text(
                            text = "${nameOf(option)}: $description",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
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

@Composable
private fun AppRuleCard(
    rule: AppRuleUiModel,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val iconBitmap = remember(rule.packageName, rule.iconBitmap) {
        resolveRuleIconBitmap(context, rule.packageName, rule.iconBitmap)
    }

    val profileContainer = when (rule.profile.lowercase()) {
        "gaming" -> MaterialTheme.colorScheme.tertiaryContainer
        "benchmark", "benchmark_gaming" -> MaterialTheme.colorScheme.secondaryContainer
        "benchmark_speed" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        "speed" -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val profileContent = when (rule.profile.lowercase()) {
        "gaming" -> MaterialTheme.colorScheme.onTertiaryContainer
        "benchmark", "benchmark_gaming" -> MaterialTheme.colorScheme.onSecondaryContainer
        "benchmark_speed" -> MaterialTheme.colorScheme.onPrimaryContainer
        "speed" -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val priorityBorderColor = when (rule.priority.lowercase()) {
        "high" -> MaterialTheme.colorScheme.error
        "medium" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }
    val priorityTextColor = when (rule.priority.lowercase()) {
        "high" -> MaterialTheme.colorScheme.error
        "medium" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val chipStatus = when {
        !rule.routerConnected -> RuleStatus.ROUTER_FAILED
        else -> rule.state
    }

    Card(
        modifier = modifier.heightIn(min = 224.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RuleStatusDot(status = chipStatus)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.delete_rule),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.edit_profile),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Card(
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.app_icon),
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = rule.appLabel.take(2).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                }

                Text(
                    text = rule.appLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rule.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(if (rule.enabled) R.string.enabled else R.string.disabled),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rule.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.heightIn(max = 28.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = profileContainer)
                ) {
                    Text(
                        text = profileDisplayName(rule.profile),
                        style = MaterialTheme.typography.labelMedium,
                        color = profileContent,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }
                Card(
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, priorityBorderColor),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = profileDisplayName(rule.priority),
                        style = MaterialTheme.typography.labelMedium,
                        color = priorityTextColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }

        }
    }
}

@Composable
private fun RuleStatusDot(
    status: RuleStatus,
    modifier: Modifier = Modifier
) {
    val dotColor = when (status) {
        RuleStatus.RUNTIME_SYNCED -> MaterialTheme.colorScheme.primary
        RuleStatus.PENDING_SYNC -> MaterialTheme.colorScheme.tertiary
        RuleStatus.ROUTER_FAILED -> MaterialTheme.colorScheme.error
    }

    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(dotColor)
    )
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
