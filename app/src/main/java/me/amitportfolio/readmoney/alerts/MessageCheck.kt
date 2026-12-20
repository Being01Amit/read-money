package me.amitportfolio.readmoney.alerts

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.data.Incoming
import me.amitportfolio.readmoney.data.Repository
import me.amitportfolio.readmoney.data.Settings
import java.time.Duration
import java.time.Instant

/** The bank texts on this phone. */
interface BankTexts {
    val isAllowed: Boolean
    suspend fun read(since: Long, senders: Set<String>): List<Incoming>
}

/** How far before the last check to look again, because a text can arrive late. */
private val OVERLAP = Duration.ofDays(1)

/** Coming back twice within this time checks only once. */
private const val JUST_DONE = 30_000L

/** Where to start reading texts. A first check goes back one day. Older texts stay for "Find earlier payments". */
fun lookBackFrom(last: Instant?, now: Instant): Instant = minOf(last ?: now, now).minus(OVERLAP)

/** [finished] and [now] count the time since the phone started. */
fun isJustDone(finished: Long?, now: Long): Boolean = finished != null && now - finished < JUST_DONE

/** What a check you asked for found. Null means there was nothing it could look at. */
fun checkMessage(added: Int?): String = when (added) {
    null -> "Payment alerts and bank text checking are both off"
    0 -> "Up to date"
    else -> "${payments(added)} added"
}

/**
 * Looks for payments that did not record themselves: alerts still on screen, and bank texts in the inbox. A text already
 * known from its alert, or seen before, is not counted again.
 */
class MessageCheck(
    private val texts: BankTexts,
    private val isListening: () -> Boolean,
    /** Hands on the alerts still on screen, and returns once they are handled. */
    private val lookAtAlerts: suspend () -> Unit,
    private val elapsed: () -> Long,
    private val now: () -> Instant = Instant::now,
) {
    private val one = Mutex()
    private var finished: Long? = null

    /** Returns how many payments were added, or null when alerts and texts are both off. Without [always], a check just done is not repeated. */
    suspend fun run(repository: Repository, settings: Settings, always: Boolean): Int? =
        one.withLock {
            if (!always && isJustDone(finished, elapsed())) return 0
            val choices = settings.choices.first()
            val listening = isListening()
            val reading = choices.checkTexts && texts.isAllowed
            if (!listening && !reading) return null
            val before = repository.paymentCount().first()
            if (listening) lookAtAlerts()
            if (reading) {
                val started = now()
                val found = texts.read(
                    lookBackFrom(choices.lastMessageCheck, started).toEpochMilli(),
                    repository.capture.approvedSenders(Channel.SMS)
                )
                repository.capture.bringIn(found)
                // Saved only now, so a check that failed is done again in full.
                settings.setLastMessageCheck(started)
            }
            finished = elapsed()
            (repository.paymentCount().first() - before).coerceAtLeast(0)
        }
}
