package me.amitportfolio.readmoney.data

import androidx.room3.withWriteTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.AlertReader
import me.amitportfolio.readmoney.core.Bank
import me.amitportfolio.readmoney.core.CardKind
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.Confidence
import me.amitportfolio.readmoney.core.Flow
import me.amitportfolio.readmoney.core.Ignored
import me.amitportfolio.readmoney.core.Match
import me.amitportfolio.readmoney.core.Origin
import me.amitportfolio.readmoney.core.Outcome
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentMethod
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.Reading
import me.amitportfolio.readmoney.core.Seen
import me.amitportfolio.readmoney.core.Senders
import me.amitportfolio.readmoney.core.TimeSource
import me.amitportfolio.readmoney.core.match
import me.amitportfolio.readmoney.core.shopName
import me.amitportfolio.readmoney.core.usualCategory
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow as Stream

/** One message as it arrived. Nothing is stored until its app and sender were checked. */
class Incoming(
    val channel: Channel,
    /** The app that showed it. Empty for past messages. */
    val packageName: String?,
    val sender: String,
    val text: String,
    val notificationKey: String?,
    /** Set only when the app gave the message its own time. */
    val messageAt: Long?,
    val postedAt: Long,
    /** Android replaced the text with a placeholder. */
    val hidden: Boolean = false,
    /** The message's number in the phone's SMS inbox. */
    val inboxId: Long? = null,
)

enum class Received { SAVED, LINKED, HELD, NEEDS_INPUT, IGNORED, HIDDEN, SEEN_BEFORE, NOT_APPROVED }

/** Why a payment waits for you. Stored by name in the payment. */
enum class ReviewReason {
    /** The wording was not a known one, or the alert named no account. */
    UNSURE,
    DUPLICATE,
    TWICE,
    MOVE,
    FOREIGN;

    companion object {
        fun of(payment: Payment): ReviewReason = entries.find { it.name == payment.reviewReason }
            ?: if (payment.possibleDuplicateOfId != null) DUPLICATE else UNSURE
    }
}

/** One thing to settle in the review list. */
sealed interface Review {
    val id: String

    class OfPayment(
        val line: PaymentLine,
        val reason: ReviewReason,
        val other: PaymentLine?,
        val alerts: List<CapturedAlert>
    ) : Review {
        override val id get() = line.id
    }

    class OfAlert(val alert: CapturedAlert) : Review {
        override val id get() = alert.id
    }
}

/** What looking through past messages found, before anything is saved. */
data class Found(val new: Int, val already: Int, val unclear: Int)

const val RUPEES = "INR"

/**
 * Turns alerts into payments, as described in section 6 of the exploration document. Alerts are handled one at a time,
 * and a payment is saved together with its alert, so two alerts about one payment cannot both create it.
 */
