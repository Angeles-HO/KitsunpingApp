package app.kitsunping

/**
 * DNS choice understood by the module. Empty means "use the default"; "custom:<host>" is a
 * DNS-over-TLS server that Kitsunping has not validated.
 */
object DnsChoice {
    const val CUSTOM_PREFIX = "custom:"

    /** Choices offered for the phone-wide default. */
    val globalOptions = listOf("auto", "cloudflare", "google", "quad9", "system", "custom")

    /** Choices offered for one app: the default plus every global one. */
    val appOptions = listOf("default") + globalOptions

    private val hostPattern = Regex("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+")

    fun isValidHost(host: String): Boolean = hostPattern.matches(host.trim().lowercase())

    /** Returns the value to store, or an empty string for the default or anything invalid. */
    fun normalize(value: String?): String {
        val text = value.orEmpty().trim().lowercase()
        return when {
            text in globalOptions && text != "custom" -> text
            text.startsWith(CUSTOM_PREFIX) && isValidHost(text.removePrefix(CUSTOM_PREFIX)) -> text
            else -> ""
        }
    }

    /** Server suggested by the last calibration, or null when there is none. */
    data class Recommendation(
        val choice: String,
        val millis: Int,
        val measuredAtSec: Long = 0,
        val network: String = ""
    )

    fun parseRecommendation(raw: String): Recommendation? {
        val values = raw.lineSequence()
            .mapNotNull { line -> line.trim().split('=', limit = 2).takeIf { it.size == 2 } }
            .associate { it[0] to it[1] }
        val choice = normalize(values["choice"])
        val millis = values["ms"]?.toIntOrNull()
        if (choice.isBlank() || millis == null) return null
        val measuredAt = values["ts"]?.toLongOrNull() ?: 0
        return Recommendation(choice, millis, measuredAt, values["net"].orEmpty())
    }

    fun optionOf(value: String): String = when {
        value.startsWith(CUSTOM_PREFIX) -> "custom"
        value.isBlank() -> "default"
        else -> value
    }
}
