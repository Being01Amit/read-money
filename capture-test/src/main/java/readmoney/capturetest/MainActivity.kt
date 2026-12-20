package readmoney.capturetest

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.app.NotificationManagerCompat

class MainActivity : ComponentActivity() {
    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store.get(this)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(topBar = {
                    PrimaryTabRow(tab, Modifier.statusBarsPadding()) {
                        listOf("Setup", "Alerts", "Results").forEachIndexed { i, name ->
                            Tab(tab == i, { tab = i }, text = { Text(name) })
                        }
                    }
                }) { padding ->
                    val modifier = Modifier.padding(padding)
                    when (tab) {
                        // Reading "resumes" here re-checks access after you return from system settings.
                        0 -> SetupScreen(store, hasAccess(resumes), ::openAccess, ::openBattery, modifier)
                        1 -> AlertsScreen(store, modifier)
                        else -> ResultsScreen(store, modifier)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumes++
    }

    @Suppress("UNUSED_PARAMETER")
    private fun hasAccess(check: Int) = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)

    private fun openAccess() {
        val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        val detail = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, AlertListener.component(this).flattenToString())
        } else list
        openFirst(detail, list)
    }

    private fun openBattery() = openFirst(
        // Samsung's "Never sleeping apps" list, as documented on its developer site.
        Intent("com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY").setPackage("com.samsung.android.lool").putExtra("activity_type", 2),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
    )

    private fun openFirst(vararg options: Intent) {
        for (intent in options) {
            try {
                startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }
}
