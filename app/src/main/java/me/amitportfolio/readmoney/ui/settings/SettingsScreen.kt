package me.amitportfolio.readmoney.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.amitportfolio.readmoney.AlertAccess
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.SampleData
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.CalendarRules
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.data.Category
import me.amitportfolio.readmoney.data.Choices
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalSession
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.alerts.connectionText
import me.amitportfolio.readmoney.ui.components.ChoiceRow
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.ListItem
import me.amitportfolio.readmoney.ui.components.LoadingRows
import me.amitportfolio.readmoney.ui.components.LocalMessages
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Sheet
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

data class SettingsState(val accounts: List<Account>, val categories: List<Category>, val choices: Choices, val access: AlertAccess?, val lastAlertAt: Long?)

class SettingsModel(private val session: Session) : ViewModel() {
    val today get() = session.repository.today
    val zone get() = session.repository.clock.zone
    val state = combine(session.repository.accounts(), session.repository.categories(), session.settings.choices, session.alertAccess, session.repository.capture.lastAlertAt(), ::SettingsState).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setCalendar(rules: CalendarRules) {
        viewModelScope.launch { session.settings.setCalendar(rules) }
    }

    fun setKeepAlertText(days: Int) {
        viewModelScope.launch { session.settings.setKeepAlertText(days) }
    }

    fun setRemindEvery(days: Int) {
        viewModelScope.launch { session.settings.setRemindEvery(days) }
    }
}

private enum class Pick { WEEK, MONTH, REMINDER, KEEP_TEXT }

private fun ordinal(day: Int): String = "The $day" + when {
    day in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}

private fun reminder(days: Int): String = if (days == 0) "Never" else "Every $days days"

private fun name(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

@Composable
fun SettingsScreen() {
    val model = screenModel { SettingsModel(it) }
    val state by model.state.collectAsStateWithLifecycle()
    var pick by rememberSaveable { mutableStateOf<Pick?>(null) }
    val go = LocalNavigator.current
    val session = LocalSession.current
    val messages = LocalMessages.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = state
    val chosen = go.chosen
    InnerScreen("Settings", { go.back() }) {
        if (now == null) { LoadingRows(); return@InnerScreen }
        val rules = now.choices.calendar
        Panel {
            ListItem(R.drawable.ic_alert, "Alert sources", connectionText(now.access, now.lastAlertAt, now.choices.alertsStoppedAt, LocalDate.now()), chosen = chosen == Screen.Sources) { go.open(Screen.Sources) }
            Rule(56.dp)
            ListItem(R.drawable.ic_sms, "Find earlier payments", "From bank texts already on this phone", chosen = chosen == Screen.PastPayments) { go.open(Screen.PastPayments) }
        }
        Gap(12.dp)
        Panel {
            ListItem(R.drawable.ic_bank, "Accounts and cards", "${now.accounts.count { !it.isArchived }} in use", chosen = chosen == Screen.AccountList) { go.open(Screen.AccountList) }
            Rule(56.dp)
            ListItem(R.drawable.ic_category, "Categories", "${now.categories.count { it.kind == CategoryKind.EXPENSE && !it.isArchived && !it.isSystem }}, plus Uncategorised", chosen = chosen == Screen.Categories) { go.open(Screen.Categories) }
        }
        Gap(12.dp)
        Panel {
            ListItem(R.drawable.ic_calendar, "Week starts on", value = name(rules.weekStart)) { pick = Pick.WEEK }
            Rule(56.dp)
            ListItem(R.drawable.ic_calendar, "Month starts on", value = ordinal(rules.monthStart)) { pick = Pick.MONTH }
        }
        Gap(12.dp)
        Panel {
            ListItem(R.drawable.ic_save, "Backup and data", lastBackupText(now.choices, model.today, model.zone).let { if (it == "No backup yet") it else "Last backup $it" }, chosen = chosen == Screen.Backup) { go.open(Screen.Backup) }
            Rule(56.dp)
            ListItem(R.drawable.ic_calendar, "Remind me to back up", value = reminder(now.choices.remindEvery)) { pick = Pick.REMINDER }
            Rule(56.dp)
            ListItem(R.drawable.ic_sms, "Keep alert text for", value = "${now.choices.keepAlertText} days") { pick = Pick.KEEP_TEXT }
            Rule(56.dp)
            ListItem(R.drawable.ic_info, "Licences", chosen = chosen == Screen.Licences) { go.open(Screen.Licences) }
        }
        if (SampleData.AVAILABLE) {
            Gap(12.dp)
            Panel {
                ListItem(R.drawable.ic_restore, "Load sample payments", "Made-up data. Replaces everything in this sample app") {
                    scope.launch {
                        session.replaceWith(SampleData.snapshot(context))
                        messages.show("124 sample payments loaded")
                    }
                }
            }
        }
    }
    val rules = now?.choices?.calendar ?: return
    val close = { pick = null }
    when (pick) {
        Pick.WEEK -> Sheet("Week starts on", close) {
            for (day in DayOfWeek.entries) ChoiceRow(name(day), day == rules.weekStart, { model.setCalendar(rules.copy(weekStart = day)); close() }, many = false)
        }
        Pick.MONTH -> Sheet("Month starts on", close) {
            Words("Choose your salary day if your month runs from one salary to the next.", Type.bodySmall, colours.textSecondary, Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
            for (day in 1..28) ChoiceRow(ordinal(day), day == rules.monthStart, { model.setCalendar(rules.copy(monthStart = day)); close() }, many = false)
        }
        Pick.REMINDER -> Sheet("Remind me to back up", close) {
            for (days in listOf(7, 14, 30, 0)) ChoiceRow(reminder(days), days == now.choices.remindEvery, { model.setRemindEvery(days); close() }, many = false)
        }
        Pick.KEEP_TEXT -> Sheet("Keep alert text for", close) {
            Words("The bank’s own words help you check a payment. The payment itself always stays.", Type.bodySmall, colours.textSecondary, Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
            for (days in listOf(30, 90, 180)) ChoiceRow("$days days", days == now.choices.keepAlertText, { model.setKeepAlertText(days); close() }, many = false)
        }
        null -> {}
    }
}

private val licences = listOf(
    Triple("Android and Kotlin libraries", "AndroidX, Jetpack Compose, Room, Kotlin, and Material Symbols icons. Apache License 2.0", R.raw.licence_apache),
    Triple("SQLCipher", "Encrypts the stored payments. Copyright Zetetic LLC", R.raw.licence_sqlcipher),
    Triple("Anek Latin", "The app's typeface. SIL Open Font License", R.raw.licence_anek_latin),
    Triple("Noto Sans", "The typeface for amounts. SIL Open Font License", R.raw.licence_noto_sans),
)

@Composable
fun LicencesScreen() {
    val go = LocalNavigator.current
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    InnerScreen("Licences", { go.back() }) {
        Panel {
            licences.forEachIndexed { i, (name, detail, file) ->
                if (i > 0) Rule(16.dp)
                Column(Modifier.fillMaxWidth().clickable(onClickLabel = if (open == i) "Close" else "Read the licence") { open = if (open == i) null else i }.padding(16.dp)) {
                    Words(name, Type.bodyStrong)
                    Words(detail, Type.bodySmall, colours.textSecondary)
                    if (open == i) {
                        Gap(12.dp)
                        Words(context.resources.openRawResource(file).use { it.readBytes().toString(Charsets.UTF_8) }, Type.bodySmall)
                    }
                }
            }
        }
    }
}
