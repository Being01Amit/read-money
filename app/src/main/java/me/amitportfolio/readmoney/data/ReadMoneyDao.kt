package me.amitportfolio.readmoney.data

import androidx.paging.PagingSource
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentType
import java.time.LocalDate

internal const val JOINS = """
    FROM payment p
    LEFT JOIN merchant m ON m.id = p.merchantId
    LEFT JOIN category c ON c.id = p.categoryId
    LEFT JOIN account a ON a.id = p.accountId
    LEFT JOIN account b ON b.id = p.counterAccountId
    WHERE p.deletedAt IS NULL"""

/** A payment with the names it is shown with. Deleted payments never appear. */
internal const val LINE = """
    SELECT p.id, p.type, p.amountMinor, p.occurredAt, p.localDate,
        p.merchantId, m.displayName AS merchantName,
        p.categoryId, c.name AS categoryName, c.icon AS categoryIcon,
        p.accountId, COALESCE(a.shortName, a.name) AS accountName,
        p.counterAccountId, COALESCE(b.shortName, b.name) AS counterAccountName,
        p.paidWith, p.paymentMethod, p.status, p.note, p.currencyCode, p.origin
    $JOINS"""

/** The same conditions serve the list, its totals and the counts in the filter sheets, so they always agree. */
private const val MATCHES = """
    AND (:direction = 'ALL' OR (:direction = 'OUT' AND p.type = 'EXPENSE') OR (:direction = 'IN' AND p.type IN ('INCOME', 'REFUND')))
    AND (:anyCategory OR p.categoryId IN (:categories))
    AND (:anyAccount OR p.accountId IN (:accounts) OR p.counterAccountId IN (:accounts))
    AND (:anyApp OR (p.type <> 'TRANSFER' AND p.paidWith IN (:apps)))
    AND p.localDate BETWEEN :from AND :to
    AND (:text = '' OR m.displayName LIKE '%' || :text || '%' ESCAPE '\' OR p.note LIKE '%' || :text || '%' ESCAPE '\'
        OR (:rupees <> '' AND CAST(p.amountMinor / 100 AS TEXT) || '.' || substr('0' || (p.amountMinor % 100), -2) LIKE :rupees || '%'))"""

private const val SPENT =
    "CASE WHEN p.status = 'HELD' THEN 0 WHEN p.type = 'EXPENSE' THEN p.amountMinor WHEN p.type = 'REFUND' THEN -p.amountMinor ELSE 0 END"
private const val CAME_IN =
    "CASE WHEN p.status <> 'HELD' AND p.type IN ('INCOME', 'REFUND') THEN p.amountMinor ELSE 0 END"

/** Totals for one day, or one month in search results. */
data class Bucket(val bucket: String, val count: Int, val spent: Long, val cameIn: Long)

data class Facet(val id: String?, val count: Int)

data class LastTime(val amountMinor: Long, val localDate: LocalDate)

@Dao
interface ReadMoneyDao {

    // Payments

    @Query("$LINE AND p.localDate BETWEEN :from AND :to ORDER BY p.occurredAt DESC, p.id")
    fun linesBetween(from: LocalDate, to: LocalDate): Flow<List<PaymentLine>>

    @Query("$LINE ORDER BY p.occurredAt DESC, p.id LIMIT :count")
    fun recent(count: Int): Flow<List<PaymentLine>>

    @Query("$LINE AND p.id = :id")
    fun line(id: String): Flow<PaymentLine?>

    @Query("$LINE $MATCHES ORDER BY p.localDate DESC, p.occurredAt DESC, p.id")
    fun matching(
        direction: String,
        anyCategory: Boolean,
        categories: Collection<String>,
        anyAccount: Boolean,
        accounts: Collection<String>,
        anyApp: Boolean,
        apps: Collection<PaidWith>,
        from: LocalDate,
        to: LocalDate,
        text: String,
        rupees: String,
    ): PagingSource<Int, PaymentLine>

