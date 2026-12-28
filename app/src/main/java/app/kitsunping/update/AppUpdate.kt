package app.kitsunping.update

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppRelease(val version: String, val notes: String, val pageUrl: String, val apkUrl: String?)

/** Looks for a newer release of this app on GitHub. */
object AppUpdate {
    private const val REPO_URL = "https://github.com/Angeles-HO/KitsunpingApp/"
    private const val LATEST_URL = "https://api.github.com/repos/Angeles-HO/KitsunpingApp/releases/latest"
    private const val PREFS = "app_update"
    private const val CHECK_EVERY_MS = 12 * 60 * 60 * 1000L
    private const val SNOOZE_MS = 24 * 60 * 60 * 1000L

    sealed interface Result {
        data class Available(val release: AppRelease) : Result
        data object UpToDate : Result
        data object Failed : Result
    }

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean("enabled", true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("enabled", enabled).apply()
    }

    fun installedVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    /** "Later": the same version is not offered again for a day. */
    fun snooze(context: Context, version: String) {
        prefs(context).edit()
            .putString("snoozed_version", version)
            .putLong("snoozed_until", System.currentTimeMillis() + SNOOZE_MS)
            .apply()
    }

    /** Release to offer on start-up, if any. Blocking: call it off the main thread. */
    fun automaticOffer(context: Context): AppRelease? {
        if (!isEnabled(context)) return null
        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        // Between checks the last answer is reused, so the offer survives a restart.
        val json = if (now - prefs.getLong("checked_at", 0L) in 0 until CHECK_EVERY_MS) {
            prefs.getString("latest_json", null)
        } else {
            fetch(context)
        }
        val release = parse(json ?: return null) ?: return null
        val snoozed = prefs.getString("snoozed_version", null) == release.version &&
            now < prefs.getLong("snoozed_until", 0L)
        return release.takeIf { !snoozed && isNewer(it.version, installedVersion(context)) }
    }

    /** "Check now" from Settings. Blocking: call it off the main thread. */
    fun checkNow(context: Context): Result {
        val release = fetch(context)?.let { parse(it) } ?: return Result.Failed
        return if (isNewer(release.version, installedVersion(context))) Result.Available(release) else Result.UpToDate
    }

    /** Compares dotted versions number by number: 2.10 is newer than 2.9. */
    fun isNewer(candidate: String, installed: String): Boolean {
        fun parts(value: String) = value.trim().removePrefix("v").substringBefore('-')
            .split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(installed)
        for (i in 0 until maxOf(a.size, b.size)) {
            val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (diff != 0) return diff > 0
        }
        return false
    }

    /** Only links inside this project's repository are ever opened or downloaded. */
    fun isTrusted(url: String): Boolean = url.startsWith(REPO_URL) && !url.contains("..")

    private fun parse(json: String): AppRelease? = runCatching {
        val root = JSONObject(json)
        val version = root.getString("tag_name").removePrefix("v")
        val page = root.getString("html_url")
        val assets = root.optJSONArray("assets")
        val apk = (0 until (assets?.length() ?: 0))
            .map { assets!!.getJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk") }
            ?.optString("browser_download_url")
        AppRelease(version, plainText(root.optString("body")), page, apk?.takeIf(::isTrusted))
            .takeIf { isTrusted(page) }
    }.getOrNull()

    private fun plainText(markdown: String): String = markdown.replace("\r", "").lines()
        .joinToString("\n") { it.replace(Regex("^#+\\s*"), "").replace("**", "").replace("`", "") }
        .trim()

    private fun fetch(context: Context): String? {
        val body = runCatching {
            val connection = URL(LATEST_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "KitsunpingApp")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) null
                else connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
        // A failed check is retried on the next start instead of in twelve hours.
        if (body != null) {
            prefs(context).edit()
                .putString("latest_json", body)
                .putLong("checked_at", System.currentTimeMillis())
                .apply()
        }
        return body
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
