package me.amitportfolio.readmoney.core

import java.time.Instant
import java.time.LocalDate

// These names are stored in the database and in backups. Add new ones, but never rename them.

enum class PaymentType { EXPENSE, INCOME, TRANSFER, REFUND }

enum class PaymentStatus { CONFIRMED, NEEDS_REVIEW, HELD }

enum class PaymentMethod { UPI, CARD, BANK_TRANSFER, ATM, WALLET, CASH, OTHER, UNKNOWN }

/** The app a payment was made with. A bank and an app are two different things about one payment. */
enum class PaidWith(val label: String, val badge: String) {
    GOOGLE_PAY("Google Pay", "GP"),
    PAYTM("Paytm", "PT"),
    SAMSUNG_PAY("Samsung Pay", "SP"),
    NO_APP("Without an app", "–"),
    UNKNOWN("App not known", "?"),
}

enum class AccountType(val label: String) {
    BANK("Bank account"),
    CREDIT_CARD("Credit card"),
    WALLET("Wallet"),
    CASH("Cash"),
}

enum class CategoryKind { EXPENSE, INCOME }

enum class Origin { CAPTURED, TYPED }

/** DAY means the alert only says which day. */
enum class TimeSource { TEXT, ALERT, TYPED, DAY }

/** One payment with the names it is shown with. Lists and reports both read this. */
data class PaymentLine(
    val id: String,
    val type: PaymentType,
    /** Whole paise, always above zero. The type gives the direction. */
    val amountMinor: Long,
    val occurredAt: Instant,
    /** The calendar day it was recorded on. Travelling later does not move it. */
    val localDate: LocalDate,
    val merchantId: String?,
    val merchantName: String?,
    val categoryId: String?,
    val categoryName: String?,
    val categoryIcon: String?,
    val accountId: String?,
    val accountName: String?,
    val counterAccountId: String?,
    val counterAccountName: String?,
    val paidWith: PaidWith,
    val paymentMethod: PaymentMethod,
    val status: PaymentStatus,
    val note: String?,
    /** Anything but INR is on hold until you enter its rupee amount. */
    val currencyCode: String = "INR",
    val origin: Origin = Origin.TYPED,
)
