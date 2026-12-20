package readmoney.capturetest

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

data class Alert(
    val id: Long, val packageName: String, val sender: String, val text: String?, val postedAt: Long, val receivedAt: Long,
    val outcome: Outcome, val amountPaise: Long?, val direction: Direction?, val reference: String?, val caughtUp: Boolean,
) {
    val channel get() = Senders.channel(packageName)
    val date: LocalDate get() = postedAt.toDate()
}

data class SenderRow(val packageName: String, val key: String, val display: String, val state: String)
data class Event(val at: Long, val what: String)

fun Long.toDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

/** Everything is stored here, in this app's private folder. Backups are off in the manifest. */
class Store private constructor(context: Context) : SQLiteOpenHelper(context, "capture-test.db", null, 1) {

    /** Goes up on every change, so open screens know to reload. */
    val version = MutableStateFlow(0)

    /** Senders that may be private contacts. Held in memory only, never written to disk. */
    val privateSenders = MutableStateFlow<Set<SenderRow>>(emptySet())

    /** Overwrites deleted rows. This command returns a row, so Android rejects it in execSQL. */
    override fun onConfigure(db: SQLiteDatabase) = db.rawQuery("PRAGMA secure_delete = ON", null).use { it.moveToFirst(); Unit }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE app(package TEXT PRIMARY KEY, enabled INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE sender(package TEXT NOT NULL, key TEXT NOT NULL, display TEXT NOT NULL, state TEXT NOT NULL, PRIMARY KEY(package, key))")
        db.execSQL(
            "CREATE TABLE alert(id INTEGER PRIMARY KEY AUTOINCREMENT, package TEXT NOT NULL, sender TEXT NOT NULL, text TEXT, " +
                "notification_key TEXT NOT NULL, posted_at INTEGER NOT NULL, received_at INTEGER NOT NULL, outcome TEXT NOT NULL, " +
                "amount INTEGER, direction TEXT, reference TEXT, caught_up INTEGER NOT NULL, text_hash TEXT NOT NULL, fingerprint TEXT NOT NULL UNIQUE)",
        )
        db.execSQL("CREATE INDEX alert_repeat ON alert(notification_key, text_hash, received_at)")
        db.execSQL("CREATE TABLE payment(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT NOT NULL, amount INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE event(at INTEGER NOT NULL, what TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = error("No upgrades in a throwaway app")

    private fun changed() = version.update { it + 1 }

    private fun <T> query(sql: String, vararg args: String, row: (Cursor) -> T): List<T> =
        readableDatabase.rawQuery(sql, args).use { c -> buildList { while (c.moveToNext()) add(row(c)) } }

    // Apps

    fun apps(): Map<String, Boolean> = query("SELECT package, enabled FROM app") { it.getString(0) to (it.getInt(1) == 1) }.toMap()

    /** Records only that the app exists and posts notifications. */
    fun sawApp(pkg: String) {
        val id = writableDatabase.insertWithOnConflict("app", null, values("package" to pkg), SQLiteDatabase.CONFLICT_IGNORE)
        if (id != -1L) changed()
    }

    fun setApp(pkg: String, enabled: Boolean) {
        writableDatabase.execSQL("INSERT OR REPLACE INTO app(package, enabled) VALUES(?, ?)", arrayOf<Any>(pkg, if (enabled) 1 else 0))
        changed()
    }

    // Senders

    fun senders(): List<SenderRow> = query("SELECT package, key, display, state FROM sender ORDER BY display") {
        SenderRow(it.getString(0), it.getString(1), it.getString(2), it.getString(3))
    }

    fun setSender(pkg: String, display: String, state: String) {
        val key = Senders.key(display)
        writableDatabase.insertWithOnConflict(
            "sender", null, values("package" to pkg, "key" to key, "display" to display, "state" to state), SQLiteDatabase.CONFLICT_REPLACE,
        )
        privateSenders.update { set -> set.filterNot { it.packageName == pkg && it.key == key }.toSet() }
        changed()
    }

    /** Undoes a choice. The sender is asked about again when it next writes. */
    fun forgetSender(row: SenderRow) {
        writableDatabase.delete("sender", "package = ? AND key = ?", arrayOf(row.packageName, row.key))
        changed()
    }

    /** True when this sender's text may be stored. Unknown senders are offered for approval instead. */
    fun senderAllowed(pkg: String, sender: String): Boolean {
        if (!Senders.needsSenderApproval(pkg)) return true
        if (sender.isBlank()) return false
        val key = Senders.key(sender)
        val state = query("SELECT state FROM sender WHERE package = ? AND key = ?", pkg, key) { it.getString(0) }.firstOrNull()
        if (state == null) {
            if (Senders.looksLikeBusiness(sender)) setSender(pkg, sender.trim(), WAITING)
            else privateSenders.update { if (it.size < 50) it + SenderRow(pkg, key, sender.trim(), WAITING) else it }
        }
        return state == APPROVED
    }

    // Alerts

    /** Returns true if the alert was new. [messageAt] is set only when the app gave each message its own time. */
    fun addAlert(
        pkg: String, sender: String, text: String, notificationKey: String,
        messageAt: Long?, postedAt: Long, reading: Reading, caughtUp: Boolean,
    ): Boolean {
        val now = System.currentTimeMillis()
        val textHash = hash(text)
        if (messageAt == null) {
            // Some apps post the same notification again with a new time.
            val repeats = query(
                "SELECT 1 FROM alert WHERE notification_key = ? AND text_hash = ? AND received_at > ? LIMIT 1",
                notificationKey, textHash, (now - if (reading.outcome == Outcome.HIDDEN) HIDDEN_REPEAT_WINDOW else REPEAT_WINDOW).toString(),
            ) { 1 }
            if (repeats.isNotEmpty()) return false
        }
        val at = messageAt ?: postedAt
        val keepText = reading.outcome != Outcome.CODE && reading.outcome != Outcome.HIDDEN
        val id = writableDatabase.insertWithOnConflict(
            "alert", null,
            values(
                "package" to pkg, "sender" to sender, "text" to text.takeIf { keepText }, "notification_key" to notificationKey,
                "posted_at" to at, "received_at" to now, "outcome" to reading.outcome.name, "amount" to reading.amountPaise,
                "direction" to reading.direction?.name, "reference" to reading.reference, "caught_up" to if (caughtUp) 1 else 0,
                "text_hash" to textHash, "fingerprint" to hash("$pkg|$sender|$textHash|$at"),
            ),
            SQLiteDatabase.CONFLICT_IGNORE,
        )
        if (id != -1L) changed()
        return id != -1L
    }

    fun alerts(): List<Alert> = query(
        "SELECT id, package, sender, text, posted_at, received_at, outcome, amount, direction, reference, caught_up FROM alert ORDER BY posted_at DESC, id DESC",
    ) {
        Alert(
            it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getLong(4), it.getLong(5), Outcome.valueOf(it.getString(6)),
            if (it.isNull(7)) null else it.getLong(7), it.getString(8)?.let(Direction::valueOf), it.getString(9), it.getInt(10) == 1,
        )
    }

    // Payments you know about

    fun payments(): List<KnownPayment> = query("SELECT id, date, amount FROM payment ORDER BY date DESC, id DESC") {
        KnownPayment(it.getLong(0), LocalDate.parse(it.getString(1)), it.getLong(2))
    }

    fun addPayment(date: LocalDate, paise: Long) {
        writableDatabase.insertOrThrow("payment", null, values("date" to date.toString(), "amount" to paise))
        changed()
    }

    fun deletePayment(id: Long) {
        writableDatabase.delete("payment", "id = ?", arrayOf(id.toString()))
        changed()
    }

    // History of the connection

    fun addEvent(what: String) {
        writableDatabase.insert("event", null, values("at" to System.currentTimeMillis(), "what" to what))
        changed()
    }

    fun events(): List<Event> = query("SELECT at, what FROM event ORDER BY at DESC, rowid DESC LIMIT 200") { Event(it.getLong(0), it.getString(1)) }

    fun deleteEverything() {
        writableDatabase.run {
            beginTransaction()
            try {
                listOf("app", "sender", "alert", "payment", "event").forEach { delete(it, null, null) }
                setTransactionSuccessful()
            } finally {
                endTransaction()
            }
        }
        privateSenders.value = emptySet()
        changed()
    }

    private fun values(vararg pairs: Pair<String, Any?>) = ContentValues().apply {
        for ((k, v) in pairs) when (v) {
            null -> putNull(k)
            is String -> put(k, v)
            is Long -> put(k, v)
            is Int -> put(k, v)
            else -> error("Unsupported value for $k")
        }
    }

    private fun hash(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        const val WAITING = "WAITING"
        const val APPROVED = "APPROVED"
        const val REJECTED = "REJECTED"
        private const val REPEAT_WINDOW = 10 * 60_000L
        // Every hidden alert has the same placeholder text, so only near-instant repeats are dropped.
        private const val HIDDEN_REPEAT_WINDOW = 2_000L

        @Volatile private var instance: Store? = null
        fun get(context: Context): Store = instance ?: synchronized(this) {
            instance ?: Store(context.applicationContext).also { instance = it }
        }
    }
}