class Capture(
    private val db: ReadMoneyDatabase,
    private val clock: Clock,
    private val closed: StateFlow<Boolean>
) {
    private val dao = db.dao()
    private val alerts = db.alerts()
    private val one = Mutex()

    private suspend fun <T> step(work: suspend () -> T): T =
        one.withLock { db.withWriteTransaction { work() } }

    /** As in [Repository]: closing ends every list first. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> live(query: () -> Stream<T>): Stream<T> =
        closed.flatMapLatest { if (it) emptyFlow() else query() }

    // Who may be read

    fun apps(): Stream<List<AlertApp>> = live { alerts.apps() }
    fun senders(): Stream<List<AlertSender>> = live { alerts.senders() }
    fun hiddenSince(since: Long): Stream<Int> =
        live { alerts.countSince(AlertOutcome.HIDDEN, since) }

    fun lastAlertAt(): Stream<Long?> = live { alerts.lastAlertAt() }

    suspend fun prepare() = step {
        if (alerts.allApps()
                .isEmpty()
        ) alerts.addApps(Senders.apps.map { AlertApp(it.packageName) })
        if (alerts.allSenders().isEmpty()) {
            alerts.addSenders(Senders.approved.map {
                AlertSender(
                    Channel.SMS,
                    Senders.key(it),
                    it,
                    SenderState.APPROVED
                )
            })
            alerts.addSenders(
                listOf(
                    AlertSender(
                        Channel.EMAIL,
                        Senders.key(KOTAK_EMAIL),
                        KOTAK_EMAIL,
                        SenderState.APPROVED
                    )
                )
            )
        }
    }

    suspend fun setApp(packageName: String, enabled: Boolean) = step {
        alerts.save(
            (alerts.app(packageName) ?: AlertApp(packageName)).copy(isEnabled = enabled)
        )
    }

    suspend fun decide(sender: AlertSender, approve: Boolean) =
        step { alerts.save(sender.copy(state = if (approve) SenderState.APPROVED else SenderState.REFUSED)) }

    suspend fun approvedSenders(channel: Channel): Set<String> =
        alerts.allSenders().filter { it.channel == channel && it.state == SenderState.APPROVED }
            .map { it.senderKey }.toSet()

    /** True when this message may be stored. A bank that is not known yet is noted by name, so you can allow it. */
    private suspend fun approved(m: Incoming): Boolean {
        if (m.packageName != null && (m.channel == Channel.OTHER || alerts.app(m.packageName)?.isEnabled != true)) return false
        if (m.hidden || !m.channel.needsSender) return true
        if (m.sender.isBlank()) return false
        val key = Senders.key(m.sender)
        val known = alerts.sender(m.channel, key)
        if (known == null && Senders.looksLikeBusiness(m.sender)) {
            val r = AlertReader.read(m.text, m.channel, m.sender)
            if (r.outcome == Outcome.PAYMENT && r.amountMinor != null) alerts.save(
                AlertSender(
                    m.channel,
                    key,
                    Senders.name(m.sender),
                    SenderState.WAITING,
                    m.postedAt
                )
            )
        }
        return known?.state == SenderState.APPROVED
    }

    // Receiving

    suspend fun receive(m: Incoming): Received {
        // Saved first and read in a second step, so a crash while reading cannot lose the alert.
        val (first, alert) = step { store(m) }
        if (alert == null) return first!!
        return step { interpret(alert) }
    }

    /** Gives either an answer, or the stored alert that still has to be read. */
    private suspend fun store(m: Incoming): Pair<Received?, CapturedAlert?> {
        if (!approved(m)) return Received.NOT_APPROVED to null
        val now = clock.millis()
        val key = Senders.key(m.sender)
        val at = m.messageAt ?: m.postedAt
        val isCode = !m.hidden && AlertReader.isCode(m.text)
        if (m.packageName != null) alerts.app(m.packageName)
            ?.let { if (at > (it.lastAlertAt ?: 0)) alerts.save(it.copy(lastAlertAt = at)) }

        val base = CapturedAlert(
            id = UUID.randomUUID().toString(),
            fingerprint = "",
            channel = m.channel,
            packageName = m.packageName,
            sender = Senders.name(m.sender),
            notificationKey = m.notificationKey,
            inboxId = m.inboxId,
            postedAt = at,
            receivedAt = now,
        )
        if (m.hidden || isCode) {
            if (m.inboxId != null) return Received.IGNORED to null
            // Neither the text nor anything worked out from it is kept: a short code could be guessed from a fingerprint.
            val print =
                hash("${m.channel}|$key|${if (isCode) "code" else "hidden"}|${m.notificationKey}|$at")
            if (alerts.byFingerprint(print) != null) return Received.SEEN_BEFORE to null
            alerts.add(
                base.copy(
                    fingerprint = print,
                    outcome = if (isCode) AlertOutcome.IGNORED else AlertOutcome.HIDDEN,
                    ignoreReason = Ignored.CODE.takeIf { isCode })
            )
            return (if (isCode) Received.IGNORED else Received.HIDDEN) to null
        }

        val textHash = hash(tidy(m.text))
        val print =
            if (m.inboxId != null) hash("inbox|${m.inboxId}|$textHash|${m.postedAt}") else hash("${m.channel}|${m.packageName}|$key|$textHash|$at")
        if (alerts.byFingerprint(print) != null) return Received.SEEN_BEFORE to null
        val alike = alerts.alike(m.channel, textHash).filter { Senders.key(it.sender) == key }
        if (m.inboxId != null) {
            if (alerts.byInboxId(m.inboxId) != null) return Received.SEEN_BEFORE to null
            twin(alike, m)?.let {
                alerts.save(it.copy(inboxId = m.inboxId))
                return Received.SEEN_BEFORE to null
            }
            if (AlertReader.read(
                    m.text,
                    m.channel,
                    m.sender
                ).outcome != Outcome.PAYMENT
            ) return Received.IGNORED to null
        } else {
            val again = alike.any { a ->
                a.notificationKey == m.notificationKey && if (m.messageAt == null) now - a.receivedAt < REPEAT else Math.abs(
                    a.postedAt - at
                ) <= SAME_MOMENT
            }
            if (again) return Received.SEEN_BEFORE to null
            // Already brought in from past messages. From now on it is known by its notification too.
            alike.filter { it.inboxId != null && it.notificationKey == null && Math.abs(it.postedAt - at) <= REPEAT }
                .minByOrNull { Math.abs(it.postedAt - at) }?.let {
                alerts.save(
                    it.copy(
                        notificationKey = m.notificationKey,
                        packageName = m.packageName,
                        postedAt = at,
                        fingerprint = print
                    )
                )
                return Received.SEEN_BEFORE to null
            }
        }
        val alert = base.copy(fingerprint = print, textHash = textHash, body = m.text)
        alerts.add(alert)
        return null to alert
    }

    /** The notification that showed the past message [m]. Each notification stands for one message only. */
    private fun twin(alike: List<CapturedAlert>, m: Incoming, taken: Set<String> = emptySet()) =
        alike.filter { it.inboxId == null && it.id !in taken && Math.abs(it.postedAt - m.postedAt) <= REPEAT }
            .minByOrNull { Math.abs(it.postedAt - m.postedAt) }

    /** Reads a stored alert, then saves, links or holds the payment it describes. */
    private suspend fun interpret(alert: CapturedAlert): Received {
        val text = alert.body ?: return Received.IGNORED
        val r = AlertReader.read(text, alert.channel, alert.sender, alert.packageName)
        val read = alert.copy(
            confidence = r.confidence,
            rule = r.rule,
            readerVersion = AlertReader.VERSION
        )
        return when {
            r.outcome == Outcome.CODE -> {
                alerts.save(
                    read.copy(
                        outcome = AlertOutcome.IGNORED,
                        ignoreReason = Ignored.CODE,
                        body = null,
                        textHash = null
                    )
                )
                Received.IGNORED
            }

            r.outcome == Outcome.IGNORED -> {
                alerts.save(read.copy(outcome = AlertOutcome.IGNORED, ignoreReason = r.ignored))
                Received.IGNORED
            }

            r.amountMinor == null -> {
                alerts.save(read.copy(outcome = AlertOutcome.NEEDS_INPUT))
                Received.NEEDS_INPUT
            }

            else -> savePayment(read, r, r.amountMinor)
        }
    }

    private suspend fun savePayment(alert: CapturedAlert, r: Reading, amount: Long): Received {
        val new = payment(alert, r, amount)
        val seen = sides(new, setOf(alert.channel)).first()
        val result = match(seen, known(new, seen))
        if (result is Match.Same) {
            val old = dao.payment(result.id)!!
            dao.save(fill(old, new, r.confidence))
            alerts.save(alert.copy(outcome = AlertOutcome.LINKED, paymentId = old.id))
            return Received.LINKED
        }
        // Foreign money stays on hold for its rupee amount, whatever else it may be.
        fun ask(why: ReviewReason, other: String) =
            if (new.status == PaymentStatus.HELD) new else new.copy(
                status = PaymentStatus.NEEDS_REVIEW,
                reviewReason = why.name,
                possibleDuplicateOfId = other
            )

        val saved = when (result) {
            is Match.Ask -> new.copy(
                status = PaymentStatus.HELD,
                reviewReason = ReviewReason.DUPLICATE.name,
                possibleDuplicateOfId = result.id
            )

            is Match.Twice -> ask(ReviewReason.TWICE, result.id)
            is Match.Move -> ask(ReviewReason.MOVE, result.id)
            else -> new
        }
        dao.save(saved)
        alerts.save(alert.copy(outcome = AlertOutcome.SAVED, paymentId = saved.id))
        return if (saved.status == PaymentStatus.HELD) Received.HELD else Received.SAVED
    }

    private suspend fun payment(alert: CapturedAlert, r: Reading, amount: Long): Payment {
        val now = clock.millis()
        val accounts = dao.allAccounts().filter { !it.isArchived }
        val account = accountFor(r, accounts)
        val merchant = r.shop?.let { merchant(it, r.handle) }
        val posted = Instant.ofEpochMilli(alert.postedAt).atZone(clock.zone)
        val postedDay = posted.toLocalDate()
        // A date far from the day the alert came is more likely misread than true.
        val day = r.date?.takeIf { it <= postedDay && it >= postedDay.minusDays(60) } ?: postedDay
        val time = r.time?.takeIf { r.date == day }
        // Emails can come hours late, so their own time says little about the payment's.
        val onlyDay = time == null && (day != postedDay || alert.channel == Channel.EMAIL)
        val at = when {
            time != null -> day.atTime(time).atZone(clock.zone)
            day == postedDay -> posted
            else -> day.atTime(LocalTime.of(23, 59)).atZone(clock.zone)
        }
        val type = when {
            r.isCardBill || r.flow == Flow.OUT && r.method == PaymentMethod.ATM -> PaymentType.TRANSFER
            r.flow == Flow.OUT -> PaymentType.EXPENSE
            r.isRefund -> PaymentType.REFUND
            else -> PaymentType.INCOME
        }
        val foreign = r.currency != RUPEES
        val sure = r.confidence == Confidence.HIGH
        return Payment(
            id = UUID.randomUUID().toString(),
            type = type,
            amountMinor = amount,
            currencyCode = r.currency,
            occurredAt = at.toInstant().toEpochMilli(),
            localDate = day.toString(),
            timeSource = if (onlyDay) TimeSource.DAY else if (time != null) TimeSource.TEXT else TimeSource.ALERT,
            accountId = account?.id.takeIf { !r.isCardBill },
            counterAccountId = if (type != PaymentType.TRANSFER) null else if (r.isCardBill) account?.id else accounts.find { it.type == AccountType.CASH }?.id,
            categoryId = when (type) {
                PaymentType.TRANSFER -> null
                PaymentType.INCOME -> OTHER_INCOME
                else -> merchant?.defaultCategoryId ?: r.shop?.let(::usualCategory)
                    ?.takeIf { id -> dao.allCategories().any { it.id == id && !it.isArchived } }
                ?: UNCATEGORISED
            },
            merchantId = merchant?.id,
            rawDescription = r.shop,
            paymentMethod = r.method,
            paidWith = if (type == PaymentType.TRANSFER) PaidWith.NO_APP else r.paidWith,
            referenceNumber = r.reference,
            status = if (foreign) PaymentStatus.HELD else if (sure) PaymentStatus.CONFIRMED else PaymentStatus.NEEDS_REVIEW,
            reviewReason = if (foreign) ReviewReason.FOREIGN.name else if (sure) null else ReviewReason.UNSURE.name,
            origin = Origin.CAPTURED,
            createdAt = now,
            updatedAt = now,
        )
    }

    private suspend fun merchant(shop: String, handle: String?): Merchant {
        val names = listOfNotNull(shop, handle).map(::alias).distinct()
        val merchant = names.firstNotNullOfOrNull { dao.merchantFor(it) } ?: Merchant(
            UUID.randomUUID().toString(), shopName(shop)
        ).also { dao.add(it) }
        for (n in names) if (dao.merchantFor(n) == null) dao.add(MerchantAlias(n, merchant.id))
        return merchant
    }

    /** How a payment is compared with others. A move has two sides, and can be recognised by either. */
    private fun sides(p: Payment, channels: Set<Channel>): List<Seen> {
        fun side(flow: Flow, account: String?) = Seen(
            p.id,
            flow,
            p.originalAmountMinor ?: p.amountMinor,
            p.originalCurrencyCode ?: p.currencyCode,
            p.occurredAt,
            p.timeSource != TimeSource.DAY,
            LocalDate.parse(p.localDate),
            p.referenceNumber,
            account,
            channels,
            p.origin == Origin.TYPED,
            p.deletedAt != null,
            timed = p.timeSource == TimeSource.TEXT,
        )

        val out = side(Flow.OUT, p.accountId)
        val into =
            side(Flow.IN, if (p.type == PaymentType.TRANSFER) p.counterAccountId else p.accountId)
        return when (p.type) {
            PaymentType.EXPENSE -> listOf(out)
            PaymentType.TRANSFER -> if (p.accountId == null) listOf(into, out) else listOf(
                out,
                into
            )

            PaymentType.INCOME, PaymentType.REFUND -> listOf(into)
        }
    }

    private suspend fun known(new: Payment, seen: Seen): List<Seen> {
        val day = LocalDate.parse(new.localDate)
        return alerts.similar(
            new.amountMinor,
            new.currencyCode,
            new.referenceNumber.orEmpty(),
            day.minusDays(1).toString(),
            day.plusDays(1).toString()
        ).flatMap { p ->
            // An amount you corrected no longer equals the alert's, but the reference still names the payment.
            val corrected =
                p.userEditedAt != null && new.referenceNumber != null && p.referenceNumber == new.referenceNumber
            sides(
                p,
                alerts.channelsOf(p.id).toSet()
            ).map {
                if (corrected) it.copy(
                    amountMinor = seen.amountMinor,
                    currency = seen.currency
                ) else it
            }
        }
    }

    /** Fills what is missing. Anything you changed yourself is left alone. */
    private fun fill(old: Payment, new: Payment, confidence: Confidence?): Payment {
        val withReference = old.copy(
            referenceNumber = old.referenceNumber ?: new.referenceNumber,
            updatedAt = clock.millis()
        )
        if (old.userEditedAt != null) return withReference
        val isMove = old.type == PaymentType.TRANSFER
        val betterTime =
            old.timeSource == TimeSource.DAY && new.timeSource != TimeSource.DAY && old.localDate == new.localDate
        val settled =
            old.status == PaymentStatus.NEEDS_REVIEW && old.reviewReason == ReviewReason.UNSURE.name && confidence == Confidence.HIGH
        return withReference.copy(
            occurredAt = if (betterTime) new.occurredAt else old.occurredAt,
            timeSource = if (betterTime) new.timeSource else old.timeSource,
            accountId = old.accountId ?: new.accountId.takeIf { !isMove },
            merchantId = old.merchantId ?: new.merchantId.takeIf { !isMove },
            rawDescription = old.rawDescription ?: new.rawDescription,
            categoryId = if (old.categoryId == UNCATEGORISED && old.type == new.type) new.categoryId else old.categoryId,
            paidWith = if (old.paidWith == PaidWith.UNKNOWN) new.paidWith else old.paidWith,
            paymentMethod = if (old.paymentMethod == PaymentMethod.UNKNOWN) new.paymentMethod else old.paymentMethod,
            status = if (settled) PaymentStatus.CONFIRMED else old.status,
            reviewReason = if (settled) null else old.reviewReason,
        )
    }

    /** Reads alerts again that an older version did not understand, or that were cut short by a crash. */
    suspend fun resume() {
        for (alert in alerts.unresolved(AlertReader.VERSION)) step { interpret(alert) }
    }

    suspend fun clearText(days: Int) =
        step { alerts.clearText(clock.millis() - days * 86_400_000L) }

    // Past messages

    /** Counts what [bringIn] would save. Nothing is stored. */
    suspend fun look(messages: List<Incoming>): Found = step {
        val names = approvedSenders(Channel.SMS)
        val taken = mutableSetOf<String>()
        val references = mutableSetOf<Triple<String, Flow?, Long>>()
        fun sameAsBefore(r: Reading, amount: Long) =
            (r.reference ?: r.time?.let { "${r.date} $it" })?.let {
                !references.add(
                    Triple(
                        it,
                        r.flow,
                        amount
                    )
                )
            } ?: false

        var new = 0
        var already = 0
        var unclear = 0
        for (m in messages.sortedBy { it.postedAt }) {
            val key = Senders.key(m.sender)
            val r = AlertReader.read(m.text, m.channel, m.sender)
            if (key !in names || r.outcome != Outcome.PAYMENT) continue
            val twin = twin(
                alerts.alike(m.channel, hash(tidy(m.text)))
                    .filter { Senders.key(it.sender) == key }, m, taken
            )?.also { taken += it.id }
            when {
                twin != null || alerts.byInboxId(m.inboxId!!) != null -> already++
                r.amountMinor == null -> unclear++
                sameAsBefore(r, r.amountMinor) -> already++
                r.reference == null -> new++
                alerts.similar(r.amountMinor, r.currency, r.reference, "", "").any { p ->
                    sides(
                        p,
                        emptySet()
                    ).any { it.flow == r.flow && it.amountMinor == r.amountMinor }
                } -> already++

                else -> new++
            }
        }
        Found(new, already, unclear)
    }

    /** Saves the payments in past messages, oldest first. Returns how many were added. Running it again adds nothing. */
    suspend fun bringIn(messages: List<Incoming>, onProgress: (Int) -> Unit = {}): Int {
        var added = 0
        messages.sortedBy { it.postedAt }.forEachIndexed { i, m ->
            val result = receive(m)
            if (result == Received.SAVED || result == Received.HELD) added++
            if (i % 20 == 0) onProgress(i)
        }
        return added
    }

    // Reviewing

    /** Everything that waits for you. What is left out of the totals comes after what is counted. */
    fun reviews(): Stream<List<Review>> = live {
        combine(
            alerts.waitingPayments(),
            alerts.waitingAlerts(),
            alerts.changes()
        ) { payments, waiting, _ ->
            payments.mapNotNull { p ->
                val line = alerts.lineNow(p.id) ?: return@mapNotNull null
                Review.OfPayment(
                    line,
                    ReviewReason.of(p),
                    p.possibleDuplicateOfId?.let { alerts.lineNow(it) },
                    alerts.ofPaymentNow(p.id)
                )
            } + waiting.map(Review::OfAlert)
        }
    }

    fun reviewCount(): Stream<Int> = live { alerts.reviewCount() }
    fun alertsOf(paymentId: String): Stream<List<CapturedAlert>> =
        live { alerts.ofPayment(paymentId) }

    suspend fun allAlerts(): List<CapturedAlert> = alerts.all()

    /** Stores an alert as it is, without reading it. */
    suspend fun put(alert: CapturedAlert) = step { alerts.save(alert) }

    /** It is right as it is, or it really is a second payment. Foreign money still waits for its rupee amount. */
    suspend fun confirm(id: String, categoryId: String? = null) = step {
        dao.payment(id)?.let { p ->
            val foreign = p.currencyCode != RUPEES
            dao.save(
                p.copy(
                    status = if (foreign) PaymentStatus.HELD else PaymentStatus.CONFIRMED,
                    reviewReason = if (foreign) ReviewReason.FOREIGN.name else null,
                    possibleDuplicateOfId = null,
                    categoryId = categoryId ?: p.categoryId,
                    userEditedAt = clock.millis(),
                    updatedAt = clock.millis(),
                ),
            )
        }
    }

    /** Both alerts describe one payment. The copy goes, and the first one keeps everything you chose for it. */
    suspend fun samePayment(id: String) = step {
        val copy = dao.payment(id) ?: return@step
        val first = copy.possibleDuplicateOfId?.let { dao.payment(it) } ?: return@step
        dao.save(fill(first, copy, null))
        alerts.relink(copy.id, first.id)
        alerts.remove(copy.id)
    }

    /** Money left one of your accounts and arrived in another. The two halves become one move. */
    suspend fun isMove(id: String) = step {
        val a = dao.payment(id) ?: return@step
        val b = a.possibleDuplicateOfId?.let { dao.payment(it) } ?: return@step
        val aPays =
            a.type == PaymentType.EXPENSE || a.type == PaymentType.TRANSFER && a.accountId != null
        val (from, to) = if (aPays) a to b else b to a
        dao.save(
            from.copy(
                type = PaymentType.TRANSFER,
                categoryId = null,
                counterAccountId = to.counterAccountId ?: to.accountId,
                paidWith = PaidWith.NO_APP,
                relatedPaymentId = null,
                status = PaymentStatus.CONFIRMED,
                reviewReason = null,
                possibleDuplicateOfId = null,
                userEditedAt = clock.millis(),
                updatedAt = clock.millis(),
            ),
        )
        alerts.relink(to.id, from.id)
        alerts.remove(to.id)
    }

    /** The alerts stay attached, so the same one cannot bring the payment back. */
    suspend fun notAPayment(id: String) = step {
        dao.setDeleted(id, clock.millis(), clock.millis())
        alerts.mark(id, AlertOutcome.IGNORED, Ignored.NOT_A_PAYMENT)
    }

    suspend fun undoNotAPayment(id: String) = step {
        dao.setDeleted(id, null, clock.millis())
        alerts.mark(id, AlertOutcome.SAVED, null)
    }

    suspend fun dismissAlert(id: String) = step {
        alerts.byId(id)?.let {
            alerts.save(
                it.copy(
                    outcome = AlertOutcome.IGNORED,
                    ignoreReason = Ignored.NOT_A_PAYMENT
                )
            )
        }
    }

    suspend fun undoDismissAlert(id: String) = step {
        alerts.byId(id)
            ?.let { alerts.save(it.copy(outcome = AlertOutcome.NEEDS_INPUT, ignoreReason = null)) }
    }

    /** Saves the payment an alert spoke of, with the amount it left out. */
    suspend fun enterAmount(alertId: String, amountMinor: Long) {
        require(amountMinor > 0)
        step {
            val alert = alerts.byId(alertId) ?: return@step
            val read = alert.body?.let {
                AlertReader.read(
                    it,
                    alert.channel,
                    alert.sender,
                    alert.packageName
                )
            } ?: Reading(Outcome.PAYMENT, flow = Flow.OUT)
            // You have seen it now, so only a possible duplicate still needs an answer.
            savePayment(
                alert,
                read.copy(confidence = Confidence.HIGH, currency = RUPEES),
                amountMinor
            )
        }
    }

    /** Gives a shop its real name, for this payment and for every later alert that shows the same code. */
    suspend fun nameShop(paymentId: String, name: String) = step {
        val shown = name.trim().replace(Regex("\\s+"), " ")
        val p = dao.payment(paymentId)
        if (p == null || shown.isEmpty()) return@step
        val old = p.merchantId?.let { id -> dao.allMerchants().find { it.id == id } }
        val shop = dao.merchantFor(alias(shown)) ?: Merchant(
            UUID.randomUUID().toString(),
            shown,
            old?.defaultCategoryId
        ).also {
            dao.add(it)
            dao.add(MerchantAlias(alias(shown), it.id))
        }
        (p.rawDescription ?: old?.displayName)?.let {
            alerts.save(
                MerchantAlias(
                    alias(it),
                    shop.id
                )
            )
        }
        dao.save(
            p.copy(
                merchantId = shop.id,
                userEditedAt = clock.millis(),
                updatedAt = clock.millis()
            )
        )
    }

    private companion object {
        const val KOTAK_EMAIL = "Kotak Mahindra Bank"
        const val OTHER_INCOME = "other-income"
        const val REPEAT = 10 * 60_000L
        const val SAME_MOMENT = 2_000L

        fun tidy(text: String) = text.trim().replace(Regex("\\s+"), " ")
        fun hash(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}

/** The form in which shop names are compared. */
fun alias(name: String): String = name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

/** The account an alert means: the one with its last digits, or the bank's only account of that kind. */
fun accountFor(r: Reading, accounts: List<Account>): Account? {
    val kind = when {
        r.card == CardKind.CREDIT -> AccountType.CREDIT_CARD
        r.bank != null -> AccountType.BANK
        else -> null
    }
    val fitting =
        accounts.filter { (r.bank == null || it.bank == r.bank) && (kind == null || it.type == kind) }
    if (r.digits != null) fitting.filter { a ->
        a.maskedDigits?.let {
            it.endsWith(r.digits) || r.digits.endsWith(
                it
            )
        } == true
    }.singleOrNull()?.let { return it }
    if (r.bank == null) return null
    val only = fitting.singleOrNull() ?: return null
    // A debit card has other digits than the account behind it. Any other difference means another account.
    return only.takeIf { r.digits == null || it.maskedDigits == null || r.card == CardKind.DEBIT }
}

private val Account.bank: Bank?
    get() = "$id $name".lowercase(Locale.ROOT).let { n ->
        when {
            "kotak" in n -> Bank.KOTAK
            "hdfc" in n -> Bank.HDFC
            "overseas" in n || Regex("""\biob\b""").containsMatchIn(n) -> Bank.IOB
            else -> null
        }
    }
