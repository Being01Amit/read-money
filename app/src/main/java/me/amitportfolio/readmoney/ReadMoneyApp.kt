package me.amitportfolio.readmoney

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import me.amitportfolio.readmoney.alerts.AlertListener
import me.amitportfolio.readmoney.alerts.MessageCheck
import me.amitportfolio.readmoney.alerts.MessageCheckWorker
import me.amitportfolio.readmoney.alerts.PastMessages
import me.amitportfolio.readmoney.core.CalendarRules
import me.amitportfolio.readmoney.data.Backup
import me.amitportfolio.readmoney.data.Incoming
import me.amitportfolio.readmoney.data.KeyLostException
import me.amitportfolio.readmoney.data.ReadMoneyDatabase
import me.amitportfolio.readmoney.data.Repository
import me.amitportfolio.readmoney.data.Settings
import me.amitportfolio.readmoney.data.Snapshot
import me.amitportfolio.readmoney.data.Vault
import me.amitportfolio.readmoney.ui.components.Drawn

/** Everything the screens need while one set of payments is open. A new one starts after "Delete everything". */
class Session(val repository: Repository, val settings: Settings, val alertAccess: StateFlow<AlertAccess?>) {
    /** Tells the open window's screens apart from those of an earlier session. */
    val id: String = UUID.randomUUID().toString()

    /** Kept only until the app closes: what you search for is nobody else's business. */
    val recentSearches = MutableStateFlow<List<String>>(emptyList())

    private val work = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        work.launch {
            runCatching { repository.capture.resume() }
            settings.choices.collectLatest { choices ->
                while (true) {
                    repository.capture.clearText(choices.keepAlertText)
                    delay(DAY)
                }
            }
        }
    }

    /** For small jobs that must finish even after their screen has closed, such as Undo. */
    fun launch(job: suspend Repository.() -> Unit) {
        work.launch { repository.job() }
    }

    fun end() {
        work.cancel()
        repository.close()
    }

    suspend fun backUp(password: CharArray): ByteArray = withContext(Dispatchers.Default) {
        Backup.seal(repository.snapshot(settings.choices.first().calendar), password)
    }

    /** Reads and checks a whole backup. Nothing on the phone changes yet. */
    suspend fun readBackup(file: ByteArray, password: CharArray): Snapshot = withContext(Dispatchers.Default) { Backup.open(file, password) }

    /** Replaces everything with a backup that was already checked, in one step. */
    suspend fun replaceWith(snapshot: Snapshot) {
        repository.replaceAll(snapshot)
        settings.setCalendar(CalendarRules(DayOfWeek.of(snapshot.weekStart), snapshot.monthStart))
        settings.setLastBackup(Instant.ofEpochMilli(snapshot.savedAt))
    }
}

/** Holds the state of all screens in one window. It survives turning the phone and goes when the window closes. */
class ScreenStates : ViewModel(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    val drawn = Drawn()
    override fun onCleared() = viewModelStore.clear()
}

/** Whether payments can record themselves. */
enum class AlertAccess {
    /** You have not turned on notification access, or turned it off again. */
    OFF,
    /** Access is on, but Android has stopped the service. */
    STOPPED,
    ON,
}

private const val DAY = 86_400_000L

sealed interface Opening {
    data object Busy : Opening
    data class Ready(val session: Session) : Opening
    /** The payments are still on the phone, but cannot be read without their key. */
    data object KeyLost : Opening
    /** Something else went wrong, perhaps only for a moment. Nothing was changed, and trying again may work. */
    data object Failed : Opening
}

