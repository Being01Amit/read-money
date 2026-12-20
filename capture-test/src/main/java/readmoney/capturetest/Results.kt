package readmoney.capturetest

import java.time.LocalDate
import kotlin.math.abs

/** A payment you know happened, taken from your bank statement or typed in as you paid. */
data class KnownPayment(val id: Long, val date: LocalDate, val amountPaise: Long)

data class CapturedPayment(val id: Long, val date: LocalDate, val amountPaise: Long, val channel: Channel, val at: Long)

data class Match(val payment: KnownPayment, val alerts: List<CapturedPayment>)

data class Bucket(val total: Int, val captured: Int, val byChannel: Map<Channel, Int>) {
    val percent: Int? get() = if (total == 0) null else captured * 100 / total
}

object Results {
    const val SMALL_LIMIT_PAISE = 500_00L

    /**
     * Pairs each known payment with at most one alert per channel, and uses each alert once.
     * Alerts may arrive up to a day late. Same-day pairs are settled first.
     */
    fun match(payments: List<KnownPayment>, alerts: List<CapturedPayment>): List<Match> {
        val found = payments.associate { it.id to mutableListOf<CapturedPayment>() }
        val used = mutableSetOf<Long>()
        for (daysLate in 0L..1L) {
            for (p in payments) for (channel in Channel.entries) {
                val mine = found.getValue(p.id)
                if (mine.any { it.channel == channel }) continue
                alerts.filter {
                    it.id !in used && it.channel == channel && it.amountPaise == p.amountPaise &&
                        it.date == p.date.plusDays(daysLate)
                }.minByOrNull { a -> mine.firstOrNull()?.let { abs(it.at - a.at) } ?: a.at }
                    ?.let { mine += it; used += it.id }
            }
        }
        return payments.map { Match(it, found.getValue(it.id)) }
    }

    fun bucket(matches: List<Match>, small: Boolean): Bucket {
        val mine = matches.filter { (it.payment.amountPaise <= SMALL_LIMIT_PAISE) == small }
        return Bucket(
            total = mine.size,
            captured = mine.count { it.alerts.isNotEmpty() },
            byChannel = Channel.entries.associateWith { c -> mine.count { m -> m.alerts.any { it.channel == c } } },
        )
    }

    /** Minutes between the first and last alert for payments reported more than once. */
    fun spreadMinutes(matches: List<Match>): List<Long> =
        matches.filter { it.alerts.size > 1 }
            .map { m -> (m.alerts.maxOf { it.at } - m.alerts.minOf { it.at }) / 60_000 }
            .sorted()

    /** The decision rule from section 15 of the exploration document. */
    fun verdict(large: Bucket, small: Bucket): String {
        val l = large.percent ?: return "Add payments above ₹500 to get a result."
        val s = small.percent ?: return "Add payments of ₹500 or less to get a result."
        return when {
            l < 90 -> "Too few large payments captured. Find out why before building the app."
            s < 70 -> "Good for large payments, weak for small ones. Continue, with more weight on quick manual entry."
            else -> "Good enough to continue as planned."
        }
    }
}
