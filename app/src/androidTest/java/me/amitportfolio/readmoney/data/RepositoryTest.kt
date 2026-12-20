package me.amitportfolio.readmoney.data

import android.content.Context
import androidx.paging.testing.asSnapshot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.amitportfolio.readmoney.SampleData
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CalendarRules
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.core.Direction
import me.amitportfolio.readmoney.core.Filter
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.Period
import me.amitportfolio.readmoney.core.PeriodKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "repository-test.db"
    private lateinit var repository: Repository
    private val sample by lazy { SampleData.snapshot(context) }
    private val december = Period(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15))

    @Before fun open() = runBlocking {
        context.deleteDatabase(name)
        repository = Repository(ReadMoneyDatabase.open(context, ByteArray(32) { 1 }, name), SampleData.clock)
        repository.prepare()
        repository.replaceAll(sample)
    }

    @After fun close() {
        repository.close()
        context.deleteDatabase(name)
    }

    private fun list(filter: Filter) = runBlocking { repository.matching(filter).asSnapshot { scrollTo(1000) } }
    private fun total(filter: Filter) = runBlocking { repository.buckets(filter).first().values }

    @Test fun theMonthReportFromTheDatabaseMatchesTheLedger() = runBlocking {
        val report = repository.report(CalendarRules().range(PeriodKind.MONTH, repository.today, repository.today)).first()
        assertEquals(3_038_000L, report.spent)
        assertEquals(6_277_000L, report.received)
        assertEquals(2_969_200L, report.previousSpent)
        assertEquals(43, report.payments)
        assertEquals("Kotak card", report.accounts.first { it.id == "kotak-card" }.name)
    }

    @Test fun everyFilterAgreesWithItsTotalsAndCounts() = runBlocking {
        val hdfc = Filter(Direction.OUT, accounts = setOf("hdfc-bank"), dates = december)
        assertEquals(6, list(hdfc).size)
        assertEquals(1_843_400L, total(hdfc).sumOf { it.spent })
        assertEquals(6, total(hdfc).sumOf { it.count })
        val google = Filter(Direction.OUT, apps = setOf(PaidWith.GOOGLE_PAY), dates = december)
        // One more than the 19 counted payments: the one on hold is listed, but adds nothing.
        assertEquals(20, list(google).size)
        assertEquals(593_300L, total(google).sumOf { it.spent })
        val counts = repository.categoryCounts(Filter(Direction.OUT, dates = december)).first()
        assertEquals(6, counts["groceries"])
        assertEquals(list(Filter(Direction.OUT, categories = setOf("groceries"), dates = december)).size, counts["groceries"])
        for ((id, count) in repository.accountCounts(Filter()).first()) if (id != null) assertEquals(id, list(Filter(accounts = setOf(id))).size, count)
        val both = Filter(accounts = setOf(CASH, "hdfc-bank"))
        assertEquals("A move between two chosen accounts is listed once", list(both).size, repository.count(both).first())
        assertEquals(0, list(Filter(categories = setOf("groceries"), apps = setOf(PaidWith.SAMSUNG_PAY))).size)
    }

    @Test fun moneyInHoldsIncomeAndRefunds() {
        val types = list(Filter(Direction.IN)).map { it.type }.toSet()
        assertEquals(setOf(PaymentType.INCOME, PaymentType.REFUND), types)
    }

    @Test fun aMoveIsFoundUnderBothAccounts() {
        for (account in listOf("kotak-bank", "kotak-card")) {
            assertTrue(list(Filter(accounts = setOf(account))).any { it.merchantName == "Kotak card bill" })
        }
    }

    @Test fun searchFindsShopsNotesAndAmounts() {
        assertEquals(10, list(Filter(text = "green leaf")).size)
        assertTrue(list(Filter(text = "rent")).all { it.note == "Rent" })
        assertEquals(setOf("Highway Fuels"), list(Filter(text = "₹1,650")).map { it.merchantName }.toSet())
        assertEquals(0, list(Filter(text = "%")).size)
        assertEquals(0, list(Filter(text = "_")).size)
        val months = runBlocking { repository.buckets(Filter(text = "green leaf"), monthly = true).first() }
        assertEquals(367_300L, months.getValue("2026-12").spent)
        assertEquals(703_500L, months.getValue("2026-11").spent)
    }

    @Test fun theListIsNewestFirstAndLeavesOutNothing() {
        val all = list(Filter())
        assertEquals(124, all.size)
        assertEquals(all.sortedByDescending { it.occurredAt }.map { it.occurredAt }, all.map { it.occurredAt })
    }

    @Test fun addEditDeleteAndUndo() = runBlocking {
        val draft = Draft(amountMinor = 6_000, accountId = CASH, paidWith = PaidWith.PAYTM, shop = "  Corner   tea stall ", occurredAt = repository.clock.instant())
        val id = repository.save(draft)
        val line = repository.line(id).first()!!
        assertEquals("Corner Tea Stall", line.merchantName)
        assertEquals("Uncategorised", line.categoryName)
        assertEquals("Cash is never paid with an app", PaidWith.NO_APP, line.paidWith)
        repository.save(repository.draft(id)!!.copy(amountMinor = 7_000, categoryId = "food"), id)
        assertEquals(7_000L, repository.line(id).first()!!.amountMinor)
        repository.delete(id)
        assertNull(repository.line(id).first())
        repository.undoDelete(id)
        assertEquals(7_000L, repository.line(id).first()!!.amountMinor)
    }

    @Test fun aMoveHasNoCategoryAndChecksOff() = runBlocking {
        val waiting = list(Filter()).first { it.status == PaymentStatus.NEEDS_REVIEW }
        repository.save(repository.draft(waiting.id)!!.copy(type = PaymentType.TRANSFER, counterAccountId = CASH), waiting.id)
        val line = repository.line(waiting.id).first()!!
        assertNull(line.categoryId)
        assertEquals("Cash", line.counterAccountName)
        assertEquals(PaymentStatus.CONFIRMED, line.status)
    }

    @Test fun editingDoesNotMoveAPaymentToAnotherDay() = runBlocking {
        val line = list(Filter()).first()
        repository.save(repository.draft(line.id)!!.copy(note = "changed"), line.id)
        assertEquals(line.localDate, repository.line(line.id).first()!!.localDate)
    }

    @Test fun namesAreNotUsedTwice() = runBlocking {
        assertThrows(NameTaken::class.java) { runBlocking { repository.newCategory(" groceries ", "pets", CategoryKind.EXPENSE) } }
        assertThrows(NameTaken::class.java) { runBlocking { repository.newAccount("CASH", AccountType.CASH, null) } }
        assertEquals("pets", repository.newCategory("Pets", "pets", CategoryKind.EXPENSE).icon)
    }

    @Test fun removingHidesWhatIsUsedAndDeletesWhatIsNot() = runBlocking {
        val unused = repository.newCategory("Pets", "pets", CategoryKind.EXPENSE)
        repository.remove(unused)
        repository.remove(repository.categories().first().first { it.id == "groceries" })
        repository.remove(repository.accounts().first().first { it.id == "iob" })
        val categories = repository.categories().first()
        assertTrue(categories.none { it.id == unused.id })
        assertTrue(categories.first { it.id == "groceries" }.isArchived)
        assertTrue(repository.accounts().first().first { it.id == "iob" }.isArchived)
        assertEquals(124, list(Filter()).size)
    }

    @Test fun backUpEraseAndRestoreGivesBackEveryRow() = runBlocking {
        val id = repository.save(Draft(amountMinor = 1, shop = "चाय", note = "₹ – ×", occurredAt = repository.clock.instant()))
        repository.delete(id)
        val before = repository.snapshot(CalendarRules())
        val file = Backup.seal(before, "long enough password".toCharArray(), rounds = 1_000)
        repository.replaceAll(before.copy(accounts = emptyList(), categories = emptyList(), merchants = emptyList(), aliases = emptyList(), payments = emptyList()))
        assertEquals(0, repository.paymentCount().first())
        repository.replaceAll(Backup.open(file, "long enough password".toCharArray()))
        val after = repository.snapshot(CalendarRules())
        fun rows(s: Snapshot) = listOf(s.accounts.toSet(), s.categories.toSet(), s.merchants.toSet(), s.aliases.toSet(), s.payments.toSet())
        assertEquals(rows(before), rows(after))
    }

    @Test fun aRestoreThatDoesNotFitChangesNothing() = runBlocking {
        val before = repository.snapshot(CalendarRules())
        assertThrows(Exception::class.java) { runBlocking { repository.replaceAll(before.copy(categories = emptyList())) } }
        assertEquals(before.payments.toSet(), repository.snapshot(CalendarRules()).payments.toSet())
        assertEquals(before.categories.toSet(), repository.snapshot(CalendarRules()).categories.toSet())
    }

    @Test fun twentyThousandPaymentsStayQuick() = runBlocking<Unit> {
        // About 27 a day for two years, in the shape of the sample ledger.
        val start = LocalDate.of(2025, 1, 1)
        val many = List(20_000) { i ->
            val p = sample.payments[i % sample.payments.size]
            val day = start.plusDays((i * 714L) / 20_000)
            p.copy(id = "P$i", possibleDuplicateOfId = null, localDate = day.toString(), occurredAt = day.atTime(9, 0).atZone(repository.clock.zone).toInstant().toEpochMilli() + i % 600 * 60_000L)
        }
        repository.replaceAll(sample.copy(payments = many))
        suspend fun time(what: String, most: Long, job: suspend () -> Unit) {
            job()
            val ms = (1..3).map { kotlin.system.measureTimeMillis { job() } }.sorted()[1]
            android.util.Log.i("RMSPEED", "$what: $ms ms")
            assertTrue("$what took $ms ms", ms <= most)
        }
        val range = CalendarRules().range(PeriodKind.MONTH, repository.today, repository.today)
        time("Month report", 500) { assertTrue(repository.report(range).first().payments > 300) }
        time("Totals of the whole list", 500) { assertEquals(20_000, repository.buckets(Filter()).first().values.sumOf { it.count }) }
        time("First page of the list", 500) { assertTrue(repository.matching(Filter()).asSnapshot().isNotEmpty()) }
        time("Search", 500) { assertTrue(repository.buckets(Filter(text = "green leaf"), monthly = true).first().isNotEmpty()) }
        time("Recent payments", 100) { assertEquals(12, repository.recent(12).first().size) }
        val snapshot = repository.snapshot(CalendarRules())
        val password = "long enough password".toCharArray()
        // No target is set for backups. This only catches one becoming many times slower.
        time("Backup, without the slow key", 6_000) { assertEquals(20_000, Backup.open(Backup.seal(snapshot, password, rounds = 1), password).payments.size) }
        // Slow on purpose, to resist guessing. It depends only on the phone, so it is noted and not judged.
        val key = kotlin.system.measureTimeMillis { Backup.seal(snapshot.copy(payments = emptyList()), password) }
        android.util.Log.i("RMSPEED", "Working out the key from the password: $key ms")
    }
}
