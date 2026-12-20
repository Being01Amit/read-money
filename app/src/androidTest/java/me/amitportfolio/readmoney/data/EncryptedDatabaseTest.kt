package me.amitportfolio.readmoney.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.core.PaymentType
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "encryption-test.db"
    private val vault = Vault(context, "encryption-test")
    private val file get() = context.getDatabasePath(name)

    @Before @After fun clean() {
        context.deleteDatabase(name)
        vault.destroy()
    }

    private fun savePayment(key: ByteArray) = runBlocking {
        val db = ReadMoneyDatabase.open(context, key, name)
        db.dao().addAccounts(listOf(Account("a", "Findable Bank", type = AccountType.BANK, badge = "FB", colour = 0)))
        db.dao().addCategories(listOf(Category("c", "Findable category", CategoryKind.EXPENSE, "cart")))
        db.dao().save(
            Payment("p", PaymentType.EXPENSE, 125_050, occurredAt = 0, localDate = "2026-12-15", accountId = "a", categoryId = "c", note = "Findable note", createdAt = 0, updatedAt = 0),
        )
        db.close()
    }

    private fun read(key: ByteArray) = runBlocking {
        val db = ReadMoneyDatabase.open(context, key, name)
        try {
            db.dao().linesBetween(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31")).first()
        } finally {
            db.close()
        }
    }

    @Test fun whatIsSavedComesBackAfterReopening() {
        savePayment(vault.databaseKey(databaseExists = false))
        val line = read(Vault(context, "encryption-test").databaseKey(databaseExists = true)).single()
        assertEquals(125_050L, line.amountMinor)
        assertEquals("Findable Bank", line.accountName)
        assertEquals("Findable category", line.categoryName)
        assertEquals(LocalDate.parse("2026-12-15"), line.localDate)
    }

    @Test fun nothingReadableIsWrittenToThePhone() {
        savePayment(vault.databaseKey(databaseExists = false))
        val written = file.parentFile!!.listFiles()!!.filter { it.name.startsWith(name) }
        assertTrue(written.isNotEmpty())
        for (f in written) {
            val text = f.readBytes().toString(Charsets.ISO_8859_1)
            assertFalse(f.name, text.contains("Findable"))
            assertFalse(f.name, text.contains("SQLite format"))
        }
    }

    @Test fun aWrongKeyOpensNothingAndDeletesNothing() {
        savePayment(vault.databaseKey(databaseExists = false))
        val before = file.readBytes()
        assertThrows(Exception::class.java) { read(ByteArray(32) { 7 }) }
        assertArrayEquals(before, file.readBytes())
        assertEquals(1, read(vault.databaseKey(databaseExists = true)).size)
    }

    @Test fun aLostKeyIsReportedInsteadOfStartingAgain() {
        savePayment(vault.databaseKey(databaseExists = false))
        vault.destroy()
        assertThrows(KeyLostException::class.java) { vault.databaseKey(databaseExists = true) }
        assertTrue(file.exists())
    }

    @Test fun eachKeyIsRandom() {
        val first = vault.databaseKey(databaseExists = false)
        vault.destroy()
        assertFalse(first.contentEquals(vault.databaseKey(databaseExists = false)))
    }
}