    @Query(
        """SELECT CASE WHEN :monthly THEN substr(p.localDate, 1, 7) ELSE p.localDate END AS bucket,
            COUNT(*) AS count, SUM($SPENT) AS spent, SUM($CAME_IN) AS cameIn $JOINS $MATCHES GROUP BY 1""",
    )
    fun buckets(
        monthly: Boolean,
        direction: String,
        anyCategory: Boolean,
        categories: Collection<String>,
        anyAccount: Boolean,
        accounts: Collection<String>,
        anyApp: Boolean,
        apps: Collection<PaidWith>,
        from: LocalDate,
        to: LocalDate,
        text: String,
        rupees: String,
    ): Flow<List<Bucket>>

    /** How many payments each choice in a filter sheet would show. [by] is category, account, movedTo or app. */
    @Query(
        """SELECT CASE :by WHEN 'category' THEN p.categoryId WHEN 'account' THEN p.accountId WHEN 'movedTo' THEN p.counterAccountId ELSE p.paidWith END AS id,
            COUNT(*) AS count $JOINS $MATCHES GROUP BY 1""",
    )
    fun facets(
        by: String,
        direction: String,
        anyCategory: Boolean,
        categories: Collection<String>,
        anyAccount: Boolean,
        accounts: Collection<String>,
        anyApp: Boolean,
        apps: Collection<PaidWith>,
        from: LocalDate,
        to: LocalDate,
        text: String,
        rupees: String,
    ): Flow<List<Facet>>

    @Query("SELECT * FROM payment WHERE id = :id")
    suspend fun payment(id: String): Payment?

    @Upsert
    suspend fun save(payment: Payment)

    @Query("UPDATE payment SET deletedAt = :at, updatedAt = :now WHERE id = :id")
    suspend fun setDeleted(id: String, at: Long?, now: Long)

    @Query("SELECT COUNT(*) FROM payment WHERE deletedAt IS NULL")
    fun paymentCount(): Flow<Int>

    /** The last earlier payment to the same shop. */
    @Query(
        """SELECT amountMinor, localDate FROM payment
            WHERE merchantId = :merchantId AND type = 'EXPENSE' AND status <> 'HELD' AND deletedAt IS NULL
            AND occurredAt < :before AND id <> :except ORDER BY occurredAt DESC LIMIT 1""",
    )
    suspend fun lastTime(merchantId: String, before: Long, except: String): LastTime?

    @Query("SELECT accountId FROM payment WHERE origin = 'TYPED' AND deletedAt IS NULL AND type = :type ORDER BY createdAt DESC LIMIT 1")
    suspend fun lastAccountUsed(type: PaymentType): String?

    @Query("SELECT paidWith FROM payment WHERE accountId = :accountId AND type = 'EXPENSE' AND deletedAt IS NULL ORDER BY createdAt DESC LIMIT 1")
    suspend fun lastAppUsed(accountId: String): PaidWith?

    // Refunds

    /** Earlier spending a refund could belong to. The same shop comes first. */
    @Query(
        """$LINE AND p.type = 'EXPENSE' AND p.currencyCode = 'INR' AND p.status <> 'HELD' AND p.amountMinor >= :amount AND p.occurredAt <= :before AND p.localDate >= :since
            ORDER BY COALESCE(p.merchantId = :merchantId, 0) DESC, p.amountMinor = :amount DESC, p.occurredAt DESC LIMIT 30""",
    )
    suspend fun refundChoices(
        amount: Long,
        before: Long,
        since: LocalDate,
        merchantId: String?
    ): List<PaymentLine>

    @Query(
        """$LINE AND p.type = 'REFUND' AND p.relatedPaymentId IS NULL AND p.amountMinor <= :amount AND p.occurredAt >= :after
            ORDER BY COALESCE(p.merchantId = :merchantId, 0) DESC, p.occurredAt LIMIT 30""",
    )
    suspend fun unlinkedRefunds(amount: Long, after: Long, merchantId: String?): List<PaymentLine>

    @Query("$LINE AND p.id = (SELECT relatedPaymentId FROM payment WHERE id = :id)")
    fun original(id: String): Flow<PaymentLine?>

