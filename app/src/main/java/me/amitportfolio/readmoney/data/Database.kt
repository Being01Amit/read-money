package me.amitportfolio.readmoney.data

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import java.time.Instant
import java.time.LocalDate

@Database(
    entities = [Account::class, Category::class, Merchant::class, MerchantAlias::class, Payment::class, AlertApp::class, AlertSender::class, CapturedAlert::class],
    version = 2,
    // Version 2 only adds the three alert tables. Nothing that was stored before changes.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@ColumnTypeConverters(Columns::class)
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
abstract class ReadMoneyDatabase : RoomDatabase() {
    abstract fun dao(): ReadMoneyDao
    abstract fun alerts(): AlertDao

    companion object {
        const val FILE = "read-money.db"

        /** Opens the encrypted database. [key] is the random key from [Vault], not a password. */
        fun open(context: Context, key: ByteArray, name: String = FILE): ReadMoneyDatabase {
            System.loadLibrary("sqlcipher")
            // Written this way, SQLCipher uses the random key directly instead of slowly stretching it.
            val raw = key.joinToString("", "x'", "'") { "%02x".format(it) }.toByteArray()
            // Android's usual handler deletes a database it cannot read. Never do that to someone's records.
            val keepTheFile = DatabaseErrorHandler { _, _ -> }
            return Room.databaseBuilder(
                context,
                ReadMoneyDatabase::class.java,
                context.getDatabasePath(name).absolutePath
            )
                .setDriver(SQLCipherDriver(raw, null, keepTheFile))
                .build()
        }
    }
}

/** How dates and times are stored in columns. */
object Columns {
    @ColumnTypeConverter
    fun toInstant(value: Long): Instant = Instant.ofEpochMilli(value)
    @ColumnTypeConverter
    fun fromInstant(value: Instant): Long = value.toEpochMilli()
    @ColumnTypeConverter
    fun toDate(value: String): LocalDate = LocalDate.parse(value)
    @ColumnTypeConverter
    fun fromDate(value: LocalDate): String = value.toString()
}
