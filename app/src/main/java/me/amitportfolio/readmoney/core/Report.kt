package me.amitportfolio.readmoney.core

import java.time.LocalDate

/** One category, account or app within a report. Amounts are whole paise. */
data class Group(
    val id: String?,
    val name: String,
    val icon: String?,
    val app: PaidWith?,
    /** Payments you made. Refunds and money received are not payments. */
    val payments: Int,
    /** Expenses minus refunds. */
    val spent: Long,
    val received: Long,
    val refunds: Long,
    /** The middle payment size, so one large payment does not distort it. */
    val usual: Long,
    /** Percent of all spending. Shares always add up to 100. */
    val share: Int,
    /** Spending in the period it is compared with. */
    val previous: Long,
)

/** [payments] counts as reports do. [listed] is how many a list of that day shows, with moves and held ones. */
data class DayFigure(
    val date: LocalDate,
    val spent: Long,
    val received: Long,
    val payments: Int = 0,
    val listed: Int = 0
)

data class Report(
    val range: ReportRange,
    val spent: Long,
    val received: Long,
    val previousSpent: Long,
    val previousReceived: Long,
    /** False when nothing at all was recorded in the earlier period, so there is nothing to compare with. */
    val hasPrevious: Boolean,
    val payments: Int,
    val unreviewed: Int,
    val unreviewedSpent: Long,
    val categories: List<Group>,
    val accounts: List<Group>,
    val apps: List<Group>,
    val days: List<DayFigure>,
    val previousDays: List<DayFigure>,
    val largest: List<PaymentLine>,
    val appUse: Map<Pair<PaidWith, String?>, Int>,
    /** Moves between your own accounts. Shown as a note, never counted. */
    val moves: Int,
    val moved: Long,
) {
    val net: Long get() = received - spent
    val change: Long get() = spent - previousSpent
    val isEmpty: Boolean get() = payments == 0 && spent == 0L && received == 0L
}

/** What a payment adds to spending. Transfers and held payments add nothing. */
val PaymentLine.spending: Long
    get() = when {
        status == PaymentStatus.HELD -> 0
        type == PaymentType.EXPENSE -> amountMinor
        type == PaymentType.REFUND -> -amountMinor
        else -> 0
    }

val PaymentLine.income: Long
    get() = if (status != PaymentStatus.HELD && type == PaymentType.INCOME) amountMinor else 0

/** Works out one report. [lines] may hold other days too; only the ones in [range] are used. */
fun report(lines: List<PaymentLine>, range: ReportRange): Report {
    val known = lines.filter { it.status != PaymentStatus.HELD }
    val now = known.filter { it.localDate in range.shown }
    val before = known.filter { it.localDate in range.compare }
    val counted = now.filter { it.type != PaymentType.TRANSFER }
    val expenses = counted.filter { it.type == PaymentType.EXPENSE }
    val moves = now.filter { it.type == PaymentType.TRANSFER }
    val unreviewed = counted.filter { it.status == PaymentStatus.NEEDS_REVIEW }
    val beforeCounted = before.filter { it.type != PaymentType.TRANSFER }
    val spendingOnly =
        { line: PaymentLine -> line.type == PaymentType.EXPENSE || line.type == PaymentType.REFUND }

    return Report(
        range = range,
        spent = counted.sumOf { it.spending },
        received = counted.sumOf { it.income },
        previousSpent = beforeCounted.sumOf { it.spending },
        previousReceived = beforeCounted.sumOf { it.income },
        hasPrevious = beforeCounted.isNotEmpty(),
        payments = expenses.size,
        unreviewed = unreviewed.size,
        unreviewedSpent = unreviewed.sumOf { it.spending },
        categories = groups(
            counted.filter(spendingOnly),
            beforeCounted.filter(spendingOnly),
            { it.categoryId }) { line ->
            Triple(line.categoryName ?: "Uncategorised", line.categoryIcon, null)
        },
        accounts = groups(counted, beforeCounted, { it.accountId }) {
            Triple(
                it.accountName ?: "Account not known", null, null
            )
        },
        apps = groups(counted, beforeCounted, { it.paidWith.name }) {
            Triple(
                it.paidWith.label,
                null,
                it.paidWith
            )
        },
        days = dayFigures(lines, range.shown),
        previousDays = dayFigures(lines, range.compare),
        largest = expenses.sortedWith(compareByDescending<PaymentLine> { it.amountMinor }.thenByDescending { it.occurredAt })
            .take(5),
        appUse = expenses.groupingBy { it.paidWith to it.accountId }.eachCount(),
        moves = moves.size,
        moved = moves.sumOf { it.amountMinor },
    )
}

/** Totals for every day of [period], including days without payments. */
fun dayFigures(lines: List<PaymentLine>, period: Period): List<DayFigure> {
    val byDay = lines.groupBy { it.localDate }
    return period.dates().map { day ->
        val list = byDay[day].orEmpty()
        DayFigure(
            day,
            list.sumOf { it.spending },
            list.sumOf { it.income },
            list.count { it.type == PaymentType.EXPENSE && it.status != PaymentStatus.HELD },
            list.size
        )
    }
}

/** Groups by any key, most money first. A group that only existed before is kept, so a drop to zero shows. */
private fun groups(
    now: List<PaymentLine>,
    before: List<PaymentLine>,
    key: (PaymentLine) -> String?,
    describe: (PaymentLine) -> Triple<String, String?, PaidWith?>,
): List<Group> {
    val current = now.groupBy(key)
    val earlier = before.groupBy(key)
    val all = (current.keys + earlier.keys).map { id ->
        val list = current[id].orEmpty()
        val expenses = list.filter { it.type == PaymentType.EXPENSE }
        val (name, icon, app) = describe((list.ifEmpty { earlier.getValue(id) }).first())
        Group(
            id = id, name = name, icon = icon, app = app,
            payments = expenses.size,
            spent = list.sumOf { it.spending },
            received = list.sumOf { it.income },
            refunds = list.filter { it.type == PaymentType.REFUND }.sumOf { it.amountMinor },
            usual = median(expenses.map { it.amountMinor }),
            share = 0,
            previous = earlier[id].orEmpty().sumOf { it.spending },
        )
    }.sortedWith(compareByDescending<Group> { it.spent }.thenByDescending { it.payments }
        .thenBy { it.name })
    return all.zip(shares(all.map { it.spent })) { group, share -> group.copy(share = share) }
}

/** Whole percentages that add up to 100: round down, then give the rest to the largest fractions. */
internal fun shares(amounts: List<Long>): List<Int> {
    val total = amounts.sum()
    if (total <= 0) return amounts.map { 0 }
    val floors = amounts.map { Math.floorDiv(it * 100, total) }
    val extra = (100 - floors.sum()).toInt()
    val raised =
        amounts.indices.sortedByDescending { Math.floorMod(amounts[it] * 100, total) }.take(extra)
            .toSet()
    return floors.mapIndexed { i, share -> (share + if (i in raised) 1 else 0).toInt() }
}

internal fun median(amounts: List<Long>): Long {
    if (amounts.isEmpty()) return 0
    val sorted = amounts.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}
