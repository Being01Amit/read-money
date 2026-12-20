package me.amitportfolio.readmoney.ui.alerts

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.ReadMoneyApp
import me.amitportfolio.readmoney.alerts.PastMessages
import me.amitportfolio.readmoney.ui.LocalSession
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.Panel

/** Whether Android lets the app read SMS, looked at again whenever you come back. [ask] asks for it. */
class SmsAccess(val isAllowed: Boolean, val ask: () -> Unit)

@Composable
fun rememberSmsAccess(onRefused: () -> Unit = {}): SmsAccess {
    val context = LocalContext.current.applicationContext
    var allowed by remember { mutableStateOf(PastMessages(context).isAllowed) }
    LifecycleResumeEffect(Unit) {
        allowed = PastMessages(context).isAllowed
        onPauseOrDispose {}
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        allowed = yes
        // The first check follows at once.
        if (yes) (context as ReadMoneyApp).checkSoon() else onRefused()
    }
    return SmsAccess(allowed) { ask.launch(Manifest.permission.READ_SMS) }
}

/** The switch for reading bank texts by itself, with what is still missing for it to work. [last] says when it last ran. */
@Composable
fun TextCheck(on: Boolean, last: String?) {
    val session = LocalSession.current
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val sms = rememberSmsAccess { refused = true }
    val detail = when {
        !on -> "Off. Only payment alerts are read"
        !sms.isAllowed -> "Needs permission to read SMS"
        else -> "Every 15 minutes, and when you come back" + last?.let { ". Last checked $it" }.orEmpty()
    }
    Panel {
        SwitchRow(R.drawable.ic_sms, "Check bank texts", detail, on) { wanted ->
            session.settings.let { settings -> session.launch { settings.setCheckTexts(wanted) } }
            if (wanted && !sms.isAllowed) sms.ask()
        }
        if (on && !sms.isAllowed) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (refused) {
                    Note("Android did not allow reading SMS. Choose Permissions, then SMS, in the app’s settings. If SMS can’t be chosen, first pick Allow restricted settings from the menu there.")
                    AppButton("Open app settings", { openAppSettings(context) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
                } else AppButton("Allow SMS", sms.ask, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
            }
        }
    }
}