    @Query("$LINE AND p.relatedPaymentId = :id AND p.type = 'REFUND' ORDER BY p.occurredAt")
    fun refundsOf(id: String): Flow<List<PaymentLine>>

    @Query("UPDATE payment SET relatedPaymentId = :original, updatedAt = :now WHERE id = :id")
    suspend fun relate(id: String, original: String?, now: Long)

    @Query("UPDATE merchant SET defaultCategoryId = :categoryId WHERE id = :id")
    suspend fun setUsualCategory(id: String, categoryId: String?)

    @Query("SELECT defaultCategoryId FROM merchant WHERE id = :id")
    suspend fun usualCategory(id: String): String?

    /** True while the made-up ledger is loaded. Its first shop has an ID that no real shop gets. */
    @Query("SELECT EXISTS(SELECT 1 FROM merchant WHERE id = 'shop-0')")
    suspend fun holdsSample(): Boolean

    // Categories, accounts and shops

    @Query("SELECT * FROM category ORDER BY sortOrder, name")
    fun categories(): Flow<List<Category>>

    @Query("SELECT categoryId AS id, COUNT(*) AS count FROM payment WHERE type = :type AND deletedAt IS NULL AND localDate >= :since GROUP BY categoryId")
    fun categoryUse(type: PaymentType, since: LocalDate): Flow<List<Facet>>

    @Query("SELECT * FROM account ORDER BY sortOrder, name")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT COUNT(*) FROM payment WHERE accountId = :id OR counterAccountId = :id")
    suspend fun paymentsOnAccount(id: String): Int

    @Query("SELECT COUNT(*) FROM payment WHERE categoryId = :id")
    suspend fun paymentsInCategory(id: String): Int

    @Upsert
    suspend fun save(account: Account)
    @Upsert
    suspend fun save(category: Category)
    @Query("DELETE FROM account WHERE id = :id")
    suspend fun removeAccount(id: String)
    @Query("DELETE FROM category WHERE id = :id AND NOT isSystem")
    suspend fun removeCategory(id: String)

    @Query("SELECT m.* FROM merchant m JOIN merchant_alias x ON x.merchantId = m.id WHERE x.aliasText = :alias")
    suspend fun merchantFor(alias: String): Merchant?

    @Query(
        """SELECT m.displayName FROM merchant m JOIN payment p ON p.merchantId = m.id
            WHERE p.deletedAt IS NULL AND m.displayName LIKE '%' || :text || '%' ESCAPE '\'
            GROUP BY m.id ORDER BY MAX(p.occurredAt) DESC LIMIT 5""",
    )
    suspend fun shopsLike(text: String): List<String>

    @Insert
    suspend fun add(merchant: Merchant)
    @Insert
    suspend fun add(alias: MerchantAlias)

    // Whole tables, for backups

    @Query("SELECT * FROM account")
    suspend fun allAccounts(): List<Account>
    @Query("SELECT * FROM category")
    suspend fun allCategories(): List<Category>
    @Query("SELECT * FROM merchant")
    suspend fun allMerchants(): List<Merchant>
    @Query("SELECT * FROM merchant_alias")
    suspend fun allAliases(): List<MerchantAlias>
    @Query("SELECT * FROM payment")
    suspend fun allPayments(): List<Payment>

    @Insert
    suspend fun addAccounts(rows: List<Account>)
    @Insert
    suspend fun addCategories(rows: List<Category>)
    @Insert
    suspend fun addMerchants(rows: List<Merchant>)
    @Insert
    suspend fun addAliases(rows: List<MerchantAlias>)
    @Insert
    suspend fun addPayments(rows: List<Payment>)

    @Query("DELETE FROM payment")
    suspend fun clearPayments()
    @Query("DELETE FROM merchant_alias")
    suspend fun clearAliases()
    @Query("DELETE FROM merchant")
    suspend fun clearMerchants()
    @Query("DELETE FROM category")
    suspend fun clearCategories()
    @Query("DELETE FROM account")
    suspend fun clearAccounts()
}
