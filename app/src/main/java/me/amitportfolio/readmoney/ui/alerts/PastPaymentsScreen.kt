package me.amitportfolio.readmoney.ui.alerts

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.alerts.PastMessages
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.data.Found
import me.amitportfolio.readmoney.data.Incoming
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.ChoiceRow
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.reports.SmallPrint
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

enum class HowFar(val label: String, val since: (LocalDate) -> LocalDate) {
    MONTH("The last 30 days", { it.minusDays(30) }),
    QUARTER("The last 3 months", { it.minusMonths(3) }),
    YEAR("The last 12 months", { it.minusYears(1) }),
    ALL("Every message", { LocalDate.EPOCH }),
}

data class PastState(
    val howFar: HowFar = HowFar.QUARTER,
    val refused: Boolean = false,
    val busy: Boolean = false,
    /** Set once the messages were looked through. Nothing is saved yet. */
    val found: Found? = null,
    val added: Int? = null,
    val failed: Boolean = false,
)

class PastPaymentsModel(session: Session, private val messages: PastMessages) : ViewModel() {
    private val capture = session.repository.capture
    private var read: List<Incoming> = emptyList()
    private val now = MutableStateFlow(PastState())
    val state = now.asStateFlow()
    val isAllowed get() = messages.isAllowed

    fun choose(howFar: HowFar) = now.update { PastState(howFar) }
    fun refused() = now.update { it.copy(refused = true) }

    fun look() = work { state ->
        val since = state.howFar.since(LocalDate.now()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        read = messages.read(since, capture.approvedSenders(Channel.SMS))
        state.copy(found = capture.look(read))
    }

    fun add() = work { state ->
        val added = capture.bringIn(read)
        read = emptyList()
        state.copy(added = added)
    }

    private fun work(job: suspend (PastState) -> PastState) {
        val before = now.value.copy(refused = false, failed = false)
        now.value = before.copy(busy = true)
        viewModelScope.launch { now.value = runCatching { job(before) }.getOrElse { before.copy(failed = true) } }
    }
}

/** Finds payments in bank texts that came before the app did. These older texts are read only when you ask for it here. */
@Composable
fun PastPaymentsScreen() {
    val context = LocalContext.current.applicationContext
    val model = screenModel { PastPaymentsModel(it, PastMessages(context)) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed -> if (allowed) model.look() else model.refused() }
    val found = state.found
    InnerScreen("Find earlier payments", { go.back() }, bottom = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                state.added != null -> AppButton("See payments", { go.select(1) }, Modifier.fillMaxWidth())
                found != null && found.new + found.unclear > 0 -> {
                    AppButton(if (found.new > 0) "Add ${payments(found.new)}" else "Add to the review list", { model.add() }, Modifier.fillMaxWidth(), busy = state.busy, busyText = "Adding…")
                    AppButton("Don’t add them", { go.back() }, Modifier.fillMaxWidth(), ButtonKind.TEXT, enabled = !state.busy)
                }
                found != null -> AppButton("Done", { go.back() }, Modifier.fillMaxWidth())
                else -> AppButton("Look for payments", { if (model.isAllowed) model.look() else ask.launch(Manifest.permission.READ_SMS) }, Modifier.fillMaxWidth(), busy = state.busy, busyText = "Looking…")
            }
            if (state.refused) AppButton("Open app settings", { openAppSettings(context) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
        }
    }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (state.refused) Note("Android did not allow reading SMS. Choose Permissions, then SMS, in the app’s settings. If SMS can’t be chosen, first pick Allow restricted settings from the menu there.")
            if (state.failed) Note("Your messages could not be read. Nothing was changed. Please try again.")
            if (found == null) {
                Words("Payments from before you started can be filled in from your bank’s texts.", Type.bodyLarge)
                Point(R.drawable.ic_sms, "Reads only your banks’ texts", "Android asks you to allow SMS. Only the senders you allow under Alert sources are opened.")
                Point(R.drawable.ic_check, "Shows a count first", "Nothing is saved until you agree. You can run this again, and nothing is added twice.")
                Point(R.drawable.ic_lock, "This is optional", "New payments are recorded without it. You can take the permission back in the phone’s settings.")
            }
        }
        if (found == null) {
            SectionHeader("How far back")
            Panel(Modifier.selectableGroup()) { for (h in HowFar.entries) ChoiceRow(h.label, h == state.howFar, { if (!state.busy) model.choose(h) }, many = false) }
            SmallPrint("Emails from before today can’t be read. That would need internet access, which this app does not have.")
        } else {
            Column(Modifier.padding(horizontal = 16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val added = state.added
                Words(
                    when {
                        added != null -> "${payments(added)} added"
                        found.new == 0 && found.unclear == 0 -> "No new payments found"
                        else -> "${payments(found.new)} found"
                    },
                    Type.amountLarge,
                )
                Words(state.howFar.label, Type.bodyLarge, colours.textSecondary)
                if (found.already > 0 && added == null) Words("${payments(found.already)} already here, so not added again", Type.bodyLarge, colours.textSecondary)
                if (found.unclear > 0) Words("${if (found.unclear == 1) "1 message does" else "${found.unclear} messages do"} not show an amount. You can fill it in under Review.", Type.bodyLarge, colours.textSecondary)
            }
        }
    }
}
