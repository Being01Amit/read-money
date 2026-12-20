package me.amitportfolio.readmoney.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.Ignored
import me.amitportfolio.readmoney.core.PaymentLine

private const val WAITING =
    "FROM payment WHERE deletedAt IS NULL AND status IN ('NEEDS_REVIEW', 'HELD')"

/** Alerts, and the apps and senders they may come from. */
@Dao
interface AlertDao {
    // Apps and senders

    @Query("SELECT * FROM alert_app")
    fun apps(): Flow<List<AlertApp>>
    @Query("SELECT * FROM alert_app")
    suspend fun allApps(): List<AlertApp>
    @Query("SELECT * FROM alert_app WHERE packageName = :packageName")
    suspend fun app(packageName: String): AlertApp?
    @Upsert
    suspend fun save(app: AlertApp)
    @Insert
    suspend fun addApps(rows: List<AlertApp>)

    @Query("SELECT * FROM alert_sender ORDER BY name")
    fun senders(): Flow<List<AlertSender>>
    @Query("SELECT * FROM alert_sender")
    suspend fun allSenders(): List<AlertSender>
    @Query("SELECT * FROM alert_sender WHERE channel = :channel AND senderKey = :key")
    suspend fun sender(channel: Channel, key: String): AlertSender?
    @Upsert
    suspend fun save(sender: AlertSender)
    @Insert
    suspend fun addSenders(rows: List<AlertSender>)

    // Alerts
    @Insert
    suspend fun add(alert: CapturedAlert)
    @Insert
    suspend fun addAlerts(rows: List<CapturedAlert>)
    @Upsert
    suspend fun save(alert: CapturedAlert)
    @Query("SELECT * FROM captured_alert")
    suspend fun all(): List<CapturedAlert>
    @Query("SELECT * FROM captured_alert WHERE id = :id")
    suspend fun byId(id: String): CapturedAlert?
    @Query("SELECT * FROM captured_alert WHERE fingerprint = :fingerprint")
    suspend fun byFingerprint(fingerprint: String): CapturedAlert?
    @Query("SELECT * FROM captured_alert WHERE inboxId = :id")
    suspend fun byInboxId(id: Long): CapturedAlert?
    @Query("SELECT * FROM captured_alert WHERE channel = :channel AND textHash = :textHash")
    suspend fun alike(channel: Channel, textHash: String): List<CapturedAlert>

    @Query("SELECT * FROM captured_alert WHERE body IS NOT NULL AND (outcome = 'NEW' OR (outcome = 'NEEDS_INPUT' AND readerVersion < :version)) ORDER BY postedAt")
    suspend fun unresolved(version: Int): List<CapturedAlert>

    @Query("UPDATE captured_alert SET body = NULL WHERE receivedAt < :before AND body IS NOT NULL")
    suspend fun clearText(before: Long)
    @Query("SELECT COUNT(*) FROM captured_alert WHERE outcome = :outcome AND receivedAt >= :since")
    fun countSince(outcome: AlertOutcome, since: Long): Flow<Int>
    @Query("SELECT MAX(lastAlertAt) FROM alert_app")
    fun lastAlertAt(): Flow<Long?>
    @Query("SELECT DISTINCT channel FROM captured_alert WHERE paymentId = :paymentId")
    suspend fun channelsOf(paymentId: String): List<Channel>
    @Query("SELECT * FROM captured_alert WHERE paymentId = :paymentId ORDER BY postedAt")
    suspend fun ofPaymentNow(paymentId: String): List<CapturedAlert>
    @Query("SELECT * FROM captured_alert WHERE paymentId = :paymentId ORDER BY postedAt")
    fun ofPayment(paymentId: String): Flow<List<CapturedAlert>>
    @Query("UPDATE captured_alert SET paymentId = :to, outcome = 'LINKED' WHERE paymentId = :from")
    suspend fun relink(from: String, to: String)
    @Query("UPDATE captured_alert SET outcome = :outcome, ignoreReason = :reason WHERE paymentId = :paymentId")
    suspend fun mark(paymentId: String, outcome: AlertOutcome, reason: Ignored?)

    // The payments behind them

    /** Payments an alert could describe, deleted ones too. */
    @Query(
        """SELECT * FROM payment WHERE (:reference <> '' AND referenceNumber = :reference)
            OR (((amountMinor = :amount AND currencyCode = :currency) OR (originalAmountMinor = :amount AND originalCurrencyCode = :currency)) AND localDate BETWEEN :from AND :to)
            ORDER BY occurredAt DESC""",
    )
    suspend fun similar(
        amount: Long,
        currency: String,
        reference: String,
        from: String,
        to: String
    ): List<Payment>

    @Query("$LINE AND p.id = :id")
    suspend fun lineNow(id: String): PaymentLine?
    @Query("DELETE FROM payment WHERE id = :id")
    suspend fun remove(id: String)
    @Upsert
    suspend fun save(alias: MerchantAlias)

    @Query("SELECT * $WAITING ORDER BY status = 'HELD', occurredAt, id")
    fun waitingPayments(): Flow<List<Payment>>
    @Query("SELECT * FROM captured_alert WHERE outcome = 'NEEDS_INPUT' ORDER BY postedAt")
    fun waitingAlerts(): Flow<List<CapturedAlert>>
    @Query("SELECT (SELECT COUNT(*) $WAITING) + (SELECT COUNT(*) FROM captured_alert WHERE outcome = 'NEEDS_INPUT')")
    fun reviewCount(): Flow<Int>

    /** Emits again when a name shown in the review list could have changed. */
    @Query("SELECT (SELECT COUNT(*) FROM merchant) + (SELECT COUNT(*) FROM account) + (SELECT COUNT(*) FROM category) + (SELECT COUNT(*) FROM captured_alert)")
    fun changes(): Flow<Int>

    @Query("DELETE FROM captured_alert")
    suspend fun clearAlerts()
    @Query("DELETE FROM alert_app")
    suspend fun clearApps()
    @Query("DELETE FROM alert_sender")
    suspend fun clearSenders()
}