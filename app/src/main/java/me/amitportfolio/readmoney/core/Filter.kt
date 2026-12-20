package me.amitportfolio.readmoney.core

import java.time.LocalDate

enum class Direction(val label: String) { ALL("All"), OUT("Money out"), IN("Money in") }

/** What the Transactions screen is showing. Empty sets mean no limit. */
data class Filter(
    val direction: Direction = Direction.ALL,
    val categories: Set<String> = emptySet(),
    val accounts: Set<String> = emptySet(),
    val apps: Set<PaidWith> = emptySet(),
    val dates: Period? = null,
    val text: String = "",
) {
    /** True when something besides the direction limits the list. */
    val isNarrowed: Boolean get() = categories.isNotEmpty() || accounts.isNotEmpty() || apps.isNotEmpty() || dates != null
    val from: LocalDate get() = dates?.from ?: LocalDate.of(1, 1, 1)
    val to: LocalDate get() = dates?.to ?: LocalDate.of(9999, 12, 31)
}
