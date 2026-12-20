package me.amitportfolio.readmoney.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.amitportfolio.readmoney.Opening
import me.amitportfolio.readmoney.ReadMoneyApp
import me.amitportfolio.readmoney.SampleData
import me.amitportfolio.readmoney.ui.components.DrawOnce
import me.amitportfolio.readmoney.ui.components.Drawn
import me.amitportfolio.readmoney.ui.components.LocalDraw
import me.amitportfolio.readmoney.ui.components.LocalDrawn
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.theme.ReadMoneyTheme
import me.amitportfolio.readmoney.ui.theme.Type
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app in windows of other sizes. The sizes are pretended, so the phone's own settings are never touched. */
@RunWith(AndroidJUnit4::class)
class LayoutsTest {
    @get:Rule val app = createAndroidComposeRule<ComponentActivity>()
    /** The pretended window has its own density, so that it fits on the screen. */
    private var density = 1f
    private var size by mutableStateOf(DpSize(1280.dp, 800.dp))
    private var textScale = 1f

    @Composable
    private fun Window(content: @Composable () -> Unit) = DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
        val px = with(LocalDensity.current) { IntSize(size.width.roundToPx(), size.height.roundToPx()) }
        density = LocalDensity.current.density
        val info = object : WindowInfo {
            override val isWindowFocused = true
            override val containerSize = px
            override val containerDpSize = size
        }
        CompositionLocalProvider(LocalWindowInfo provides info, LocalDensity provides Density(LocalDensity.current.density, textScale)) { ReadMoneyTheme(dark = false, content = content) }
    }

    private fun start(width: Int, height: Int) {
        size = DpSize(width.dp, height.dp)
        val session = runBlocking { (app.activity.application as ReadMoneyApp).opening.filterIsInstance<Opening.Ready>().first().session }
        runBlocking { session.replaceWith(SampleData.snapshot(app.activity)) }
        app.setContent { Window { AppShell(session) } }
        see("₹30,380")
    }

    private fun see(text: String) = app.waitUntil(8_000) { app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun shows(text: String) = app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun tap(text: String) { see(text); app.onAllNodesWithText(text).onFirst().performClick(); app.waitForIdle() }
    private fun tab(name: String) { app.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick(); app.waitForIdle() }

    @Test fun aWideWindowShowsFiltersListAndDetailsTogether() {
        start(1280, 800)
        tab("Transactions")
        see("Nothing chosen yet")
        tap("Home Needs")
        see("Yesterday, Monday 14 December 2026, 19:20")
        // The list is still there, with the chosen row marked, and leads back by itself.
        app.onNode(hasText("Home Needs") and hasText("₹1,875") and isSelected()).assertIsDisplayed()
        assertEquals(0, app.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().size)
        tap("NTB")
        see("Today, Tuesday 15 December 2026, 14:10")
        tap("HDFC Bank")
        see("20 payments")
        see("₹40,074 spent")
    }

    @Test fun aNarrowerWindowKeepsWhatYouChose() {
        start(1280, 800)
        tab("Transactions")
        tap("HDFC Bank")
        see("20 payments")
        tap("Highway Fuels")
        see("Saturday 12 December 2026, 18:40")
        size = DpSize(640.dp, 800.dp)
        app.waitForIdle()
        see("Saturday 12 December 2026, 18:40")
        assertTrue("only the details are shown", !shows("20 payments"))
        app.onNodeWithContentDescription("Back").performClick()
        see("20 payments")
        app.onNode(hasContentDescription("Remove filter: HDFC Bank")).assertIsDisplayed()
        size = DpSize(400.dp, 800.dp)
        app.waitForIdle()
        see("20 payments")
        app.onNodeWithContentDescription("Add payment").assertIsDisplayed()
    }

    @Test fun banksAndAppsStandSideBySide() {
        start(960, 800)
        tab("Accounts")
        see("Used most: Kotak Bank")
        see("Used most: Google Pay")
        size = DpSize(400.dp, 800.dp)
        app.waitForIdle()
        see("Used most: Kotak Bank")
        assertTrue("apps are on their own tab", !shows("Used most: Google Pay"))
    }

    @Test fun paymentsToReviewCanBeTakenInAnyOrder() {
        start(1280, 800)
        tap("Review")
        see("What was this for?")
        tap("NTB")
        see("What shop is this?")
        tap("Priya S.")
        see("What was this for?")
    }

    @Test fun settingsOpenBesideTheirList() {
        start(1280, 800)
        app.onNodeWithContentDescription("Settings").performClick()
        tap("Backup and data")
        see("Delete everything")
        app.onNodeWithText("Licences").performScrollTo().performClick()
        see("SQLCipher")
        assertTrue("another choice takes the place of the last", !shows("Delete everything"))
        app.onNodeWithContentDescription("Back").performClick()
        see("₹30,380")
    }

    @Test fun reportsCompareTheMonthAsItAddsUp() {
        start(400, 800)
        tab("Reports")
        see("₹30,380 by 15 December, ₹688 more than by 15 November")
        app.onNodeWithText("Adding up over the month").performScrollTo().assertIsDisplayed()
        tap("Week")
        see("₹3,060")
        assertTrue("only a month adds up like this", !shows("Adding up over the month"))
    }

    @Test fun pullingDownSaysWhatItFound() {
        start(400, 800)
        app.onNode(hasText("Spent, 1–15 December") and hasText("₹30,380")).performTouchInput { swipeDown(startY = 0f, endY = 1_200f, durationMillis = 400) }
        app.waitUntil(8_000) { shows("Up to date") || shows("Payment alerts and bank text checking are both off") }
    }

    private fun box(label: String) = app.onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot
    private fun barTop() = box("Add payment").top

    @Test fun thePlusOpensTheFormFromEveryTab() {
        start(400, 800)
        for (name in listOf("Home", "Transactions", "Reports", "Accounts")) {
            tab(name)
            app.onNodeWithContentDescription("Add payment").performClick()
            see("Save")
            assertEquals("the bar is gone while the form is open", 0, app.onAllNodesWithContentDescription("Add payment").fetchSemanticsNodes().size)
            app.onNodeWithContentDescription("Close").performClick()
            app.waitUntil(8_000) { app.onAllNodesWithContentDescription("Add payment").fetchSemanticsNodes().isNotEmpty() }
        }
    }

    private fun namesAreWhole() {
        val least = 47.5f * density
        for (name in listOf("Home", "Transactions", "Reports", "Accounts")) {
            val text = app.onNode(hasText(name) and hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)), useUnmergedTree = true).fetchSemanticsNode()
            val drawn = mutableListOf<TextLayoutResult>()
            text.config[SemanticsActions.GetTextLayoutResult].action!!(drawn)
            // Its own flag for overflow also reports text that simply has room to spare.
            val line = drawn.single()
            assertTrue("$name is cut at ${size.width} with text at $textScale", !line.isLineEllipsized(0) && line.multiParagraph.maxIntrinsicWidth <= line.multiParagraph.width + 0.5f)
            val tab = app.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).fetchSemanticsNode().size
            assertTrue("$name is ${tab.width} x ${tab.height}", tab.width >= least && tab.height >= least)
            // The ends of a tab are round, so a name without space beside it loses its first and last letter.
            assertTrue("$name touches the ends of its tab", tab.width - line.multiParagraph.maxIntrinsicWidth >= 8 * density)
        }
    }

    @Test fun noTabNameIsCutOnASmallPhone() {
        start(360, 700)
        namesAreWhole()
        size = DpSize(320.dp, 640.dp)
        app.waitForIdle()
        namesAreWhole()
    }

    @Test fun noTabNameIsCutWithLargeText() {
        textScale = 2f
        start(360, 700)
        namesAreWhole()
        size = DpSize(320.dp, 640.dp)
        app.waitForIdle()
        namesAreWhole()
    }

    @Test fun theEndOfEachTabScrollsClearOfTheBar() {
        start(400, 800)
        for ((name, last) in listOf("Home" to "Most money: HDFC Bank", "Reports" to "Refunds are subtracted.", "Accounts" to "Refunds are subtracted.", "Transactions" to null)) {
            tab(name)
            val list = app.onAllNodes(hasScrollAction()).onFirst()
            repeat(if (last == null) 25 else 8) { list.performTouchInput { swipeUp(durationMillis = 100) } }
            app.waitForIdle()
            val end = if (last != null) app.onNodeWithText(last, substring = true, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.bottom
            else app.onAllNodes(hasClickAction() and hasText("₹", substring = true)).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
            assertTrue("$name ends at $end, under the bar at ${barTop()}", end <= barTop())
        }
    }

    @Test fun aMessageSitsJustAboveTheBar() {
        start(400, 800)
        app.onNode(hasText("Spent, 1–15 December") and hasText("₹30,380")).performTouchInput { swipeDown(startY = 0f, endY = 1_200f, durationMillis = 400) }
        val message = hasText("Up to date") or hasText("Payment alerts and bank text checking are both off")
        app.waitUntil(8_000) { app.onAllNodes(message).fetchSemanticsNodes().isNotEmpty() }
        val shown = app.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion) and hasAnyDescendant(message), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val gap = (barTop() - shown.bottom) / density
        assertTrue("the gap is $gap dp", gap in 6f..10f)
    }

    @Test fun aChartDrawsItselfOnlyTheFirstTime() {
        app.mainClock.autoAdvance = false
        val drawn = Drawn()
        var shown by mutableStateOf(true)
        var part = -1f
        app.setContent {
            ReadMoneyTheme {
                CompositionLocalProvider(LocalDrawn provides drawn) {
                    if (shown) DrawOnce("chart") { val now = LocalDraw.current; part = now(); Words("₹30,380", Type.amountHero) }
                }
            }
        }
        // The amount is complete from the first moment, whatever the bars are doing.
        app.onNodeWithText("₹30,380").assertIsDisplayed()
        app.waitUntil(5_000) { app.mainClock.advanceTimeByFrame(); part > 0f }
        assertTrue("still drawing at $part", part < 1f)
        app.mainClock.advanceTimeBy(600)
        assertEquals(1f, part)
        shown = false
        app.mainClock.advanceTimeBy(100)
        part = -1f
        shown = true
        app.mainClock.advanceTimeByFrame()
        app.mainClock.advanceTimeByFrame()
        assertEquals("finished from the start", 1f, part)
    }

    @Test fun everythingInAWideWindowHasANameAndIsLargeEnough() {
        start(1280, 800)
        val least = 47.5f * density
        for (name in listOf("Home", "Transactions", "Reports", "Accounts")) {
            tab(name)
            app.waitForIdle()
            val problems = app.onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull { node ->
                val words = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
                val width = maxOf(node.touchBoundsInRoot.width, node.size.width.toFloat())
                val height = maxOf(node.touchBoundsInRoot.height, node.size.height.toFloat())
                "$name: $words is ${width.toInt()} x ${height.toInt()}".takeIf { words.isEmpty() || width < least || height < least }
            }
            assertTrue(problems.joinToString("\n"), problems.isEmpty())
        }
    }
}
