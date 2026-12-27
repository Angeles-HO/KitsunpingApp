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

    val descriptions = mapOf(
        "default" to "Use the DNS selected as default.",
        "auto" to "Fastest of the validated servers on the current network.",
        "cloudflare" to "Validated. Fast general purpose resolver.",
        "google" to "Validated. Stable general purpose resolver.",
        "quad9" to "Validated. Blocks known malicious domains.",
        "system" to "Leave the DNS of the phone and the network untouched.",
        "custom" to "Your own server. Not validated by Kitsunping."
    )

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

    fun optionOf(value: String): String = when {
        value.startsWith(CUSTOM_PREFIX) -> "custom"
        value.isBlank() -> "default"
        else -> value
    }

    fun label(option: String): String = when (option) {
        "default" -> "Default"
        "auto" -> "Automatic"
        "cloudflare" -> "Cloudflare"
        "google" -> "Google"
        "quad9" -> "Quad9 (security)"
        "system" -> "System (no change)"
        "custom" -> "Custom (not validated)"
        else -> option
    }
}
