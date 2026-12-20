package readmoney.capturetest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ResultsTest {
    private val day = LocalDate.of(2027, 1, 2)
    private fun alert(id: Long, paise: Long, c: Channel, date: LocalDate = day, at: Long = id) = CapturedPayment(id, date, paise, c, at)

    @Test fun `one payment can be reported on several channels`() {
        val m = Results.match(listOf(KnownPayment(1, day, 4000)), listOf(alert(1, 4000, Channel.SMS), alert(2, 4000, Channel.EMAIL)))
        assertEquals(2, m.single().alerts.size)
    }

    @Test fun `two equal payments need two alerts`() {
        val pays = listOf(KnownPayment(1, day, 2000), KnownPayment(2, day, 2000))
        assertEquals(1, Results.bucket(Results.match(pays, listOf(alert(1, 2000, Channel.SMS))), small = true).captured)
        assertEquals(2, Results.bucket(Results.match(pays, listOf(alert(1, 2000, Channel.SMS), alert(2, 2000, Channel.SMS))), true).captured)
    }

    @Test fun `a late email counts but not two days later`() {
        val p = listOf(KnownPayment(1, day, 4000))
        assertTrue(Results.match(p, listOf(alert(1, 4000, Channel.EMAIL, day.plusDays(1)))).single().alerts.isNotEmpty())
        assertTrue(Results.match(p, listOf(alert(1, 4000, Channel.EMAIL, day.plusDays(2)))).single().alerts.isEmpty())
    }

    @Test fun `a same-day alert is not taken by yesterday's payment`() {
        val p = listOf(KnownPayment(1, day.minusDays(1), 4000), KnownPayment(2, day, 4000))
        val m = Results.match(p, listOf(alert(1, 4000, Channel.SMS)))
        assertTrue(m[0].alerts.isEmpty())
        assertEquals(1, m[1].alerts.size)
    }

    @Test fun `five hundred rupees counts as small`() {
        val m = Results.match(listOf(KnownPayment(1, day, 50000), KnownPayment(2, day, 50001)), emptyList())
        assertEquals(1, Results.bucket(m, small = true).total)
        assertEquals(1, Results.bucket(m, small = false).total)
    }

    @Test fun `follows the decision rule`() {
        fun b(total: Int, got: Int) = Bucket(total, got, emptyMap())
        assertTrue(Results.verdict(b(10, 9), b(10, 7)).startsWith("Good enough"))
        assertTrue(Results.verdict(b(10, 9), b(10, 6)).startsWith("Good for large"))
        assertTrue(Results.verdict(b(10, 8), b(10, 9)).startsWith("Too few"))
        assertTrue(Results.verdict(b(0, 0), b(10, 9)).startsWith("Add payments above"))
    }
}
