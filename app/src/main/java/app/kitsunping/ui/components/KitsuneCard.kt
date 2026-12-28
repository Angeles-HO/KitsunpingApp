package app.kitsunping.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kitsunping.R

/** How much a box stands out. */
enum class CardTone { Default, Subtle, Accent, Warning }

/**
 * The one box of the app: every block of text or controls goes inside it.
 *
 * Header pieces are optional (icon, title, subtitle, info button, extra action);
 * [collapsible] hides the content until the header is tapped. Change the look
 * here and it changes on every screen.
 */
@Composable
fun KitsuneCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    icon: ImageVector? = null,
    info: String? = null,
    tone: CardTone = CardTone.Default,
    highlight: Boolean = false,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = false,
    spacing: Dp = 12.dp,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = when {
            highlight -> colors.primaryContainer
            tone == CardTone.Subtle -> colors.surfaceVariant.copy(alpha = 0.45f)
            tone == CardTone.Accent -> colors.primaryContainer.copy(alpha = 0.55f)
            tone == CardTone.Warning -> colors.errorContainer
            else -> colors.surfaceVariant.copy(alpha = 0.7f)
        },
        label = "cardColor"
    )
    val contentColor = when (tone) {
        CardTone.Warning -> colors.onErrorContainer
        else -> colors.onSurface
    }
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    var infoOpen by rememberSaveable { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = contentColor),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.animateContentSize()) {
            if (title != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (collapsible) Modifier.clickable { expanded = !expanded } else Modifier)
                        .heightIn(min = 56.dp)
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (icon != null) {
                        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = title, style = MaterialTheme.typography.titleMedium)
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    action?.invoke()
                    if (info != null) {
                        IconButton(onClick = { infoOpen = true }) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.information),
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }
                    if (collapsible) {
                        Icon(
                            if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = stringResource(if (expanded) R.string.details_hide else R.string.details_show),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
            }
            if (!collapsible || expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = if (title == null) 16.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                    content = content
                )
            }
        }
    }

    if (infoOpen && info != null) {
        KitsuneDialog(title = title.orEmpty(), onDismiss = { infoOpen = false }) {
            Text(info, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Scrolling column shared by every tab, so margins and gaps match. */
@Composable
fun KitsuneScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}
