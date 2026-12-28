package app.kitsunping.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.kitsunping.R
import app.kitsunping.ui.components.KitsuneActionRow
import app.kitsunping.ui.components.KitsuneCard
import app.kitsunping.ui.components.KitsuneDialog
import app.kitsunping.ui.components.KitsuneSwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The release on offer; Settings and the start-up check both write it. */
private var offer by mutableStateOf<AppRelease?>(null)

private const val APK_MIME = "application/vnd.android.package-archive"

/** "Update now or later" window. Place it once, at the root of the app. */
@Composable
fun AppUpdateDialog() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { AppUpdate.automaticOffer(context) }?.let { offer = it }
    }

    val release = offer ?: return
    KitsuneDialog(
        title = stringResource(R.string.update_available, release.version),
        onDismiss = {
            AppUpdate.snooze(context, release.version)
            offer = null
            progress = null
            failed = false
        },
        confirmText = stringResource(R.string.update_now),
        confirmEnabled = progress == null,
        dismissText = stringResource(R.string.update_later),
        onConfirm = {
            failed = false
            val apk = release.apkUrl
            if (apk == null) {
                openInBrowser(context, release.pageUrl)
            } else {
                progress = 0
                scope.launch {
                    val installed = runCatching { downloadAndInstall(context, apk, release.version) { progress = it } }
                    progress = null
                    failed = installed.getOrDefault(false) == false
                }
            }
        }
    ) {
        progress?.let {
            Text(stringResource(R.string.update_downloading, it), style = MaterialTheme.typography.titleSmall)
            LinearProgressIndicator(progress = { it / 100f }, modifier = Modifier.fillMaxWidth())
        }
        if (failed) {
            Text(stringResource(R.string.update_failed), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { openInBrowser(context, release.pageUrl) }) {
                Text(stringResource(R.string.update_open_page))
            }
        }
        if (release.notes.isNotBlank()) {
            Text(release.notes, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Settings block: installed version, automatic check and manual check. */
@Composable
fun AppUpdateSettingsCard() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(AppUpdate.isEnabled(context)) }
    var status by remember { mutableStateOf<Int?>(null) }

    KitsuneCard(
        title = stringResource(R.string.application),
        subtitle = stringResource(R.string.installed_version, AppUpdate.installedVersion(context))
    ) {
        KitsuneSwitchRow(
            label = stringResource(R.string.update_auto),
            description = stringResource(R.string.update_auto_description),
            checked = enabled,
            onCheckedChange = {
                enabled = it
                AppUpdate.setEnabled(context, it)
            }
        )
        KitsuneActionRow(
            label = stringResource(R.string.update_check_now),
            description = status?.let { stringResource(it) },
            icon = Icons.Outlined.SystemUpdate,
            onClick = {
                status = R.string.update_checking
                scope.launch {
                    status = when (val result = withContext(Dispatchers.IO) { AppUpdate.checkNow(context) }) {
                        is AppUpdate.Result.Available -> {
                            offer = result.release
                            null
                        }
                        AppUpdate.Result.UpToDate -> R.string.update_up_to_date
                        AppUpdate.Result.Failed -> R.string.update_check_failed
                    }
                }
            }
        )
    }
}

/**
 * Downloads with the system download manager and hands the file to the system
 * installer, which refuses an APK signed with a different key.
 */
private suspend fun downloadAndInstall(
    context: Context,
    url: String,
    version: String,
    onProgress: (Int) -> Unit
): Boolean {
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val name = "KitsunpingApp-${version.filter { it.isDigit() || it == '.' }}.apk"
    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { File(it, name).delete() }
    val id = manager.enqueue(
        DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setMimeType(APK_MIME)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, name)
    )
    while (true) {
        val (state, percent) = manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
            if (!cursor.moveToFirst()) return false
            val done = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) to
                if (total > 0) (done * 100 / total).toInt() else 0
        }
        onProgress(percent)
        when (state) {
            DownloadManager.STATUS_SUCCESSFUL -> break
            DownloadManager.STATUS_FAILED -> return false
        }
        delay(500)
    }
    val file = manager.getUriForDownloadedFile(id) ?: return false
    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(file, APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    return true
}

private fun openInBrowser(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
