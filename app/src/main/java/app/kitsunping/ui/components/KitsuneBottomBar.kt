package app.kitsunping.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class BottomBarItem<T>(val id: T, val label: String, val icon: ImageVector)

/** Bottom navigation where the current tab sits in a bigger bubble. */
@Composable
fun <T> KitsuneBottomBar(
    items: List<BottomBarItem<T>>,
    selected: T,
    reducedMotionEnabled: Boolean,
    onSelect: (T) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceVariant, tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 6.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            items.forEach { item ->
                val active = item.id == selected
                val bubble by animateDpAsState(
                    targetValue = if (active) 56.dp else 32.dp,
                    animationSpec = if (reducedMotionEnabled) snap() else spring(dampingRatio = 0.6f, stiffness = 500f),
                    label = "bubbleSize"
                )
                val iconSize by animateDpAsState(
                    targetValue = if (active) 30.dp else 24.dp,
                    animationSpec = if (reducedMotionEnabled) snap() else spring(),
                    label = "iconSize"
                )
                val bubbleColor by animateColorAsState(
                    targetValue = if (active) colors.primary else colors.surfaceVariant,
                    label = "bubbleColor"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(item.id) })
                        .heightIn(min = 76.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Fixed height so the labels stay on one line while the bubble grows.
                    Box(modifier = Modifier.height(58.dp), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(bubble)
                                .clip(CircleShape)
                                .background(bubbleColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                item.icon,
                                contentDescription = null,
                                tint = if (active) colors.onPrimary else colors.onSurfaceVariant,
                                modifier = Modifier.size(iconSize)
                            )
                        }
                    }
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) colors.primary else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
