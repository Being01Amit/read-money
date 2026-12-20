package me.amitportfolio.readmoney.ui.settings

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.ReadMoneyApp
import me.amitportfolio.readmoney.core.Period
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.periodName
import me.amitportfolio.readmoney.core.timeName
import me.amitportfolio.readmoney.data.BackupNotReadable
import me.amitportfolio.readmoney.data.BackupTooNew
import me.amitportfolio.readmoney.data.Choices
import me.amitportfolio.readmoney.data.Snapshot
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalSession
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.AppTextField
import me.amitportfolio.readmoney.ui.components.BottomButton
import me.amitportfolio.readmoney.ui.components.ConfirmDialog
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.ListItem
import me.amitportfolio.readmoney.ui.components.LocalMessages
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.reports.SmallPrint
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

private const val SHORTEST_PASSWORD = 10
private const val LARGEST_FILE = 100 * 1024 * 1024

/** "Today, 15:24" or "10 December, 21:10" */
private fun moment(at: Instant, today: LocalDate, zone: ZoneId): String {
    val local = at.atZone(zone)
    val day = local.toLocalDate()
    return (if (day == today) "Today" else periodName(Period(day, day), today)) + ", " + timeName(local.toLocalTime())
}

fun lastBackupText(choices: Choices, today: LocalDate, zone: ZoneId): String = choices.lastBackup?.let { moment(it, today, zone) } ?: "No backup yet"

@Composable
fun BackupScreen() {
    val session = LocalSession.current
    val go = LocalNavigator.current
    val app = LocalContext.current.applicationContext as ReadMoneyApp
    val choices by session.settings.choices.collectAsStateWithLifecycle(null)
    var deleting by rememberSaveable { mutableStateOf(false) }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file -> if (file != null) go.open(Screen.Restore(file.toString())) }
    InnerScreen("Backup and data", { go.back() }) {
        Panel {
            ListItem(R.drawable.ic_save, "Last backup", choices?.let { lastBackupText(it, session.repository.today, session.repository.clock.zone) } ?: " ")
            Rule(56.dp)
            ListItem(R.drawable.ic_save, "Back up now", "Choose where to save the file") { go.open(Screen.MakeBackup) }
            Rule(56.dp)
            ListItem(R.drawable.ic_restore, "Restore from a file", "Replaces what is on this phone") { openFile.launch(arrayOf("*/*")) }
        }
        Gap(12.dp)
        Panel { ListItem(R.drawable.ic_delete, "Delete everything", "Payments, accounts and settings") { deleting = true } }
        SmallPrint("A backup is encrypted with your password. Keep the file somewhere other than this phone.")
    }
    if (deleting) {
        ConfirmDialog(
            "Delete everything?", "All payments, accounts and settings on this phone are erased. Backup files you saved elsewhere stay where they are. This cannot be undone.",
            "Delete everything", { deleting = false; app.startDeletingEverything() }, { deleting = false }, danger = true,
        )
    }
}

@Composable
fun MakeBackupScreen() {
    val session = LocalSession.current
    val go = LocalNavigator.current
    val messages = LocalMessages.current
    val files = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    // Plain remember on purpose: a saved password could be written to the phone by Android.
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { file ->
        if (file == null || password.isEmpty()) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                files.writeAndCheck(file, session.backUp(password.toCharArray()))
                session.settings.setLastBackup(session.repository.clock.instant())
                go.back()
                messages.show("Backup saved")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
                busy = false
            }
        }
    }
    val matches = password == again
    InnerScreen("Back up", { go.back() }, bottom = {
        BottomButton("Save backup", { failed = false; createFile.launch("read-money-backup-${session.repository.today}.readmoney") }, enabled = password.length >= SHORTEST_PASSWORD && matches, busy = busy)
    }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Words("If you forget this password, nobody can open the backup. There is no way to reset it.", Type.bodyLarge, colours.textSecondary)
            AppTextField("Password", password, { password = it }, hint = "At least $SHORTEST_PASSWORD characters", help = if (password.isNotEmpty() && password.length < SHORTEST_PASSWORD) "${SHORTEST_PASSWORD - password.length} more characters" else "Used only for this file", secret = true)
            AppTextField("Repeat password", again, { again = it }, hint = "Type it again", help = if (again.isNotEmpty() && matches) "Both match" else " ", problem = if (again.length >= password.length && again.isNotEmpty() && !matches) "The two passwords differ" else null, secret = true)
            if (failed) Words("The file could not be saved there. Nothing on this phone changed. Try another place.", Type.bodyLarge, colours.textError)
        }
    }
}

