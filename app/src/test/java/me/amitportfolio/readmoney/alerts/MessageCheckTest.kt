package me.amitportfolio.readmoney.alerts

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageCheckTest {
    private val now = Instant.parse("2026-12-16T10:00:00Z")

    @Test fun aFirstCheckGoesBackOneDay() = assertEquals(Instant.parse("2026-12-15T10:00:00Z"), lookBackFrom(null, now))

    @Test fun aLaterCheckStartsADayBeforeTheLastOne() {
        assertEquals(Instant.parse("2026-12-15T09:45:00Z"), lookBackFrom(Instant.parse("2026-12-16T09:45:00Z"), now))
        assertEquals(Instant.parse("2026-12-05T10:00:00Z"), lookBackFrom(Instant.parse("2026-12-06T10:00:00Z"), now))
    }

    @Test fun aClockThatWentBackDoesNotSkipTexts() = assertEquals(Instant.parse("2026-12-15T10:00:00Z"), lookBackFrom(Instant.parse("2027-03-01T00:00:00Z"), now))

    @Test fun comingBackAtOnceChecksOnlyOnce() {
        assertFalse(isJustDone(null, 5_000))
        assertTrue(isJustDone(5_000, 34_999))
        assertFalse(isJustDone(5_000, 35_000))
    }

    @Test fun whatWasFoundIsSaidInWords() {
        assertEquals("Up to date", checkMessage(0))
        assertEquals("1 payment added", checkMessage(1))
        assertEquals("2 payments added", checkMessage(2))
        assertEquals("Payment alerts and bank text checking are both off", checkMessage(null))
    }
}
