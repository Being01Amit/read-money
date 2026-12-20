package me.amitportfolio.readmoney.core

import me.amitportfolio.readmoney.data.Backup
import me.amitportfolio.readmoney.data.BackupNotReadable
import me.amitportfolio.readmoney.data.BackupTooNew
import me.amitportfolio.readmoney.data.Payment
import me.amitportfolio.readmoney.data.Snapshot
import me.amitportfolio.readmoney.data.Starters
import me.amitportfolio.readmoney.data.badge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupTest {
    private val snapshot = Snapshot(
        savedAt = 1_000, weekStart = 1, monthStart = 25, accounts = Starters.accounts, categories = Starters.categories, merchants = emptyList(), aliases = emptyList(),
        payments = listOf(Payment("p", PaymentType.EXPENSE, 125_050, occurredAt = 5, localDate = "2026-12-15", note = "Findable चाय", createdAt = 1, updatedAt = 2)),
    )
    private val password = "correct horse ₹".toCharArray()
    private val file = Backup.seal(snapshot, password, rounds = 1_000)

    @Test fun whatGoesInComesOut() = assertEquals(snapshot, Backup.open(file, password))

    @Test fun nothingInTheFileIsReadable() = assertFalse(file.toString(Charsets.ISO_8859_1).contains("Findable"))

    @Test fun theSamePaymentsNeverMakeTheSameFile() = assertFalse(file.contentEquals(Backup.seal(snapshot, password, rounds = 1_000)))

    @Test fun aWrongPasswordIsRefused() {
        assertThrows(BackupNotReadable::class.java) { Backup.open(file, "correct horse".toCharArray()) }
    }

    @Test fun damageAnywhereIsNoticed() {
        for (i in file.indices step 7) {
            if (i == 9) continue
            val damaged = file.copyOf().also { it[i] = (it[i].toInt() xor 1).toByte() }
            assertThrows("byte $i", Exception::class.java) { Backup.open(damaged, password) }
        }
        assertThrows(BackupNotReadable::class.java) { Backup.open(file.copyOf(file.size - 1), password) }
        assertThrows(BackupNotReadable::class.java) { Backup.open(ByteArray(0), password) }
        assertThrows(BackupNotReadable::class.java) { Backup.open("not a backup, only some other file that is long enough".toByteArray(), password) }
    }

    @Test fun aFileFromANewerAppIsNamedAsSuch() {
        assertThrows(BackupTooNew::class.java) { Backup.open(Backup.seal(snapshot.copy(version = 2), password, 1_000), password) }
        assertThrows(BackupTooNew::class.java) { Backup.open(file.copyOf().also { it[9] = 2 }, password) }
    }

    @Test fun badges() {
        assertEquals("AB", badge("Axis Bank"))
        assertEquals("AX", badge("axis"))
        assertEquals("X", badge(" x "))
    }
}
