package me.amitportfolio.readmoney.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.ui.NavDisplay
import java.time.LocalDate
import kotlinx.serialization.Serializable
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.ScreenStates
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.Direction
import me.amitportfolio.readmoney.core.Filter
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.Period
import me.amitportfolio.readmoney.ui.accounts.AccountsScreen
import me.amitportfolio.readmoney.ui.accounts.SourceScreen
import me.amitportfolio.readmoney.ui.alerts.PastPaymentsScreen
import me.amitportfolio.readmoney.ui.alerts.ReviewScreen
import me.amitportfolio.readmoney.ui.alerts.SetupScreen
import me.amitportfolio.readmoney.ui.alerts.SourcesScreen
import me.amitportfolio.readmoney.ui.components.BAR_HEIGHT
import me.amitportfolio.readmoney.ui.components.BAR_MARGIN
import me.amitportfolio.readmoney.ui.components.FloatingBar
import me.amitportfolio.readmoney.ui.components.LocalDrawn
import me.amitportfolio.readmoney.ui.components.LocalMessages
import me.amitportfolio.readmoney.ui.components.MessageHost
import me.amitportfolio.readmoney.ui.components.Messages
import me.amitportfolio.readmoney.ui.components.SideRail
import me.amitportfolio.readmoney.ui.components.TabItem
import me.amitportfolio.readmoney.ui.home.HomeScreen
import me.amitportfolio.readmoney.ui.payments.PaymentFormScreen
import me.amitportfolio.readmoney.ui.payments.PaymentScreen
import me.amitportfolio.readmoney.ui.payments.PaymentsScreen
import me.amitportfolio.readmoney.ui.payments.SearchScreen
import me.amitportfolio.readmoney.ui.reports.CategoryScreen
import me.amitportfolio.readmoney.ui.reports.ReportsScreen
import me.amitportfolio.readmoney.ui.settings.AccountFormScreen
import me.amitportfolio.readmoney.ui.settings.AccountListScreen
import me.amitportfolio.readmoney.ui.settings.BackupScreen
import me.amitportfolio.readmoney.ui.settings.CategoriesScreen
import me.amitportfolio.readmoney.ui.settings.CategoryFormScreen
import me.amitportfolio.readmoney.ui.settings.LicencesScreen
import me.amitportfolio.readmoney.ui.settings.MakeBackupScreen
import me.amitportfolio.readmoney.ui.settings.RestoreScreen
import me.amitportfolio.readmoney.ui.settings.SettingsScreen
import me.amitportfolio.readmoney.ui.theme.LocalCalm
import me.amitportfolio.readmoney.ui.theme.Motion

/** A list that shows what you choose beside it, where there is room. */
sealed interface ListScreen

/** Something chosen from such a list. */
sealed interface DetailScreen

/** Every place in the app. */
@Serializable
sealed interface Screen : NavKey {
    @Serializable data object Home : Screen
    @Serializable data object Transactions : Screen, ListScreen
    @Serializable data object Reports : Screen
    @Serializable data object Accounts : Screen

    /** The payment list, opened from another screen with its filters already chosen. */
    @Serializable
    data class Payments(
        val direction: Direction = Direction.ALL, val category: String? = null, val account: String? = null, val app: PaidWith? = null, val from: String? = null, val to: String? = null,
    ) : Screen, ListScreen {
        val filter: Filter
            get() = Filter(direction, setOfNotNull(category), setOfNotNull(account), setOfNotNull(app), if (from != null && to != null) Period(LocalDate.parse(from), LocalDate.parse(to)) else null)
    }

    @Serializable data class Payment(val id: String) : Screen, DetailScreen
    @Serializable data class PaymentForm(val id: String? = null) : Screen
    @Serializable data object Search : Screen, ListScreen

    /** [from] and [to] carry over the period of the report it was opened from. */
    @Serializable data class Category(val id: String, val from: String? = null, val to: String? = null) : Screen
    @Serializable data class Source(val account: String? = null, val app: PaidWith? = null, val from: String? = null, val to: String? = null) : Screen

    @Serializable data object Setup : Screen
    @Serializable data object Sources : Screen, DetailScreen
    @Serializable data object Review : Screen
    @Serializable data object PastPayments : Screen, DetailScreen

    @Serializable data object Settings : Screen, ListScreen
    @Serializable data object Categories : Screen, DetailScreen
    @Serializable data class CategoryForm(val id: String? = null, val income: Boolean = false) : Screen
    @Serializable data object AccountList : Screen, DetailScreen
    @Serializable data class AccountForm(val id: String? = null) : Screen
    @Serializable data object Backup : Screen, DetailScreen
    @Serializable data object MakeBackup : Screen, DetailScreen
    @Serializable data class Restore(val file: String) : Screen, DetailScreen
    @Serializable data object Licences : Screen, DetailScreen
}

