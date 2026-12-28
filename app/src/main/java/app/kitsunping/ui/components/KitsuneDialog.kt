package app.kitsunping.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.kitsunping.R

/**
 * The one modal of the app. With no [confirmText] it only shows a close button;
 * the content scrolls and the buttons stay clear of the system bars.
 */
@Composable
fun KitsuneDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String? = null,
    onConfirm: () -> Unit = {},
    confirmEnabled: Boolean = true,
    dismissText: String = stringResource(if (confirmText == null) R.string.close else android.R.string.cancel),
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        },
        confirmButton = {
            if (confirmText != null) {
                Button(onClick = onConfirm, enabled = confirmEnabled) { Text(confirmText) }
            } else {
                TextButton(onClick = onDismiss) { Text(dismissText) }
            }
        },
        dismissButton = if (confirmText != null) {
            { TextButton(onClick = onDismiss) { Text(dismissText) } }
        } else {
            null
        }
    )
}
