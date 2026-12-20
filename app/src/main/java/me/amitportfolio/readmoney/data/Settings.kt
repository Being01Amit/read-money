package me.amitportfolio.readmoney.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import me.amitportfolio.readmoney.core.CalendarRules
import java.time.DayOfWeek
import java.time.Instant

data class Choices(
    val calendar: CalendarRules = CalendarRules(),
    val lastBackup: Instant? = null,
    /** 0 means never. */
    val remindEvery: Int = 14,
    /** Days the original text of an alert is kept. */
    val keepAlertText: Int = 90,
    /** When Android last stopped the alert service. Empty while it runs. */
    val alertsStoppedAt: Instant? = null,
    /** Whether bank texts are also read by themselves, once SMS is allowed. */
    val checkTexts: Boolean = true,
    /** When the texts were last read by themselves. */
    val lastMessageCheck: Instant? = null,
)

/** Ordinary choices. Nothing about your payments is kept here, because this file is not encrypted. */
class Settings(private val store: DataStore<Preferences>) {
    val choices: Flow<Choices> = store.data.map { p ->
        Choices(
            calendar = CalendarRules(DayOfWeek.of(p[weekStart] ?: 1), p[monthStart] ?: 1),
            lastBackup = p[lastBackup]?.let(Instant::ofEpochMilli),
            remindEvery = p[remindEvery] ?: 14,
            keepAlertText = p[keepAlertText] ?: 90,
            alertsStoppedAt = p[alertsStoppedAt]?.let(Instant::ofEpochMilli),
            checkTexts = p[checkTexts] ?: true,
            lastMessageCheck = p[lastMessageCheck]?.let(Instant::ofEpochMilli),
        )
    }.distinctUntilChanged()

    suspend fun setCalendar(rules: CalendarRules) {
        store.edit {
            it[weekStart] = rules.weekStart.value
            it[monthStart] = rules.monthStart
        }
    }

    suspend fun setLastBackup(at: Instant) {
        store.edit { it[lastBackup] = at.toEpochMilli() }
    }

    suspend fun setRemindEvery(days: Int) {
        store.edit { it[remindEvery] = days }
    }

    suspend fun setKeepAlertText(days: Int) {
        store.edit { it[keepAlertText] = days }
    }

    suspend fun setAlertsStoppedAt(at: Instant?) {
        store.edit {
            if (at == null) it.remove(alertsStoppedAt) else it[alertsStoppedAt] = at.toEpochMilli()
        }
    }

    /** Turning it off forgets the last check, so turning it on again does not read back over the time it was off. */
    suspend fun setCheckTexts(on: Boolean) {
        store.edit {
            it[checkTexts] = on
            if (!on) it.remove(lastMessageCheck)
        }
    }

    suspend fun setLastMessageCheck(at: Instant) {
        store.edit { it[lastMessageCheck] = at.toEpochMilli() }
    }

    suspend fun clear() {
        store.edit { it.clear() }
    }

    private companion object {
        val weekStart = intPreferencesKey("weekStart")
        val monthStart = intPreferencesKey("monthStart")
        val lastBackup = longPreferencesKey("lastBackup")
        val remindEvery = intPreferencesKey("remindEvery")
        val keepAlertText = intPreferencesKey("keepAlertText")
        val alertsStoppedAt = longPreferencesKey("alertsStoppedAt")
        val checkTexts = booleanPreferencesKey("checkTexts")
        val lastMessageCheck = longPreferencesKey("lastMessageCheck")
    }
}
