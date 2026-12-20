package me.amitportfolio.readmoney.alerts

import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.amitportfolio.readmoney.AlertAccess
import me.amitportfolio.readmoney.ReadMoneyApp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Android's side of reading alerts: access, the connection, and starting again after a stop. */
@RunWith(AndroidJUnit4::class)
class AlertListenerTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as ReadMoneyApp
    private val service = AlertListener.component(app).flattenToString()

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }

    private fun wait(access: AlertAccess) = runBlocking { withTimeout(15_000) { app.alertAccess.first { it == access } } }

    private fun allow() {
        shell("cmd notification allow_listener $service")
        wait(AlertAccess.ON)
    }

    @Before @After fun takeAccessBack() {
        app.packageManager.setComponentEnabledSetting(AlertListener.component(app), PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
        shell("cmd notification disallow_listener $service")
        runBlocking {
            withTimeout(15_000) {
                while (app.alertAccess.value != AlertAccess.OFF) {
                    app.checkAlertAccess()
                    delay(200)
                }
            }
        }
    }

    @Test fun reconnectingKeepsAccessAndAWorkingService() {
        allow()
        AlertListener.reconnect(app)
        Thread.sleep(3_000)
        app.checkAlertAccess()
        assertTrue(AlertListener.isConnected.value)
        assertTrue(app.packageName in NotificationManagerCompat.getEnabledListenerPackages(app))
        assertEquals(AlertAccess.ON, app.alertAccess.value)
    }

    /** Android does not tell the app when it ends the service this way. The app finds out when it is opened. */
    @Test fun aServiceThatWasEndedIsNoticedAndAccessStartsItAgain() {
        allow()
        app.packageManager.setComponentEnabledSetting(AlertListener.component(app), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        runBlocking {
            withTimeout(15_000) {
                while (AlertListener.isConnected.value) {
                    delay(500)
                    app.checkAlertAccess()
                }
            }
        }
        // Stock Android forgets a service that was turned off, so you are told it stopped. Some phones, such as Huawei's,
        // keep it, and the app's own restart brings it back.
        runBlocking {
            withTimeout(15_000) {
                while (app.alertAccess.value != AlertAccess.STOPPED && !AlertListener.isConnected.value) delay(200)
            }
        }
        takeAccessBack()
        allow()
    }
}
