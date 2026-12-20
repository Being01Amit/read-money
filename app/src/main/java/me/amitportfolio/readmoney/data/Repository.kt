package me.amitportfolio.readmoney.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room3.withWriteTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CalendarRules
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.core.Filter
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentMethod
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.Report
import me.amitportfolio.readmoney.core.ReportRange
import me.amitportfolio.readmoney.core.report
import me.amitportfolio.readmoney.core.searchedRupees
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/** The parts of a payment you can enter or change. */
data class Draft(
    val type: PaymentType = PaymentType.EXPENSE,
    val amountMinor: Long = 0,
    val categoryId: String? = null,
    val accountId: String? = null,
    val counterAccountId: String? = null,
    val paidWith: PaidWith = PaidWith.UNKNOWN,
    val shop: String = "",
    val note: String = "",
    val occurredAt: Instant,
)

/** The payment a refund belongs to, and the refunds of a payment. */
data class Linked(val original: PaymentLine?, val refunds: List<PaymentLine>)

/** A name is already taken by another account or category. */
class NameTaken : Exception()

/** The only way screens reach stored payments. */
class Repository(
    private val db: ReadMoneyDatabase,
    private val realClock: Clock,
    private val sampleClock: Clock? = null
) {
    private val dao = db.dao()
    private val alerts = db.alerts()
    private val closed = MutableStateFlow(false)
    private val holdsSample = MutableStateFlow(false)
    val capture = Capture(db, realClock, closed)

    /** The real time, except in the sample app while the made-up ledger is loaded. That one always ends on the same day. */
    val clock: Clock get() = sampleClock?.takeIf { holdsSample.value } ?: realClock

    /**
     * Every list and report goes through here. Closing ends them all first, so a screen that is still open, perhaps in the
     * background, never reads a closed database.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> live(query: () -> Flow<T>): Flow<T> =
        closed.flatMapLatest { if (it) emptyFlow() else query() }

    val today: LocalDate get() = LocalDate.now(clock)

    /** Today, and the next day once midnight passes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun days(): Flow<LocalDate> = holdsSample.flatMapLatest {
        flow {
            while (true) {
                emit(today)
                delay(
                    Duration.between(
                        clock.instant(),
                        today.plusDays(1).atStartOfDay(clock.zone).toInstant()
                    ).toMillis().coerceAtLeast(1_000)
                )
            }
        }
    }

    /** Fills a new, empty database with the starting accounts and categories. */
    suspend fun prepare() {
        db.withWriteTransaction {
            if (dao.allCategories().isEmpty()) {
                dao.addCategories(Starters.categories)
                dao.addAccounts(Starters.accounts)
            }
        }
        capture.prepare()
        holdsSample.value = dao.holdsSample()
    }

    // Reading

    fun accounts(): Flow<List<Account>> = live { dao.accounts() }
    fun categories(): Flow<List<Category>> = live { dao.categories() }
    fun categoryUse(type: PaymentType, since: LocalDate): Flow<Map<String?, Int>> =
        live { dao.categoryUse(type, since) }.map { rows -> rows.associate { it.id to it.count } }

    fun recent(count: Int): Flow<List<PaymentLine>> = live { dao.recent(count) }
    fun line(id: String): Flow<PaymentLine?> = live { dao.line(id) }
    fun paymentCount(): Flow<Int> = live { dao.paymentCount() }
    fun linesBetween(from: LocalDate, to: LocalDate): Flow<List<PaymentLine>> =
        live { dao.linesBetween(from, to) }

    fun report(range: ReportRange): Flow<Report> =
        linesBetween(
            minOf(range.shown.from, range.compare.from),
            maxOf(range.shown.to, range.compare.to)
        ).map { report(it, range) }

    fun matching(filter: Filter): Flow<PagingData<PaymentLine>> = live { pager(filter) }

    private fun pager(filter: Filter) =
        Pager(PagingConfig(pageSize = 60, enablePlaceholders = false)) {
            with(filter) {
                dao.matching(
                    direction.name,
                    categories.isEmpty(),
                    categories,
                    accounts.isEmpty(),
                    accounts,
                    apps.isEmpty(),
                    apps,
                    from,
                    to,
                    likeText,
                    rupeeText
                )
            }
        }.flow

    /** Totals per day, or per month for search results. */
    fun buckets(filter: Filter, monthly: Boolean = false): Flow<Map<String, Bucket>> =
        with(filter) {
            live {
                dao.buckets(
                    monthly,
                    direction.name,
                    categories.isEmpty(),
                    categories,
                    accounts.isEmpty(),
                    accounts,
                    apps.isEmpty(),
                    apps,
                    from,
                    to,
                    likeText,
                    rupeeText
                )
            }
        }.map { rows -> rows.associateBy { it.bucket } }

    /** How many payments each category, account or app would show, with every other filter kept. */
    fun categoryCounts(filter: Filter): Flow<Map<String?, Int>> =
        facets("category", filter.copy(categories = emptySet()))

    fun appCounts(filter: Filter): Flow<Map<String?, Int>> =
        facets("app", filter.copy(apps = emptySet()))

    /** A move between two accounts is found under both of them. */
    fun accountCounts(filter: Filter): Flow<Map<String?, Int>> =
        filter.copy(accounts = emptySet()).let { f ->
            combine(
                facets("account", f),
                facets("movedTo", f)
            ) { from, to ->
                (from.keys + to.keys).associateWith {
                    (from[it] ?: 0) + (to[it] ?: 0)
                }
            }
        }

    fun count(filter: Filter): Flow<Int> =
        buckets(filter).map { days -> days.values.sumOf { it.count } }

    private fun facets(by: String, filter: Filter): Flow<Map<String?, Int>> = with(filter) {
        live {
            dao.facets(
                by,
                direction.name,
                categories.isEmpty(),
                categories,
                accounts.isEmpty(),
                accounts,
                apps.isEmpty(),
                apps,
                from,
                to,
                likeText,
                rupeeText
            )
        }
    }.map { rows -> rows.associate { it.id to it.count } }

    private val Filter.likeText get() = escaped(text.trim())
    private val Filter.rupeeText get() = searchedRupees(text).orEmpty()
    private fun escaped(text: String) =
        text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    suspend fun lastTime(line: PaymentLine): LastTime? =
        line.merchantId?.let { dao.lastTime(it, line.occurredAt.toEpochMilli(), line.id) }

    suspend fun shopsLike(text: String): List<String> = dao.shopsLike(escaped(text.trim()))
    suspend fun lastAccountUsed(type: PaymentType): String? = dao.lastAccountUsed(type)
    suspend fun lastAppUsed(accountId: String): PaidWith? = dao.lastAppUsed(accountId)

    /** Payments a refund could belong to, or refunds that could belong to a payment. */
    suspend fun refundChoices(id: String): List<PaymentLine> = dao.payment(id)?.let { p ->
        if (p.type == PaymentType.REFUND) dao.refundChoices(
            p.amountMinor,
            p.occurredAt,
            LocalDate.parse(p.localDate).minusDays(180),
            p.merchantId
        )
        else dao.unlinkedRefunds(p.amountMinor, p.occurredAt, p.merchantId)
    }.orEmpty()

    fun linked(id: String): Flow<Linked> =
        combine(live { dao.original(id) }, live { dao.refundsOf(id) }, ::Linked)

    suspend fun draft(id: String): Draft? = dao.payment(id)?.let { p ->
        Draft(
            // Foreign money has no rupee amount yet, so the form starts empty.
            p.type,
            if (p.currencyCode == RUPEES) p.amountMinor else 0,
            p.categoryId,
            p.accountId,
            p.counterAccountId,
            p.paidWith,
            shop = p.merchantId?.let { m -> dao.allMerchants().find { it.id == m }?.displayName }
                .orEmpty(),
            note = p.note.orEmpty(),
            occurredAt = Instant.ofEpochMilli(p.occurredAt),
        )
    }

    // Changing

    /** Adds a payment, or changes the one called [id]. Returns its ID. */
    suspend fun save(draft: Draft, id: String? = null): String = db.withWriteTransaction {
        val now = clock.millis()
        val old = id?.let { dao.payment(it) }
        val foreign = old != null && old.currencyCode != RUPEES
        val stillForeign = foreign && draft.amountMinor <= 0
        require(draft.amountMinor > 0 || stillForeign) { "A payment needs an amount" }
        // Changing a detail does not answer whether this is the same payment as another one.
        val stillHeld =
            stillForeign || old?.status == PaymentStatus.HELD && old.possibleDuplicateOfId != null
        val transfer = draft.type == PaymentType.TRANSFER
        val account = draft.accountId?.let { a -> dao.allAccounts().find { it.id == a } }
        val app = when {
            transfer -> PaidWith.NO_APP
            account?.type == AccountType.CASH -> PaidWith.NO_APP
            else -> draft.paidWith
        }
        val base = old ?: Payment(
            UUID.randomUUID().toString(),
            draft.type,
            draft.amountMinor,
            occurredAt = 0,
            localDate = "",
            createdAt = now,
            updatedAt = now
        )
        val changed = base.copy(
            type = draft.type,
            amountMinor = if (stillForeign) base.amountMinor else draft.amountMinor,
            currencyCode = if (stillForeign) base.currencyCode else RUPEES,
            originalAmountMinor = if (foreign && !stillForeign) base.amountMinor else base.originalAmountMinor,
            originalCurrencyCode = if (foreign && !stillForeign) base.currencyCode else base.originalCurrencyCode,
            occurredAt = draft.occurredAt.toEpochMilli(),
            localDate = if (old?.occurredAt == draft.occurredAt.toEpochMilli()) old.localDate else draft.occurredAt.atZone(
                clock.zone
            ).toLocalDate().toString(),
            accountId = draft.accountId,
            counterAccountId = draft.counterAccountId.takeIf { transfer },
            categoryId = if (transfer) null else draft.categoryId
                ?: if (draft.type == PaymentType.INCOME) "other-income" else UNCATEGORISED,
            merchantId = merchantId(draft.shop),
            paidWith = app,
            paymentMethod = if (old != null && old.accountId == draft.accountId && old.paidWith == app) old.paymentMethod else method(
                account?.type,
                app
            ),
            // Checking it yourself settles anything that was waiting for a look.
            status = if (stillHeld) PaymentStatus.HELD else PaymentStatus.CONFIRMED,
            reviewReason = base.reviewReason.takeIf { stillHeld },
            possibleDuplicateOfId = base.possibleDuplicateOfId.takeIf { stillHeld },
            relatedPaymentId = base.relatedPaymentId.takeIf { draft.type == PaymentType.REFUND },
            note = draft.note.trim().ifEmpty { null },
            userEditedAt = if (old == null) null else now,
            updatedAt = now,
        )
        dao.save(changed)
        changed.id
    }

    private fun method(type: AccountType?, app: PaidWith): PaymentMethod = when {
        type == AccountType.CASH -> PaymentMethod.CASH
        app == PaidWith.GOOGLE_PAY || app == PaidWith.PAYTM -> PaymentMethod.UPI
        type == AccountType.CREDIT_CARD -> PaymentMethod.CARD
        type == AccountType.WALLET -> PaymentMethod.WALLET
        else -> PaymentMethod.UNKNOWN
    }

    private suspend fun merchantId(shop: String): String? {
        val name = shop.trim().replace(Regex("\\s+"), " ")
        if (name.isEmpty()) return null
        val alias = alias(name)
        dao.merchantFor(alias)?.let { return it.id }
        val merchant = Merchant(UUID.randomUUID().toString(), name)
        dao.add(merchant)
        dao.add(MerchantAlias(alias, merchant.id))
        return merchant.id
    }

    /** Later alerts from this shop start with this category. Payments already there stay as they are. */
    suspend fun learn(merchantId: String, categoryId: String?) =
        dao.setUsualCategory(merchantId, categoryId)

    suspend fun usualCategory(merchantId: String): String? = dao.usualCategory(merchantId)

    suspend fun linkRefund(refundId: String, originalId: String?) =
        dao.relate(refundId, originalId, clock.millis())

    suspend fun delete(id: String) = dao.setDeleted(id, clock.millis(), clock.millis())
    suspend fun undoDelete(id: String) = dao.setDeleted(id, null, clock.millis())

    suspend fun save(category: Category) = db.withWriteTransaction {
        val same = dao.allCategories().any {
            it.id != category.id && it.kind == category.kind && it.name.equals(
                category.name.trim(),
                ignoreCase = true
            )
        }
        if (same) throw NameTaken()
        dao.save(category.copy(name = category.name.trim()))
    }

    suspend fun newCategory(name: String, icon: String, kind: CategoryKind): Category =
        db.withWriteTransaction {
            val order = dao.allCategories().filter { it.kind == kind && !it.isSystem }
                .maxOfOrNull { it.sortOrder } ?: 0
            Category(
                UUID.randomUUID().toString(),
                name.trim(),
                kind,
                icon,
                sortOrder = order + 1
            ).also { save(it) }
        }

    /** Removes an unused category. One with payments is only hidden, so old reports stay right. */
    suspend fun remove(category: Category) = db.withWriteTransaction {
        if (dao.paymentsInCategory(category.id) == 0) dao.removeCategory(category.id) else dao.save(
            category.copy(isArchived = true)
        )
    }

    suspend fun save(account: Account) = db.withWriteTransaction {
        val same = dao.allAccounts()
            .any { it.id != account.id && it.name.equals(account.name.trim(), ignoreCase = true) }
        if (same) throw NameTaken()
        dao.save(account.copy(name = account.name.trim()))
    }

    suspend fun newAccount(name: String, type: AccountType, digits: String?): Account =
        db.withWriteTransaction {
            val all = dao.allAccounts()
            // The first free place in the colour order, so two accounts share a colour only when all are taken.
            val colour =
                (0..4).firstOrNull { c -> all.none { it.colour == c && !it.isArchived } } ?: 5
            Account(
                UUID.randomUUID().toString(),
                name.trim(),
                type = type,
                maskedDigits = digits,
                badge = badge(name),
                colour = colour,
                sortOrder = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1)
                .also { save(it) }
        }

    suspend fun remove(account: Account) = db.withWriteTransaction {
        if (dao.paymentsOnAccount(account.id) == 0) dao.removeAccount(account.id) else dao.save(
            account.copy(isArchived = true)
        )
    }

    // Backup

    suspend fun snapshot(calendar: CalendarRules): Snapshot = db.withWriteTransaction {
        Snapshot(
            savedAt = clock.millis(),
            weekStart = calendar.weekStart.value,
            monthStart = calendar.monthStart,
            accounts = dao.allAccounts(),
            categories = dao.allCategories(),
            merchants = dao.allMerchants(),
            aliases = dao.allAliases(),
            payments = dao.allPayments(),
            // The inbox number and the notification belong to this phone, and mean nothing on another one.
            alerts = alerts.all()
                .map { it.copy(body = null, inboxId = null, notificationKey = null) },
            apps = alerts.allApps(),
            senders = alerts.allSenders(),
        )
    }

    /** Replaces everything in one step. If any row does not fit, nothing changes. */
    suspend fun replaceAll(snapshot: Snapshot) {
        db.withWriteTransaction { replace(snapshot) }
        holdsSample.value = dao.holdsSample()
    }

    private suspend fun replace(snapshot: Snapshot) {
        alerts.clearAlerts()
        dao.clearPayments()
        dao.clearAliases()
        dao.clearMerchants()
        dao.clearCategories()
        dao.clearAccounts()
        dao.addAccounts(snapshot.accounts)
        dao.addCategories(snapshot.categories)
        dao.addMerchants(snapshot.merchants)
        dao.addAliases(snapshot.aliases)
        dao.addPayments(snapshot.payments)
        alerts.addAlerts(snapshot.alerts)
        // Older backups do not name the approved apps and senders, so the present ones stay.
        if (snapshot.apps.isNotEmpty()) {
            alerts.clearApps()
            alerts.addApps(snapshot.apps)
        }
        if (snapshot.senders.isNotEmpty()) {
            alerts.clearSenders()
            alerts.addSenders(snapshot.senders)
        }
    }

    fun close() {
        closed.value = true
        db.close()
    }
}

/** Two letters for an account's square: the first letters of two words, or the start of one. */
fun badge(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return (if (words.size > 1) words.take(2).map { it.first() }.joinToString("") else name.trim()
        .take(2)).uppercase(Locale.ROOT)
}