private data class Found(val name: String, val changed: Instant?)

private sealed interface RestoreStep {
    data object Asking : RestoreStep
    data object Checking : RestoreStep
    data class Problem(val text: String) : RestoreStep
    data class Confirm(val snapshot: Snapshot, val onPhone: Int) : RestoreStep
}

@Composable
fun RestoreScreen(file: String) {
    val session = LocalSession.current
    val go = LocalNavigator.current
    val messages = LocalMessages.current
    val files = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val uri = remember(file) { file.toUri() }
    val found = remember(uri) { files.describe(uri) }
    var password by remember { mutableStateOf("") }
    var step by remember { mutableStateOf<RestoreStep>(RestoreStep.Asking) }
    val today = session.repository.today

    fun replace(snapshot: Snapshot) {
        step = RestoreStep.Checking
        scope.launch {
            step = try {
                session.replaceWith(snapshot)
                go.back()
                messages.show("Everything was restored")
                RestoreStep.Asking
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                RestoreStep.Problem("This backup doesn't fit together. Nothing was changed.")
            }
        }
    }

    fun check() {
        step = RestoreStep.Checking
        scope.launch {
            try {
                val snapshot = session.readBackup(files.readAll(uri), password.toCharArray())
                val onPhone = session.repository.paymentCount().first()
                if (onPhone == 0) replace(snapshot) else step = RestoreStep.Confirm(snapshot, onPhone)
            } catch (e: CancellationException) {
                throw e
            } catch (_: BackupNotReadable) {
                step = RestoreStep.Problem("Wrong password or damaged file. Nothing was changed.")
            } catch (_: BackupTooNew) {
                step = RestoreStep.Problem("A newer version of Read Money made this backup. Update the app first. Nothing was changed.")
            } catch (_: Exception) {
                step = RestoreStep.Problem("The file could not be read. Nothing was changed.")
            }
        }
    }

    val problem = (step as? RestoreStep.Problem)?.text
    InnerScreen("Restore", { go.back() }, bottom = {
        BottomButton(if (problem != null) "Try again" else "Check and restore", ::check, enabled = password.isNotEmpty(), busy = step == RestoreStep.Checking, busyText = "Checking…")
    }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val date = found.changed?.let { ", " + moment(it, today, session.repository.clock.zone) }.orEmpty()
            Words("${found.name}$date. The file is checked before anything is replaced.", Type.bodyLarge, colours.textSecondary)
            AppTextField("Password", password, { password = it; if (step is RestoreStep.Problem) step = RestoreStep.Asking }, help = "The password you set for this backup", problem = problem, secret = true, done = { if (password.isNotEmpty()) check() })
        }
    }
    val confirm = step as? RestoreStep.Confirm
    if (confirm != null) {
        val made = moment(Instant.ofEpochMilli(confirm.snapshot.savedAt), today, session.repository.clock.zone)
        ConfirmDialog(
            "Replace what is on this phone?",
            "The backup was made $made and holds ${payments(confirm.snapshot.payments.count { it.deletedAt == null })}. It replaces the ${payments(confirm.onPhone)} on this phone. This cannot be undone.",
            "Replace", { replace(confirm.snapshot) }, { step = RestoreStep.Asking }, danger = true,
        )
    }
}

/** Writes the file, then reads it back. "Saved" is only said when every byte is there. */
private suspend fun ContentResolver.writeAndCheck(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
    (openOutputStream(uri, "wt") ?: throw IOException("No place to write")).use { it.write(bytes) }
    if (!readAll(uri).contentEquals(bytes)) throw IOException("The saved file differs")
}

private suspend fun ContentResolver.readAll(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
    (openInputStream(uri) ?: throw IOException("No file")).use { input ->
        val bytes = ByteArrayOutputStream()
        val part = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(part)
            if (count < 0) break
            bytes.write(part, 0, count)
            if (bytes.size() > LARGEST_FILE) throw IOException("Too large for a backup")
        }
        bytes.toByteArray()
    }
}

private fun ContentResolver.describe(uri: Uri): Found = runCatching {
    query(uri, null, null, null, null)?.use { row ->
        if (!row.moveToFirst()) return@use null
        val name = row.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let(row::getString)
        val changed = row.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED).takeIf { it >= 0 && !row.isNull(it) }?.let(row::getLong)?.takeIf { it > 0 }
        Found(name ?: "The chosen file", changed?.let(Instant::ofEpochMilli))
    }
}.getOrNull() ?: Found("The chosen file", null)
