package app.kitsunping

import org.junit.Assert.assertEquals
import org.junit.Test

class DnsChoiceTest {
    @Test
    fun normalizeAcceptsKnownAndValidCustomChoices() {
        assertEquals("quad9", DnsChoice.normalize(" Quad9 "))
        assertEquals("custom:dns.example.net", DnsChoice.normalize("custom:DNS.example.net"))
        assertEquals("", DnsChoice.normalize("default"))
        assertEquals("", DnsChoice.normalize("custom"))
        assertEquals("", DnsChoice.normalize("custom:bad;rm -rf /"))
        assertEquals("", DnsChoice.normalize("custom:-x.example"))
        assertEquals("", DnsChoice.normalize("no output"))
    }
}
