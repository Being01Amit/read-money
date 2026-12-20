package me.amitportfolio.readmoney.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import kotlinx.serialization.Serializable
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.Confidence
import me.amitportfolio.readmoney.core.Ignored
import me.amitportfolio.readmoney.core.Origin
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentMethod
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.TimeSource

// The same classes are written to backups.  A new field needs a default value, so older backups still open.

/** A bank account, card, wallet or cash. Balances are not stored: they would look exact and be wrong. */
@Serializable
@Entity(tableName = "account", indices = [Index("name", unique = true)])
data class Account(
    @PrimaryKey val id: String,
    val name: String,
    /** Used where space is tight, such as "Kotak card". */
    val shortName: String? = null,
    val type: AccountType,
    /** Last digits only. The full number is never stored. */
    val maskedDigits: String? = null,
    /** Two letters shown in its square. */
    val badge: String,
    /** Place in the fixed colour order, so an account keeps its colour in every chart. */
    val colour: Int,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(tableName = "category", indices = [Index("name", "kind", unique = true)])
data class Category(
    @PrimaryKey val id: String,
    val name: String,
    val kind: CategoryKind,
    val icon: String,
    /** Uncategorised cannot be removed. */
    val isSystem: Boolean = false,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)

/** A shop or person. */
@Serializable
@Entity(
    tableName = "merchant",
    foreignKeys = [ForeignKey(Category::class, ["id"], ["defaultCategoryId"], ForeignKey.SET_NULL)],
    indices = [Index("defaultCategoryId")],
)
data class Merchant(
    @PrimaryKey val id: String,
    val displayName: String,
    val defaultCategoryId: String? = null,
)

/** Several spellings can belong to one shop. */
@Serializable
@Entity(
    tableName = "merchant_alias",
    foreignKeys = [ForeignKey(Merchant::class, ["id"], ["merchantId"], ForeignKey.CASCADE)],
    indices = [Index("merchantId")],
)
data class MerchantAlias(
    /** The tidied form: lower case, single spaces. */
    @PrimaryKey val aliasText: String,
    val merchantId: String,
)

@Serializable
@Entity(
    tableName = "payment",
    foreignKeys = [
        ForeignKey(Account::class, ["id"], ["accountId"], ForeignKey.RESTRICT),
        ForeignKey(Account::class, ["id"], ["counterAccountId"], ForeignKey.RESTRICT),
        ForeignKey(Category::class, ["id"], ["categoryId"], ForeignKey.RESTRICT),
        ForeignKey(Merchant::class, ["id"], ["merchantId"], ForeignKey.RESTRICT),
        ForeignKey(
            Payment::class,
            ["id"],
            ["relatedPaymentId"],
            ForeignKey.SET_NULL,
            deferred = true
        ),
        ForeignKey(
            Payment::class,
            ["id"],
            ["possibleDuplicateOfId"],
            ForeignKey.SET_NULL,
            deferred = true
        ),
    ],
    indices = [
        Index("localDate"),
        Index("categoryId", "localDate"),
        Index("accountId", "localDate"),
        Index("counterAccountId"),
        Index("merchantId", "localDate"),
        Index("referenceNumber"),
        Index("amountMinor", "occurredAt"),
        Index("status"),
        Index("relatedPaymentId"),
        Index("possibleDuplicateOfId"),
    ],
)
data class Payment(
    @PrimaryKey val id: String,
    val type: PaymentType,
    /** Whole paise, always above zero. */
    val amountMinor: Long,
    val currencyCode: String = "INR",
    val originalAmountMinor: Long? = null,
    val originalCurrencyCode: String? = null,
    /** Milliseconds since 1970. */
    val occurredAt: Long,
    /** Such as 2026-12-15. */
    val localDate: String,
    val timeSource: TimeSource = TimeSource.TYPED,
    /** Empty means the account is not known. */
    val accountId: String? = null,
    /** The other account, when money moved between your own. */
    val counterAccountId: String? = null,
    /** Empty only for moves between your own accounts. */
    val categoryId: String? = null,
    val merchantId: String? = null,
    /** Shop text exactly as an alert gave it. */
    val rawDescription: String? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.UNKNOWN,
    val paidWith: PaidWith = PaidWith.UNKNOWN,
    val referenceNumber: String? = null,
    val status: PaymentStatus = PaymentStatus.CONFIRMED,
    val reviewReason: String? = null,
    val origin: Origin = Origin.TYPED,
    /** The original payment, for a refund. */
    val relatedPaymentId: String? = null,
    val possibleDuplicateOfId: String? = null,
    val note: String? = null,
    /** Set when you edit, so a later alert never replaces your change. */
    val userEditedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    /** Set when deleted. The row stays hidden, so undo works. */
    val deletedAt: Long? = null,
)

/** An app that shows payment alerts, and whether it may be read. */
@Serializable
@Entity(tableName = "alert_app")
data class AlertApp(
    @PrimaryKey val packageName: String,
    val isEnabled: Boolean = true,
    val lastAlertAt: Long? = null,
)

enum class SenderState { APPROVED, WAITING, REFUSED }

/** A sender inside an app that also carries private messages. Only the name is kept, never a message. */
@Serializable
@Entity(tableName = "alert_sender", primaryKeys = ["channel", "senderKey"])
data class AlertSender(
    val channel: Channel,
    /** Lower case, without the operator and route letters. */
    val senderKey: String,
    val name: String,
    val state: SenderState,
    val seenAt: Long? = null,
)

// The names are stored. Add new ones, but never rename them.
enum class AlertOutcome {
    /** Saved, not read yet. Only seen again if the app stopped at that moment. */
    NEW,

    /** A payment was made from it. */
    SAVED,

    /** It describes a payment that was already there. */
    LINKED,

    /** Money moved, but the alert does not say how much. */
    NEEDS_INPUT,
    IGNORED,
    HIDDEN,
}

/** One message from an approved sender. */
@Serializable
@Entity(
    tableName = "captured_alert",
    foreignKeys = [ForeignKey(Payment::class, ["id"], ["paymentId"], ForeignKey.SET_NULL)],
    indices = [Index("fingerprint", unique = true), Index(
        "inboxId",
        unique = true
    ), Index("channel", "textHash"), Index("outcome"), Index("paymentId"), Index("receivedAt")],
)
data class CapturedAlert(
    @PrimaryKey val id: String,
    /** Made from the channel, sender, text and message time, so the same message is never saved twice. */
    val fingerprint: String,
    val channel: Channel,
    /** The app that showed it. Empty when it was read from past messages. */
    val packageName: String? = null,
    val sender: String,
    /** Android's name for the notification, used to recognise one that is shown again. */
    val notificationKey: String? = null,
    /** The message's number in the phone's SMS inbox, once it was seen there. */
    val inboxId: Long? = null,
    /** Recognises the same text in a notification and in the inbox. Empty for one-time codes, which could be guessed from it. */
    val textHash: String? = null,
    val postedAt: Long,
    val receivedAt: Long,
    /** The original text. Never kept for one-time codes, cleared after a while, and left out of backups. */
    val body: String? = null,
    val outcome: AlertOutcome = AlertOutcome.NEW,
    val ignoreReason: Ignored? = null,
    val confidence: Confidence? = null,
    val rule: String? = null,
    val readerVersion: Int = 0,
    val paymentId: String? = null,
)
