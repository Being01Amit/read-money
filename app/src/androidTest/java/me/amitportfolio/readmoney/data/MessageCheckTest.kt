package me.amitportfolio.readmoney.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.amitportfolio.readmoney.alerts.BankTexts
import me.amitportfolio.readmoney.alerts.MessageCheck
import me.amitportfolio.readmoney.alerts.MessageCheckWorker
import me.amitportfolio.readmoney.core.Channel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The check for payments that did not record themselves. All texts are made up. */
@RunWith(AndroidJUnit4::class)
class MessageCheckTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "check-test.db"
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 15, 12, 0).atZone(zone).toInstant()
    private val file = File(context.cacheDir, "check-${UUID.randomUUID()}.preferences_pb")
    private val scope = CoroutineScope(Job() + Dispatchers.IO)
    private val settings = Settings(PreferenceDataStoreFactory.create(scope = scope) { file })
    private lateinit var repository: Repository

    private val inbox = mutableListOf<Incoming>()
    private val askedSince = mutableListOf<Long>()
    private var allowed = true
    private var listening = false
    private var elapsed = 100_000L
    private val texts = object : BankTexts {
        override val isAllowed get() = allowed
        override suspend fun read(since: Long, senders: Set<String>): List<Incoming> {
            askedSince += since
            return inbox.toList()
        }
    }
    private val check = MessageCheck(texts, { listening }, {}, { elapsed }, { now })

    @Before fun open() = runBlocking {
        context.deleteDatabase(name)
        repository = Repository(ReadMoneyDatabase.open(context, ByteArray(32) { 1 }, name), Clock.fixed(now, zone))
        repository.prepare()
    }

    @After fun close() {
        repository.close()
        context.deleteDatabase(name)
        scope.cancel()
        file.delete()
    }

    private fun hdfc(ref: String = "634912345678") = "Sent Rs.40.00\nFrom HDFC Bank A/C *1234\nTo TEA SHOP\nOn 15/12/26\nRef $ref"
    private fun text(id: Long, body: String = hdfc(), sender: String = "AD-HDFCBK-T") = Incoming(Channel.SMS, null, sender, body, null, now.toEpochMilli(), now.toEpochMilli(), inboxId = id)
    private fun run(always: Boolean = true) = runBlocking { check.run(repository, settings, always) }
    private fun payments() = runBlocking { repository.linesBetween(LocalDate.of(2020, 1, 1), LocalDate.of(2030, 1, 1)).first() }

    @Test fun aMissedTextIsAddedOnce() = runBlocking {
        inbox += text(1)
        assertEquals(1, run())
        assertEquals(0, run())
        assertEquals(1, payments().size)
        // The first time goes back a day, and so does the next, counted from the last check.
        val dayBefore = now.minus(Duration.ofDays(1)).toEpochMilli()
        assertEquals(listOf(dayBefore, dayBefore), askedSince)
        assertEquals(now, settings.choices.first().lastMessageCheck)
    }

    @Test fun aTextThatAlsoHadAnAlertIsOnePayment() = runBlocking {
        repository.capture.receive(Incoming(Channel.SMS, "com.google.android.apps.messaging", "AD-HDFCBK-T", hdfc(), "n1", now.toEpochMilli(), now.toEpochMilli()))
        inbox += text(1)
        assertEquals(0, run())
        assertEquals(1, payments().size)
    }

    @Test fun aDeletedPaymentStaysDeleted() = runBlocking {
        inbox += text(1)
        run()
        repository.delete(payments().single().id)
        assertEquals(0, run())
        assertEquals(0, payments().size)
    }

    @Test fun aSenderYouHaveNotAllowedLeavesNoPayment() {
        inbox += text(1, sender = "Priya")
        assertEquals(0, run())
        assertEquals(0, payments().size)
        assertEquals(0, runBlocking { repository.capture.allAlerts() }.size)
    }

    @Test fun withoutSmsAndAlertsThereIsNothingToCheck() {
        allowed = false
        inbox += text(1)
        assertNull(run())
        listening = true
        assertEquals(0, run())
        assertEquals(0, askedSince.size)
    }

    @Test fun switchedOffTextsAreNotRead() = runBlocking {
        settings.setCheckTexts(false)
        inbox += text(1)
        assertNull(run())
        assertEquals(0, askedSince.size)
    }

    @Test fun comingBackAtOnceIsSkippedButAskingIsNot() {
        run()
        elapsed += 1_000
        run(always = false)
        assertEquals(1, askedSince.size)
        run()
        assertEquals(2, askedSince.size)
        elapsed += 31_000
        run(always = false)
        assertEquals(3, askedSince.size)
    }

    @Test fun theAppPlansTheCheckEveryFifteenMinutes() {
        val work = WorkManager.getInstance(context).getWorkInfosForUniqueWork(MessageCheckWorker.NAME).get().single()
        assertEquals(Duration.ofMinutes(15).toMillis(), work.periodicityInfo?.repeatIntervalMillis)
    }

    @Test fun theWorkerRunsTheCheck() = runBlocking {
        assertEquals(ListenableWorker.Result.success(), TestListenableWorkerBuilder<MessageCheckWorker>(context).build().doWork())
    }
}