class Navigator(private val stacks: List<NavBackStack<NavKey>>, private val tab: () -> Int, private val setTab: (Int) -> Unit, private val isFromList: Boolean = false) {
    private val stack get() = stacks[tab()]

    /** For a list with its details beside it: another choice takes the place of the last one. */
    val fromList: Navigator by lazy { if (isFromList) this else Navigator(stacks, tab, setTab, isFromList = true) }

    /** What is shown beside the list, if this is a list with room beside it. */
    val chosen: Screen? get() = if (!isFromList) null else stack.getOrNull(stack.indexOfLast { it is ListScreen } + 1) as? Screen

    fun open(screen: Screen) {
        if (isFromList && screen is DetailScreen) while (stack.size > 1 && stack.last() !is ListScreen) stack.removeAt(stack.lastIndex)
        stack.remove(screen)
        stack.add(screen)
    }

    /** Back from a main tab goes to Home, as Android expects. Back in a list also closes the details beside it. */
    fun back() {
        if (isFromList) while (stack.size > 1 && stack.last() !is ListScreen) stack.removeAt(stack.lastIndex)
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else setTab(0)
    }

    fun select(index: Int) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        setTab(index)
    }
}

val LocalSession = staticCompositionLocalOf<Session> { error("No payments are open") }
val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No screens yet") }

/** A screen's ViewModel, created with the open session. */
@Composable
inline fun <reified T : ViewModel> screenModel(crossinline create: (Session) -> T): T {
    val session = LocalSession.current
    return viewModel { create(session) }
}

private val tabs = listOf(
    TabItem("Home", R.drawable.ic_home), TabItem("Transactions", R.drawable.ic_list), TabItem("Reports", R.drawable.ic_chart), TabItem("Accounts", R.drawable.ic_bank),
)

