package me.amitportfolio.readmoney.ui.alerts

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.amitportfolio.readmoney.AlertAccess
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.alerts.AlertListener
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalSession
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.Glyph
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Rounded
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

private const val STEPS = 4

/** The four steps that let payments record themselves. */
@Composable
fun SetupScreen() {
    val go = LocalNavigator.current
    val session = LocalSession.current
    val context = LocalContext.current
    val access by session.alertAccess.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val back: () -> Unit = { if (step > 1) step-- else go.back() }
    BackHandler(step > 1) { step-- }

    // Each step starts at its top.
    key(step) {
        when (step) {
            1 -> Step(1, "Your payments, recorded for you", back, {
                AppButton("Start setup", { step = 2 }, Modifier.fillMaxWidth())
                AppButton("Skip and add payments by hand", { go.back() }, Modifier.fillMaxWidth(), ButtonKind.TEXT)
            }) {
                Point(R.drawable.ic_alert, "Reads payment alerts", "Only from the banks and apps you choose.")
                Point(R.drawable.ic_lock, "Keeps everything on this phone", "The app has no internet access, so it cannot send anything.")
                Point(R.drawable.ic_shield, "Never stores private messages", "Other alerts are dropped at once. One-time codes are never saved.")
            }
            2 -> {
                val isOn = access == AlertAccess.ON || access == AlertAccess.STOPPED
                val stillOff = tried && !isOn
                Step(2, "Let Read Money see alerts", back, {
                    if (isOn) AppButton("Continue", { step = 3 }, Modifier.fillMaxWidth())
                    else {
                        AppButton("Open phone settings", { tried = true; openAlertAccess(context) }, Modifier.fillMaxWidth())
                        if (stillOff) AppButton("Open app settings", { openAppSettings(context) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
                        AppButton("Skip for now", { step = 3 }, Modifier.fillMaxWidth(), ButtonKind.TEXT)
                    }
                }) {
                    when {
                        isOn -> Point(R.drawable.ic_check, "Access is on", "Android now shows Read Money your alerts.")
                        stillOff -> {
                            Note("Access is still off")
                            Words("Android may block this for apps installed from a file. In the app’s settings page, open the menu at the top and choose Allow restricted settings. Then try again.", Type.bodyLarge, colours.textSecondary)
                            Numbered("Open the app’s settings page", "Choose Allow restricted settings", "Come back and try again")
                        }
                        else -> {
                            Words("Android asks you to switch this on yourself. Find Read Money in the list and turn it on.", Type.bodyLarge, colours.textSecondary)
                            Numbered("Open phone settings", "Find Read Money", "Turn on Allow notification access")
                        }
                    }
                }
            }
            3 -> {
                val installed = remember { installedSources(context) }
                val apps by remember(session) { session.repository.capture.apps() }.collectAsStateWithLifecycle(emptyList())
                val choices by remember(session) { session.settings.choices }.collectAsStateWithLifecycle(null)
                val on = installed.count { a -> apps.any { it.packageName == a.packageName && it.isEnabled } }
                Step(3, "Choose where alerts come from", back, {
                    val text = when (on) { 0 -> "Continue without sources"; 1 -> "Continue with 1 source"; else -> "Continue with $on sources" }
                    AppButton(text, { AlertListener.lookAgain(); step = 4 }, Modifier.fillMaxWidth())
                }, wide = {
                    Panel {
                        Ruled(installed, 56.dp) { a ->
                            val enabled = apps.any { it.packageName == a.packageName && it.isEnabled }
                            SwitchRow(channelIcon(a.channel), a.name, a.channel.label, enabled) { now -> session.launch { capture.setApp(a.packageName, now) } }
                        }
                    }
                    choices?.let {
                        Gap(12.dp)
                        TextCheck(it.checkTexts, null)
                    }
                }) {
                    Words("Texts from Kotak, HDFC and IOB are read from the start. Other bank senders are shown by name for you to approve. No message text is stored before that.", Type.bodyLarge, colours.textSecondary)
                }
            }
            else -> Step(4, if (isSamsung) "Stop Samsung from closing the app" else "Keep the app running", back, {
                AppButton("Open battery settings", { openBatterySettings(context) }, Modifier.fillMaxWidth())
                AppButton("Find earlier payments", { go.back(); go.open(Screen.PastPayments) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
                AppButton("Finish setup", { go.back() }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
            }) {
                Words(
                    if (isSamsung) "Samsung puts unused apps to sleep after a few days. Add Read Money to Never auto sleeping apps, so alerts are not missed."
                    else "Some phones put unused apps to sleep after a few days. Allow Read Money to run in the background, so alerts are not missed.",
                    Type.bodyLarge, colours.textSecondary,
                )
                Point(R.drawable.ic_battery, "This uses almost no battery", "The app wakes when an alert arrives, and briefly every 15 minutes to check bank texts.")
                Point(R.drawable.ic_tap, "Then make a small payment", "It should appear on Home within a few seconds.")
            }
        }
    }
}

@Composable
private fun Step(number: Int, title: String, onBack: () -> Unit, buttons: @Composable () -> Unit, wide: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    InnerScreen("Step $number of $STEPS", onBack, bottom = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons() }
    }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 1..STEPS) Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i <= number) colours.ink else colours.rule))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Words(title, Type.amountLarge)
            content()
        }
        wide()
    }
}

@Composable
fun Point(@DrawableRes icon: Int, title: String, text: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Glyph(icon, colours.textInk)
        Column(Modifier.weight(1f)) {
            Words(title, Type.bodyStrong)
            Words(text, Type.bodyLarge, colours.textSecondary)
        }
    }
}

@Composable
fun Note(text: String) {
    Row(Modifier.fillMaxWidth().clip(Rounded).background(colours.attentionSoft).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(R.drawable.ic_warning, colours.textAttention, 20.dp)
        Words(text, Type.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Numbered(vararg steps: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        steps.forEachIndexed { i, text ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(colours.selected), contentAlignment = Alignment.Center) { Words("${i + 1}", Type.labelMedium, colours.textInk) }
                Words(text, Type.bodyLarge, modifier = Modifier.weight(1f))
            }
        }
    }
}
