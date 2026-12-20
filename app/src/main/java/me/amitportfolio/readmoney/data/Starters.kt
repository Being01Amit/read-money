package me.amitportfolio.readmoney.data

import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CategoryKind

const val UNCATEGORISED = "uncategorised"
const val CASH = "cash"
const val CASH_BADGE = "₹"

/** What a new app starts with. Every one can be renamed or hidden, except Uncategorised. */
object Starters {
    val accounts = listOf(
        Account(
            "kotak-bank",
            "Kotak Bank",
            type = AccountType.BANK,
            badge = "KB",
            colour = 0,
            sortOrder = 0
        ),
        Account(
            "hdfc-bank",
            "HDFC Bank",
            type = AccountType.BANK,
            badge = "HD",
            colour = 1,
            sortOrder = 1
        ),
        Account(
            "kotak-card",
            "Kotak RuPay card",
            shortName = "Kotak card",
            type = AccountType.CREDIT_CARD,
            badge = "KR",
            colour = 2,
            sortOrder = 2
        ),
        Account(
            "iob",
            "Indian Overseas Bank",
            type = AccountType.BANK,
            badge = "IO",
            colour = 3,
            sortOrder = 3
        ),
        Account(
            CASH,
            "Cash",
            type = AccountType.CASH,
            badge = CASH_BADGE,
            colour = 4,
            sortOrder = 4
        ),
    )

    val categories = listOf(
        "food" to "Food and drink",
        "groceries" to "Groceries",
        "travel" to "Travel",
        "bills" to "Bills",
        "shopping" to "Shopping",
        "health" to "Health",
        "entertainment" to "Entertainment",
        "house" to "Home",
    ).mapIndexed { i, (icon, name) ->
        Category(
            icon,
            name,
            CategoryKind.EXPENSE,
            icon,
            sortOrder = i
        )
    } + listOf(
        Category(
            UNCATEGORISED,
            "Uncategorised",
            CategoryKind.EXPENSE,
            UNCATEGORISED,
            isSystem = true,
            sortOrder = 1000
        ),
        Category("salary", "Salary", CategoryKind.INCOME, "salary", sortOrder = 0),
        Category(
            "other-income",
            "Other income",
            CategoryKind.INCOME,
            "income",
            isSystem = true,
            sortOrder = 1000
        ),
    )
}