@Composable
fun AppShell(session: Session) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val stacks = listOf<NavBackStack<NavKey>>(rememberNavBackStack(Screen.Home), rememberNavBackStack(Screen.Transactions), rememberNavBackStack(Screen.Reports), rememberNavBackStack(Screen.Accounts))
    val navigator = remember(stacks[0]) { Navigator(stacks, { tab }, { tab = it }) }
    val messages = remember { Messages() }
    val screens = viewModel(key = session.id) { ScreenStates() }
    // With Android's "Remove animations" on, screens only fade.
    val calm = LocalCalm.current
    val window = with(LocalWindowInfo.current.containerDpSize) { WindowShape(width, height) }

    CompositionLocalProvider(LocalSession provides session, LocalNavigator provides navigator, LocalMessages provides messages, LocalViewModelStoreOwner provides screens, LocalWindow provides window, LocalDrawn provides screens.drawn) {
        val systemBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // Close to the system bar, and never on the very edge of the screen.
        val belowBar = maxOf(systemBar + 8.dp, 12.dp)
        val bottomSpace = if (window.hasRail) 24.dp else BAR_HEIGHT + belowBar + 16.dp
        val provider = entryProvider<NavKey> {
            entry<Screen.Home> { MainTab { HomeScreen() } }
            entry<Screen.Transactions>(metadata = role(Role.LIST)) { MainTab { PaymentsScreen(null) } }
            entry<Screen.Reports> { MainTab { ReportsScreen() } }
            entry<Screen.Accounts> { MainTab { AccountsScreen() } }
            entry<Screen.Payments>(metadata = role(Role.LIST)) { PaymentsScreen(it.filter) }
            entry<Screen.Payment>(metadata = role(Role.DETAIL)) { PaymentScreen(it.id) }
            entry<Screen.PaymentForm>(metadata = role(Role.FORM)) { PaymentFormScreen(it.id) }
            entry<Screen.Search>(metadata = role(Role.LIST)) { SearchScreen() }
            entry<Screen.Category> { CategoryScreen(it) }
            entry<Screen.Source> { SourceScreen(it) }
            entry<Screen.Setup> { SetupScreen() }
            entry<Screen.Sources>(metadata = role(Role.DETAIL)) { SourcesScreen() }
            entry<Screen.Review> { ReviewScreen() }
            entry<Screen.PastPayments>(metadata = role(Role.DETAIL)) { PastPaymentsScreen() }
            entry<Screen.Settings>(metadata = role(Role.LIST)) { SettingsScreen() }
            entry<Screen.Categories>(metadata = role(Role.DETAIL)) { CategoriesScreen() }
            entry<Screen.CategoryForm>(metadata = role(Role.FORM)) { CategoryFormScreen(it) }
            entry<Screen.AccountList>(metadata = role(Role.DETAIL)) { AccountListScreen() }
            entry<Screen.AccountForm>(metadata = role(Role.FORM)) { AccountFormScreen(it.id) }
            entry<Screen.Backup>(metadata = role(Role.DETAIL)) { BackupScreen() }
            entry<Screen.MakeBackup>(metadata = role(Role.DETAIL)) { MakeBackupScreen() }
            entry<Screen.Restore>(metadata = role(Role.DETAIL)) { RestoreScreen(it.file) }
            entry<Screen.Licences>(metadata = role(Role.DETAIL)) { LicencesScreen() }
        }
        // Each tab keeps its own history, scroll position and filters.
        val entries = stacks.map { stack ->
            rememberDecoratedNavEntries(stack, listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()), provider)
        }
        val onTab = stacks[tab].size == 1
        val forms = remember { mutableMapOf<Any, Animatable<Float, *>>() }
        Row(Modifier.fillMaxSize()) {
            if (window.hasRail) SideRail(tabs, tab, { navigator.select(it) }) { navigator.open(Screen.PaymentForm()) }
            // With the tabs at the side, nothing else keeps clear of the system bar below.
            val sides = if (window.hasRail) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End).union(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)))
            else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            Box(Modifier.weight(1f).fillMaxHeight().then(sides)) {
                CompositionLocalProvider(LocalTabSpace provides bottomSpace) {
                    NavDisplay(
                        entries = if (tab == 0) entries[0] else entries[0].take(1) + entries[tab],
                        modifier = Modifier.fillMaxSize(),
                        sceneStrategies = listOf(FloatingForms(window, forms), ListAndDetail(window, navigator), SinglePaneSceneStrategy()),
                        transitionSpec = { if (calm || onTab) fade() else forward() },
                        popTransitionSpec = { if (calm || onTab && stacks.all { it.size == 1 } && tab == 0) fade() else backward() },
                        predictivePopTransitionSpec = { if (calm) fade() else backward() },
                        onBack = { navigator.back() },
                    )
                }
                // It lies over the page, so the page keeps its size when the bar comes and goes.
                val floats = onTab && !window.hasRail
                SlidesUp(floats, Modifier.align(Alignment.BottomCenter)) {
                    FloatingBar(tabs, tab, { navigator.select(it) }, { navigator.open(Screen.PaymentForm()) }, belowBar)
                }
                val messageSpace by animateDpAsState(if (floats) belowBar - systemBar + BAR_HEIGHT + 8.dp else 16.dp, Motion.move(), label = "message")
                MessageHost(messages, Modifier.align(Alignment.BottomCenter).imePadding().navigationBarsPadding().padding(bottom = messageSpace), if (floats) BAR_MARGIN else 16.dp)
            }
        }
    }
}

private val LocalTabSpace = compositionLocalOf { 24.dp }

/** One of the four main tabs, with room at its end for the floating bar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainTab(content: @Composable () -> Unit) {
    val space = LocalTabSpace.current
    val covered = with(LocalDensity.current) { space.toPx() }
    CompositionLocalProvider(LocalBottomSpace provides space, LocalBringIntoViewSpec provides remember(covered) { ClearOfTheBar(covered) }, content = content)
}

/** Moving through a page with a keyboard scrolls each thing to where it can be seen, and not behind the bar. */
@OptIn(ExperimentalFoundationApi::class)
private class ClearOfTheBar(private val covered: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val past = offset + size - (containerSize - covered)
        return when {
            offset < 0 -> offset
            past > 0 -> minOf(past, offset)
            else -> 0f
        }
    }
}

@Composable
private fun SlidesUp(visible: Boolean, modifier: Modifier, content: @Composable () -> Unit) =
    AnimatedVisibility(visible, modifier, enter = slideInVertically(Motion.move()) { it }, exit = slideOutVertically(Motion.leave()) { it }) { content() }

private fun fade(): ContentTransform = fadeIn(Motion.feedback()) togetherWith fadeOut(Motion.feedback())

/** The new screen slides over the old one, which stays in view until then. Back is the exact reverse. */
private fun forward(): ContentTransform = slideInHorizontally(Motion.screen()) { it } togetherWith fadeOut(Motion.screen(), targetAlpha = 0.99f)

private fun backward(): ContentTransform = EnterTransition.None togetherWith slideOutHorizontally(Motion.screen()) { it }
