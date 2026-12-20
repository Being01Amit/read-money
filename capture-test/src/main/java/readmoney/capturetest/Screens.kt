package readmoney.capturetest

import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val dateTime = DateTimeFormatter.ofPattern("d MMM, h:mm a").withZone(ZoneId.systemDefault())
private val dateOnly = DateTimeFormatter.ofPattern("EEE d MMM yyyy")
private fun Long.asTime() = dateTime.format(Instant.ofEpochMilli(this))

/** Loads from the database off the main thread, and again after every change. Null while first loading. */
@Composable
private fun <T> Store.watch(load: Store.() -> T): State<T?> {
    val state = remember { mutableStateOf<T?>(null) }
    val v by version.collectAsState()
    LaunchedEffect(v) { state.value = withContext(Dispatchers.IO) { load() } }
    return state
}

private fun Context.appName(pkg: String): String = try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
} catch (_: PackageManager.NameNotFoundException) {
    pkg
}

private fun Context.isInstalled(pkg: String) = runCatching { packageManager.getApplicationInfo(pkg, 0) }.isSuccess

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun Small(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

// Setup

@Composable
fun SetupScreen(store: Store, hasAccess: Boolean, openAccess: () -> Unit, openBattery: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps by store.watch { apps() }
    val senders by store.watch { senders() }
    val privateSenders by store.privateSenders.collectAsState()
    val connected by AlertListener.isConnected.collectAsState()
    var showOthers by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }

    fun change(block: Store.() -> Unit) {
        scope.launch(Dispatchers.IO) {
            store.block()
            AlertListener.rescan()
        }
    }

    val known = apps ?: return
    val rows = senders ?: return
    val main = remember(known) { (Senders.suggestedApps.filter { context.isInstalled(it) } + known.filterValues { it }.keys).distinct() }
    val needSenders = known.filterValues { it }.keys.filter(Senders::needsSenderApproval)

    LazyColumn(modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Section("1. Notification access: " + if (hasAccess) "on" else "off") {
                Small("Lets this app see payment alerts. It has no internet access, so nothing can be sent from it.")
                if (hasAccess && !connected) {
                    Text("Not connected, so alerts are being missed. If this stays for more than a minute, reconnect.", color = MaterialTheme.colorScheme.error)
                    Button({ AlertListener.reconnect(context) }) { Text("Reconnect") }
                }
                if (hasAccess) OutlinedButton(openAccess) { Text("Open setting") } else Button(openAccess) { Text("Turn on") }
                if (!hasAccess) Small("If the switch is blocked, open this app's info page, tap the three dots, then Allow restricted settings.")
            }
        }
        item {
            Section("2. Keep it awake") {
                Small("Add Capture Test to Never sleeping apps. Otherwise Samsung may stop it after a few days.")
                OutlinedButton(openBattery) { Text("Open battery setting") }
            }
        }
        item {
            Section("3. Apps to read") {
                if (main.isEmpty()) Small("No known messaging, email or payment apps were found. Look under other apps.")
                // Samsung and Google both call their app "Messages", so the maker is shown when names repeat.
                val repeated = main.groupBy { context.appName(it) }.filterValues { it.size > 1 }.keys
                fun kind(pkg: String) = Senders.channel(pkg).label + when {
                    context.appName(pkg) !in repeated -> ""
                    pkg.startsWith("com.samsung.") -> ", by Samsung"
                    pkg.startsWith("com.google.") -> ", by Google"
                    else -> ", $pkg"
                }
                main.forEach { pkg -> AppRow(context.appName(pkg), kind(pkg), known[pkg] == true) { on -> change { setApp(pkg, on) } } }
                val others = known.keys - main.toSet()
                if (others.isNotEmpty()) {
                    TextButton({ showOthers = !showOthers }) { Text(if (showOthers) "Hide other apps" else "Show ${others.size} other apps") }
                    if (showOthers) others.sortedBy { context.appName(it).lowercase() }
                        .forEach { pkg -> AppRow(context.appName(pkg), "Other app", false) { change { setApp(pkg, true) } } }
                }
            }
        }
        item {
            Section("4. Senders to keep") {
                if (needSenders.isEmpty()) {
                    Small("Turn on your SMS and email apps first. Payment and bank apps do not need this step.")
                    return@Section
                }
                Small("Only messages from senders you allow are saved. Everything else is dropped.")
                OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth(), label = { Text("Sender name, such as VM-HDFCBK-S") }, singleLine = true)
                Button({
                    val name = typed.trim()
                    change { needSenders.forEach { setSender(it, name, Store.APPROVED) } }
                    typed = ""
                }, enabled = typed.isNotBlank()) { Text("Allow this sender") }

                val waiting = rows.filter { it.state == Store.WAITING }
                if (waiting.isNotEmpty()) Text("Waiting for you", fontWeight = FontWeight.Bold)
                waiting.forEach { SenderRequest(context, it, ::change) }
                val people = privateSenders.filter { p -> known[p.packageName] == true }
                if (people.isNotEmpty()) {
                    Text("Other senders seen", fontWeight = FontWeight.Bold)
                    Small("These may be private contacts. The names are not saved and disappear when the app closes.")
                }
                people.sortedBy { it.display }.forEach { SenderRequest(context, it, ::change) }

                val allowed = rows.filter { it.state == Store.APPROVED }
                if (allowed.isNotEmpty()) Text("Allowed", fontWeight = FontWeight.Bold)
                allowed.forEach { s ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(s.display); Small(context.appName(s.packageName)) }
                        TextButton({ change { forgetSender(s) } }) { Text("Remove") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRow(name: String, kind: String, on: Boolean, set: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(name); Small(kind) }
        Switch(on, set)
    }

@Composable
private fun SenderRequest(context: Context, s: SenderRow, change: (Store.() -> Unit) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(s.display); Small(context.appName(s.packageName)) }
        TextButton({ change { setSender(s.packageName, s.display, Store.REJECTED) } }) { Text("Ignore") }
        TextButton({ change { setSender(s.packageName, s.display, Store.APPROVED) } }) { Text("Allow") }
    }

// Alerts

@Composable
fun AlertsScreen(store: Store, modifier: Modifier) {
    val context = LocalContext.current
    val loaded by store.watch { alerts() }
    val alerts = loaded ?: return
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (alerts.isEmpty()) item { Text("No alerts yet. Finish Setup, then make a small payment.") }
        else item {
            Section("${alerts.size} alerts") {
                Outcome.entries.forEach { o -> alerts.count { it.outcome == o }.takeIf { it > 0 }?.let { Small("${o.label}: $it") } }
            }
        }
        items(alerts, key = { it.id }) { a ->
            var open by rememberSaveable(a.id) { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth().clickable { open = !open }) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
                    val money = a.amountPaise?.let(::rupees)
                    val way = when (a.direction) { Direction.OUT -> " out"; Direction.IN -> " in"; null -> "" }
                    Text(if (a.outcome == Outcome.PAYMENT) "$money$way" else a.outcome.label, fontWeight = FontWeight.Bold)
                    Small(listOf(context.appName(a.packageName), a.sender, a.postedAt.asTime()).filter { it.isNotBlank() }.joinToString(" · "))
                    a.text?.let { Text(it, maxLines = if (open) Int.MAX_VALUE else 2, style = MaterialTheme.typography.bodyMedium) }
                    if (open) {
                        a.reference?.let { Small("Reference $it") }
                        Small("Received ${a.receivedAt.asTime()}" + if (a.caughtUp) ", found after reconnecting or a change in Setup" else "")
                    }
                }
            }
        }
    }
}

