package me.amitportfolio.readmoney

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.amitportfolio.readmoney.ui.AppShell
import me.amitportfolio.readmoney.ui.components.ConfirmDialog
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.OpeningMark
import me.amitportfolio.readmoney.ui.theme.ReadMoneyTheme
import me.amitportfolio.readmoney.ui.theme.colours

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // You may be coming back from the phone's settings.
        (application as ReadMoneyApp).checkAlertAccess()
        // A payment made while you were away may not have recorded itself.
        (application as ReadMoneyApp).checkSoon()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The real app keeps payments out of screenshots and the recent-apps view. The sample app has nothing to hide.
        if (!BuildConfig.DEBUG) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        val app = application as ReadMoneyApp
        setContent {
            ReadMoneyTheme {
                val opening by app.opening.collectAsStateWithLifecycle()
                var erasing by rememberSaveable { mutableStateOf(false) }
                Box(Modifier.fillMaxSize().background(colours.page)) {
                    when (val now = opening) {
                        Opening.Busy -> OpeningMark()
                        is Opening.Ready -> key(now.session) { AppShell(now.session) }
                        Opening.KeyLost -> Problem(
                            "Your payments can't be opened",
                            "The key that unlocks them is missing from this phone, so nobody can read them. Start again, then restore your last backup under Settings.",
                            "Erase and start again",
                        ) { erasing = true }
                        Opening.Failed -> Problem("Your payments didn't open", "Nothing was changed. This can pass by itself, for example after restarting the phone.", "Try again") { app.tryAgain() }
                    }
                    if (erasing) {
                        ConfirmDialog(
                            "Erase and start again?", "The unreadable payments are removed from this phone. Backup files you saved elsewhere stay where they are. This cannot be undone.",
                            "Erase", { erasing = false; app.startDeletingEverything() }, { erasing = false }, danger = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.Problem(title: String, text: String, button: String, onClick: () -> Unit) {
    Box(Modifier.align(Alignment.Center).safeDrawingPadding()) { EmptyState(R.drawable.ic_lock, title, text, button, onClick) }
}
