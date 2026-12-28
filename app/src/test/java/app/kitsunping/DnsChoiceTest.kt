package app.kitsunping

import org.junit.Assert.assertEquals
import org.junit.Test

class DnsChoiceTest {
    @Test
    fun readsTheRecommendationFromCalibration() {
        assertEquals(
            DnsChoice.Recommendation("quad9", 24, 1, "mobile"),
            DnsChoice.parseRecommendation("choice=quad9\nms=24\nts=1\nnet=mobile\n")
        )
        assertEquals(null, DnsChoice.parseRecommendation(""))
        assertEquals(null, DnsChoice.parseRecommendation("choice=bad;rm\nms=24"))
    }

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