// Results

private data class ResultData(val alerts: List<Alert>, val payments: List<KnownPayment>, val events: List<Event>)

@Composable
fun ResultsScreen(store: Store, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded by store.watch { ResultData(alerts(), payments(), events()) }
    var amount by rememberSaveable { mutableStateOf("") }
    var daysAgo by rememberSaveable { mutableStateOf(0L) }
    var confirmDelete by remember { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(Export.csv(store.alerts()).toByteArray()) }
                }.isSuccess
            }
            Toast.makeText(context, if (saved) "Saved" else "Could not save the file", Toast.LENGTH_SHORT).show()
        }
    }

    val data = loaded ?: return
    val captured = data.alerts.filter { it.outcome == Outcome.PAYMENT && it.direction == Direction.OUT }
        .map { CapturedPayment(it.id, it.date, it.amountPaise!!, it.channel, it.postedAt) }
    val matches = remember(data) { Results.match(data.payments, captured) }
    val large = Results.bucket(matches, small = false)
    val small = Results.bucket(matches, small = true)

    LazyColumn(modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Section("Add a payment you made") {
                Small("Copy these from your bank statement, not from the Alerts tab. Otherwise missed payments will not show up.")
                val paise = AlertReader.toPaise(amount)
                OutlinedTextField(
                    amount, { amount = it }, Modifier.fillMaxWidth(), label = { Text("Amount in ₹") }, singleLine = true,
                    isError = amount.isNotBlank() && paise == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                val date = LocalDate.now().minusDays(daysAgo)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TextButton({ daysAgo++ }) { Text("Earlier") }
                    Text(date.format(dateOnly))
                    TextButton({ daysAgo-- }, enabled = daysAgo > 0) { Text("Later") }
                }
                Button({
                    val value = paise ?: return@Button
                    scope.launch(Dispatchers.IO) { store.addPayment(date, value) }
                    amount = ""
                }, enabled = paise != null) { Text("Add payment") }
            }
        }
        item {
            Section("Result") {
                Text(Results.verdict(large, small))
                BucketText("Above ₹500 (goal 90%)", large)
                BucketText("₹500 or less (goal 70%)", small)
                val spread = Results.spreadMinutes(matches)
                if (spread.isNotEmpty()) Small("Time between alerts for one payment: usually ${spread[spread.size / 2]} min, at most ${spread.last()} min")
                val hidden = data.alerts.filter { it.outcome == Outcome.HIDDEN }.groupingBy { it.channel }.eachCount()
                if (hidden.isNotEmpty()) Small("Hidden by Android: " + hidden.entries.joinToString { "${it.key.label} ${it.value}" })
                val unmatched = captured.size - matches.sumOf { it.alerts.size }
                if (unmatched > 0) Small("$unmatched payment alerts do not match any payment you added")
            }
        }
        if (matches.isNotEmpty()) item {
            Section("Your payments") {
                matches.forEach { m ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${rupees(m.payment.amountPaise)}, ${m.payment.date.format(dateOnly)}")
                            Small(if (m.alerts.isEmpty()) "Missed" else "Captured by " + m.alerts.joinToString { it.channel.label })
                        }
                        TextButton({ scope.launch(Dispatchers.IO) { store.deletePayment(m.payment.id) } }) { Text("Delete") }
                    }
                }
            }
        }
        item {
            Section("Share samples") {
                Small("Saves your alerts as a file with account numbers, references, IDs and links masked. Amounts, balances and the names of people and shops remain, so check the file before sharing it.")
                OutlinedButton({ save.launch("capture-test-samples.csv") }, enabled = data.alerts.isNotEmpty()) { Text("Save masked file") }
            }
        }
        item {
            Section("Connection history") {
                Small("Shows whether capture kept running, for example after a restart.")
                if (data.events.isEmpty()) Small("Not connected yet")
                data.events.take(20).forEach { Small("${it.at.asTime()}  ${it.what}") }
            }
        }
        item { OutlinedButton({ confirmDelete = true }, Modifier.fillMaxWidth()) { Text("Delete everything") } }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete everything?") },
        text = { Text("This removes all alerts, payments, senders and settings from this app. It cannot be undone.") },
        confirmButton = {
            TextButton({
                confirmDelete = false
                scope.launch(Dispatchers.IO) { store.deleteEverything() }
            }) { Text("Delete") }
        },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } },
    )
}

@Composable
private fun BucketText(title: String, b: Bucket) = Column {
    Text(title, fontWeight = FontWeight.Bold)
    Text(b.percent?.let { "${b.captured} of ${b.total} captured ($it%)" } ?: "No payments added")
    if (b.total > 0) Small(b.byChannel.filterValues { it > 0 }.entries.joinToString { "${it.key.label} ${it.value}" }.ifBlank { "No alerts matched" })
}