/** Creates the shared objects in one place. There are only a few, so no library is needed for it. */
class ReadMoneyApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val vault by lazy { Vault(this) }
    private val settings by lazy { Settings(PreferenceDataStoreFactory.create { preferencesDataStoreFile("settings") }) }
    private val lock = Mutex()
    private val messageCheck by lazy { MessageCheck(PastMessages(this), { AlertListener.isConnected.value }, ::lookAtAlerts, SystemClock::elapsedRealtime) }
    private val state = MutableStateFlow<Opening>(Opening.Busy)
    val opening: StateFlow<Opening> = state.asStateFlow()

    /** Alerts wait here until the payments are open, and are handled one at a time in the order they came. */
    private val waiting = Channel<Waiting>(1_000, BufferOverflow.DROP_OLDEST)
    private val allowed = MutableStateFlow<Boolean?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val alertAccess: StateFlow<AlertAccess?> = combine(allowed, AlertListener.isConnected, ::Pair).transformLatest { (allowed, connected) ->
        when {
            // A running service proves that access is on. The setting itself can be written a little later.
            connected -> emit(AlertAccess.ON)
            allowed == null -> {}
            !allowed -> emit(AlertAccess.OFF)
            else -> {
                // Android needs a moment to start the service. If it does not, it is asked once before you are told.
                delay(CONNECTING)
                // If you just took access away, this starts over with "off".
                checkAlertAccess()
                AlertListener.reconnect(this@ReadMoneyApp)
                delay(CONNECTING)
                emit(AlertAccess.STOPPED)
            }
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    override fun onCreate() {
        super.onCreate()
        checkAlertAccess()
        MessageCheckWorker.schedule(this)
        scope.launch { lock.withLock { open() } }
        scope.launch {
            for (next in waiting) {
                val session = opening.filterIsInstance<Opening.Ready>().first().session
                // Only the kind of failure is logged. A message could contain alert text.
                runCatching { next.incoming?.let { session.repository.capture.receive(it) } }.onFailure { Log.w("ReadMoney", "An alert was not handled: ${it.javaClass.simpleName}") }
                next.done?.complete(Unit)
            }
        }
    }

    /** Looks whether notification access is on and the service still runs. Android does not tell when you change access. */
    fun checkAlertAccess() {
        AlertListener.check()
        allowed.value = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)
    }

    fun receive(incoming: Incoming) {
        waiting.trySend(Waiting(incoming))
    }

    /** Looks for payments that did not record themselves. Returns how many were added, or null when there is nothing to look at. */
    suspend fun checkForMissed(always: Boolean = true): Int? {
        checkAlertAccess()
        // In the background the payments may still be opening.
        val session = (opening.first { it != Opening.Busy } as? Opening.Ready)?.session ?: return 0
        return messageCheck.run(session.repository, session.settings, always)
    }

    /** The same without waiting for it, for when you come back. */
    fun checkSoon() {
        scope.launch { runCatching { checkForMissed(always = false) }.onFailure { Log.w("ReadMoney", "Checking messages failed: ${it.javaClass.simpleName}") } }
    }

    private suspend fun lookAtAlerts() {
        val done = CompletableDeferred<Unit>()
        AlertListener.lookAgain()
        waiting.send(Waiting(done = done))
        withTimeout(CHECKING) { done.await() }
    }

    fun alertsConnected(connected: Boolean) {
        checkAlertAccess()
        scope.launch { settings.setAlertsStoppedAt(if (connected) null else Instant.now()) }
    }

    fun tryAgain() {
        state.value = Opening.Busy
        scope.launch { lock.withLock { open() } }
    }

    private suspend fun open() {
        state.value = try {
            val key = vault.databaseKey(databaseExists = getDatabasePath(ReadMoneyDatabase.FILE).exists())
            val repository = Repository(ReadMoneyDatabase.open(this, key), Clock.systemDefaultZone(), SampleData.clock)
            repository.prepare()
            Opening.Ready(Session(repository, settings, alertAccess))
        } catch (_: KeyLostException) {
            Opening.KeyLost
        } catch (_: Exception) {
            Opening.Failed
        }
    }

    /** Runs on its own, because the screen that asked for it closes first. */
    fun startDeletingEverything() {
        scope.launch { deleteEverything() }
    }

    /** Erases the database, its key, the settings and temporary files, then starts empty. */
    suspend fun deleteEverything() = withContext(scope.coroutineContext) {
        lock.withLock {
            val session = (state.value as? Opening.Ready)?.session
            state.value = Opening.Busy
            session?.end()
            deleteDatabase(ReadMoneyDatabase.FILE)
            vault.destroy()
            settings.clear()
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            open()
        }
    }

    /** An alert to handle, or a mark that tells when everything before it is handled. */
    private class Waiting(val incoming: Incoming? = null, val done: CompletableDeferred<Unit>? = null)

    private companion object {
        const val CHECKING = 10_000L
        const val CONNECTING = 4_000L
    }
}
