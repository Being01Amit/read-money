package me.amitportfolio.readmoney.ui.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.amitportfolio.readmoney.AlertAccess
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.alerts.AlertListener
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.data.AlertApp
import me.amitportfolio.readmoney.data.AlertSender
import me.amitportfolio.readmoney.data.SenderState
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.Banner
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.ListItem
import me.amitportfolio.readmoney.ui.components.LoadingRows
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.reports.InfoNote
import me.amitportfolio.readmoney.ui.reports.SmallPrint
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

data class SourcesState(val access: AlertAccess?, val stoppedAt: Instant?, val apps: Map<String, AlertApp>, val senders: List<AlertSender>, val hidden: Int, val today: LocalDate, val checkTexts: Boolean, val lastCheck: Instant?)

class SourcesModel(session: Session) : ViewModel() {
    private val capture = session.repository.capture
    val state = combine(
        session.alertAccess, session.settings.choices, capture.apps(), capture.senders(), capture.hiddenSince(System.currentTimeMillis() - 7 * 86_400_000L),
    ) { access, choices, apps, senders, hidden ->
        SourcesState(access, choices.alertsStoppedAt, apps.associateBy { it.packageName }, senders, hidden, LocalDate.now(), choices.checkTexts, choices.lastMessageCheck)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setApp(packageName: String, on: Boolean) {
        viewModelScope.launch {
            capture.setApp(packageName, on)
            if (on) AlertListener.lookAgain()
        }
    }

    /** Once a sender is allowed, its alerts that are still on screen are picked up. */
    fun decide(sender: AlertSender, approve: Boolean) {
        viewModelScope.launch {
            capture.decide(sender, approve)
            if (approve) AlertListener.lookAgain()
        }
    }
}

@Composable
fun SourcesScreen() {
    val model = screenModel { SourcesModel(it) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val context = LocalContext.current
    val installed = remember { installedSources(context) }
    val now = state
    InnerScreen("Alert sources", { go.back() }) {
        if (now == null) { LoadingRows(); return@InnerScreen }
        val last = now.apps.values.mapNotNull { it.lastAlertAt }.maxOrNull()
        val text = connectionText(now.access, last, now.stoppedAt, now.today)
        val place = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        when (now.access) {
            AlertAccess.OFF -> Banner(text, "Turn on", { go.open(Screen.Setup) }, place)
            AlertAccess.STOPPED -> Banner(text, "Reconnect", { AlertListener.reconnect(context) }, place)
            else -> InfoNote(text, place)
        }
        TextCheck(now.checkTexts, now.lastCheck?.let { whenWas(it, now.today) })
        Gap(12.dp)
        Panel {
            Ruled(installed, 56.dp) { a ->
                val app = now.apps[a.packageName]
                SwitchRow(channelIcon(a.channel), a.name, app?.lastAlertAt?.let { "Last alert ${whenWas(Instant.ofEpochMilli(it), now.today)}" } ?: "No alerts yet", app?.isEnabled == true) { model.setApp(a.packageName, it) }
            }
        }
        val waiting = now.senders.filter { it.state == SenderState.WAITING }
        if (waiting.isNotEmpty()) {
            SectionHeader(if (waiting.size == 1) "New sender" else "New senders")
            Panel {
                Ruled(waiting, 16.dp) { sender ->
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Words("${sender.name} sent a message by ${if (sender.channel == Channel.EMAIL) "email" else "SMS"}", Type.bodyStrong)
                        Words("Only the name is shown. The text is not stored unless you allow this sender.", Type.bodySmall, colours.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppButton("Allow", { model.decide(sender, true) }, Modifier.weight(1f))
                            AppButton("Not now", { model.decide(sender, false) }, Modifier.weight(1f), ButtonKind.SECONDARY)
                        }
                    }
                }
            }
        }
        SectionHeader("Senders you allow")
        Panel {
            Ruled(now.senders.filter { it.state != SenderState.WAITING }, 56.dp) { sender ->
                SwitchRow(channelIcon(sender.channel), sender.name, if (sender.channel == Channel.EMAIL) "Email" else "SMS", sender.state == SenderState.APPROVED) { model.decide(sender, it) }
            }
        }
        SmallPrint("A bank’s email name appears here after its first payment email. Only new emails are read. Older ones would need internet access, which this app does not have.")
        if (now.hidden > 0) {
            SectionHeader("Hidden by Android")
            Panel {
                Column(Modifier.padding(16.dp)) {
                    Words(if (now.hidden == 1) "1 alert this week could not be read" else "${now.hidden} alerts this week could not be read", Type.bodyStrong)
                    Words("Android hides alerts that look like one-time codes. If a payment is missing, look for it in earlier texts below, or add it by hand.", Type.bodySmall, colours.textSecondary)
                }
            }
        }
        Gap(12.dp)
        Panel { ListItem(R.drawable.ic_sms, "Find earlier payments", "From bank texts already on this phone") { go.open(Screen.PastPayments) } }
        if (now.access != AlertAccess.OFF) {
            Gap(12.dp)
            Panel {
                ListItem(R.drawable.ic_alert, "Notification access", "If alerts stay stopped, turn this off and on again") { openAlertAccess(context) }
                Rule(56.dp)
                ListItem(R.drawable.ic_battery, "Battery settings", "Keep the phone from putting the app to sleep") { openBatterySettings(context) }
            }
        }
        Gap(12.dp)
    }
}
