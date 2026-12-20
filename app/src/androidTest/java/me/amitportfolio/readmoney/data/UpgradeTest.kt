package me.amitportfolio.readmoney.data

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.amitportfolio.readmoney.core.CalendarRules
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A database made by version 1 of the app keeps everything when a newer version opens it. */
@RunWith(AndroidJUnit4::class)
class UpgradeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val name = "upgrade-test.db"
    private val key = ByteArray(32) { 3 }

    init {
        System.loadLibrary("sqlcipher")
    }

    @get:Rule val helper = MigrationTestHelper(
        instrumentation, context.getDatabasePath(name),
        SQLCipherDriver(key.joinToString("", "x'", "'") { "%02x".format(it) }.toByteArray(), null, { _, _ -> }), ReadMoneyDatabase::class,
    )

    @Before @After fun clean() {
        context.deleteDatabase(name)
    }

    private fun makeVersion1() = runBlocking {
        helper.createDatabase(1).run {
            execSQL("INSERT INTO account(id, name, type, badge, colour, isArchived, sortOrder) VALUES('hdfc-bank', 'My own name', 'BANK', 'HD', 1, 0, 0)")
            execSQL("INSERT INTO category(id, name, kind, icon, isSystem, isArchived, sortOrder) VALUES('food', 'Food and drink', 'EXPENSE', 'food', 0, 0, 0)")
            execSQL("INSERT INTO merchant(id, displayName) VALUES('m', 'Corner Tea Stall')")
            execSQL("INSERT INTO merchant_alias(aliasText, merchantId) VALUES('corner tea stall', 'm')")
            for ((id, deleted) in listOf("p1" to "NULL", "p2" to "5")) {
                execSQL(
                    "INSERT INTO payment(id, type, amountMinor, currencyCode, occurredAt, localDate, timeSource, accountId, categoryId, merchantId, paymentMethod, paidWith, status, origin, note, createdAt, updatedAt, deletedAt) " +
                        "VALUES('$id', 'EXPENSE', 6000, 'INR', 1, '2026-12-15', 'TYPED', 'hdfc-bank', 'food', 'm', 'UPI', 'PAYTM', 'CONFIRMED', 'TYPED', 'two teas', 1, 1, $deleted)",
                )
            }
            close()
        }
    }

    @Test fun theTablesAreAsTheNewVersionExpects() {
        makeVersion1()
        runBlocking { helper.runMigrationsAndValidate(2).close() }
    }

    @Test fun everythingFromVersion1IsStillThere() = runBlocking {
        makeVersion1()
        val repository = Repository(ReadMoneyDatabase.open(context, key, name), Clock.systemDefaultZone())
        repository.prepare()
        val all = repository.snapshot(CalendarRules())
        assertEquals(listOf("p1", "p2"), all.payments.map { it.id }.sorted())
        val payment = all.payments.first { it.id == "p1" }
        assertEquals(6_000L, payment.amountMinor)
        assertEquals("two teas", payment.note)
        assertEquals(5L, all.payments.first { it.id == "p2" }.deletedAt)
        assertEquals("My own name", all.accounts.single().name)
        assertEquals("Corner Tea Stall", repository.line("p1").first()!!.merchantName)
        assertTrue("The banks' names are ready to use", all.senders.any { it.senderKey == "hdfcbk" && it.state == SenderState.APPROVED })
        repository.close()
    }
}
