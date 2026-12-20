package me.amitportfolio.readmoney.ui.alerts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import me.amitportfolio.readmoney.AlertAccess
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.alerts.AlertListener
import me.amitportfolio.readmoney.core.AlertSourceApp
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.Senders
import me.amitportfolio.readmoney.core.timeName
import me.amitportfolio.readmoney.data.CapturedAlert
import me.amitportfolio.readmoney.ui.components.Glyph
import me.amitportfolio.readmoney.ui.components.Rounded
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

/** A row with a switch. The whole row can be tapped. */
@Composable
fun SwitchRow(@DrawableRes icon: Int, title: String, detail: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, colours.textSecondary)
        Column(Modifier.weight(1f)) {
            Words(title, Type.bodyStrong)
            if (detail != null) Words(detail, Type.bodySmall, colours.textSecondary)
        }
        Switch(on, null)
    }
}

/** The bank's own words, shown beside what the app understood. Links are never active. */
@Composable
fun OriginalAlert(alert: CapturedAlert, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(Rounded).background(colours.sunken).padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(if (alert.channel == Channel.SMS) R.drawable.ic_sms else R.drawable.ic_alert, colours.textSecondary, 16.dp)
            Words(sourceOf(alert) + ", " + timeName(Instant.ofEpochMilli(alert.postedAt).atZone(ZoneId.systemDefault()).toLocalTime()), Type.labelMedium, colours.textSecondary)
        }
        Words(alert.body ?: "The original text is no longer kept", Type.bodySmall, if (alert.body == null) colours.textSecondary else colours.text)
    }
}

fun sourceOf(alert: CapturedAlert): String = when (alert.channel) {
    Channel.SMS -> "SMS from ${alert.sender}"
    Channel.EMAIL -> "Email from ${alert.sender}"
    else -> alert.packageName?.let(Senders::app)?.name ?: "Alert"
}

/** "today, 14:10" or "14 December" */
fun whenWas(at: Instant, today: LocalDate): String {
    val time = at.atZone(ZoneId.systemDefault())
    val day = time.toLocalDate()
    val date = DateTimeFormatter.ofPattern(if (day.year == today.year) "d MMMM" else "d MMMM yyyy", Locale.ENGLISH)
    return if (day == today) "today, ${timeName(time.toLocalTime())}" else day.format(date)
}

/** The state of the alert service in one sentence. Access and connection are two different things. */
fun connectionText(access: AlertAccess?, lastAlert: Long?, stoppedAt: Instant?, today: LocalDate): String = when (access) {
    null -> "Checking the connection"
    AlertAccess.OFF -> "Off. Payments are not being recorded"
    AlertAccess.STOPPED -> "Alerts stopped" + stoppedAt?.let { " " + whenWas(it, today).let { w -> if (w.startsWith("today")) w else "on $w" } }.orEmpty() + ", although access is on"
    AlertAccess.ON -> "Connected. " + if (lastAlert == null) "No alerts yet" else "Last alert ${whenWas(Instant.ofEpochMilli(lastAlert), today)}"
}

/** The apps on this phone that can show payment alerts. */
fun installedSources(context: Context): List<AlertSourceApp> = Senders.apps.filter { app -> runCatching { context.packageManager.getPackageInfo(app.packageName, 0) }.isSuccess }

@DrawableRes
fun channelIcon(channel: Channel): Int = when (channel) {
    Channel.SMS -> R.drawable.ic_sms
    Channel.UPI -> R.drawable.ic_phone
    Channel.BANK -> R.drawable.ic_bank
    else -> R.drawable.ic_alert
}

val isSamsung: Boolean get() = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

// Each opens the closest page the phone has, and falls back to a more general one.

fun openAlertAccess(context: Context) {
    val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    val page = if (Build.VERSION.SDK_INT < 30) list
    else Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, AlertListener.component(context).flattenToString())
    openFirst(context, page, list)
}

fun openAppSettings(context: Context) = openFirst(context, appSettings(context))

fun openBatterySettings(context: Context) = openFirst(
    context,
    // Samsung's "Never auto sleeping apps" list, as documented on its developer site.
    Intent("com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY").setPackage("com.samsung.android.lool").putExtra("activity_type", 2),
    appSettings(context),
)

private fun appSettings(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

private fun openFirst(context: Context, vararg pages: Intent) {
    for (page in pages) {
        try {
            context.startActivity(page)
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}
