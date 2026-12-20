package me.amitportfolio.readmoney.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.amitportfolio.readmoney.MainActivity
import me.amitportfolio.readmoney.Opening
import me.amitportfolio.readmoney.ReadMoneyApp
import me.amitportfolio.readmoney.SampleData
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.data.BackupNotReadable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The main journeys of the design, on the made-up ledger. */
@RunWith(AndroidJUnit4::class)
class JourneysTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private val application get() = app.activity.application as ReadMoneyApp
    private fun session(): Session = runBlocking { application.opening.filterIsInstance<Opening.Ready>().first().session }

    @Before fun load() {
        runBlocking { session().replaceWith(SampleData.snapshot(app.activity)) }
        see("₹30,380")
    }

    // Short words for what a person does

    private fun see(text: String) {
        app.waitUntil(8_000) { app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        app.onAllNodesWithText(text).onFirst().assertIsDisplayed()
    }

    private fun gone(text: String) = app.waitUntil(8_000) { app.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }

    private fun tap(text: String) {
        app.waitUntil(8_000) { app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        app.onAllNodesWithText(text).onFirst().performClick()
    }

    /** Scrolls to it first, for what may be below the edge of the screen. The test scrolls no further than the edge, where the floating bar lies on top, so it presses the row itself. */
    private fun find(text: String) {
        app.waitUntil(8_000) { app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        app.onAllNodesWithText(text).onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
    }

    /** After typing, the keyboard is still sliding in and moves the buttons. This presses the button itself, and not a place on the screen. */
    private fun press(text: String) = app.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)

    private fun tapLabel(label: String) = app.onNodeWithContentDescription(label).performClick()
    private fun tab(name: String) = app.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab)).performClick()

    @Test fun addAPaymentAndUndoIt() {
        tapLabel("Add payment")
        tap("Save")
        see("Enter an amount above zero")
        tap("6")
        tap("0")
        see("₹60")
        tap("Food and drink")
        tap("Save")
        see("₹60 added")
        see("₹30,440")
        tap("Undo")
        see("₹30,380")
    }

    @Test fun movingMoneyNeedsTwoAccountsAndIsNotSpending() {
        tapLabel("Add payment")
        tap("5")
        tap("Moved")
        tap("Save")
        app.onNodeWithText("Choose two different accounts to move money between").performScrollTo().assertIsDisplayed()
        app.onNodeWithText("Choose an account").performScrollTo().performClick()
        tap("HDFC Bank, 1190")
        tap("Save")
        see("₹5 added")
        see("₹30,380")
    }

    @Test fun leavingAHalfFilledFormAsksFirst() {
        tapLabel("Add payment")
        tap("7")
        tapLabel("Close")
        see("Discard this payment?")
        tap("Cancel")
        see("₹7")
        tapLabel("Close")
        tap("Discard")
        see("3 payments to review")
    }

    @Test fun changeACategoryAndUndoIt() {
        tab("Transactions")
        app.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).performScrollToNode(hasText("Highway Fuels"))
        tap("Highway Fuels")
        tap("Travel")
        tap("Bills")
        see("Use this every time?")
        tap("Only this payment")
        see("Saved under Bills")
        see("Bills")
        tap("Undo")
        see("Travel")
        gone("Bills")
    }

    @Test fun aCategoryCanBeRememberedForAShop() = runBlocking {
        val repository = session().repository
        find("Priya S.")
        find("Uncategorised")
        tap("Groceries")
        tap("From now on")
        see("Saved under Groceries")
        val shop = repository.recent(20).first().first { it.merchantName == "Priya S." }.merchantId!!
        app.waitUntil(5_000) { runBlocking { repository.usualCategory(shop) } == "groceries" }
        tap("Undo")
        app.waitUntil(5_000) { runBlocking { repository.usualCategory(shop) } == null }
    }

    @Test fun clearThreePaymentsToReview() {
        see("3 payments to review")
        tap("Review")
        see("Review 1 of 3")
        see("What was this for?")
        tap("Food and drink")
        tap("Confirm")
        tap("Only this payment")
        see("Review 2 of 3")
        see("What shop is this?")
        app.onNode(hasSetTextAction()).performTextInput("New Town Bakery")
        press("Confirm")
        see("Is this one payment or two?")
        tap("Same payment, count once")
        see("All caught up")
        tap("Back to Home")
        see("New Town Bakery")
        see("₹30,380")
        gone("3 payments to review")
    }

    @Test fun whileAccessIsOffHomeSaysSoAndOffersSetup() {
        assumeTrue(app.activity.packageName !in NotificationManagerCompat.getEnabledListenerPackages(app.activity))
        see("Payments are not being recorded. Read Money can’t see your payment alerts.")
        tap("Turn on")
        see("Your payments, recorded for you")
        tap("Start setup")
        see("Let Read Money see alerts")
        tap("Skip for now")
        see("Choose where alerts come from")
        app.onNode(hasText("Continue", substring = true)).performClick()
        tap("Finish setup")
        see("₹30,380")
    }

    @Test fun theRealDateIsUsedUnlessTheSampleIsLoaded() = runBlocking {
        assertEquals(java.time.LocalDate.of(2026, 12, 15), session().repository.today)
        application.deleteEverything()
        assertEquals(java.time.LocalDate.now(), session().repository.today)
        session().replaceWith(SampleData.snapshot(app.activity))
        assertEquals(java.time.LocalDate.of(2026, 12, 15), session().repository.today)
    }

    @Test fun deleteAPaymentAndUndoIt() {
        tab("Transactions")
        tap("NTB")
        tapLabel("Delete")
        see("NTB, ₹335 deleted")
        gone("NTB")
        tap("Undo")
        see("NTB")
    }

    @Test fun filterCombineAndClear() {
        tab("Transactions")
        app.onNode(hasContentDescription("Filter by category")).performClick()
        app.onNodeWithText("Choose one to continue").assertIsNotEnabled()
        tap("Groceries")
        tap("Show 14 payments")
        see("14 payments")
        app.onNode(hasContentDescription("Filter by app")).performClick()
        tap("Samsung Pay")
        tap("Show 0 payments")
        see("Nothing matches these filters")
        tap("Clear filters")
        see("NTB")
    }

    @Test fun aNewWindowStartsFreshAndTurningThePhoneDoesNot() {
        tab("Transactions")
        tap("Money in")
        gone("NTB")
        app.activityRule.scenario.recreate()
        see("Transactions")
        gone("NTB")
        app.activityRule.scenario.close()
        androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
            tab("Transactions")
            see("NTB")
        }
    }

    @Test fun reportsFollowTheChosenPeriod() {
        tab("Reports")
        see("₹688 more than 1–15 November")
        tap("Week")
        see("₹3,060")
        see("₹1,475 more than last Monday and Tuesday")
        tap("Day")
        see("₹1,220 less than yesterday")
        tap("Month")
        tapLabel("Earlier")
        see("November 2026")
        see("Nothing was recorded in October to compare with")
        tapLabel("Later")
        see("1–15 December 2026")
    }

    @Test fun reportForChosenDates() {
        tab("Reports")
        tap("Custom")
        app.onNodeWithText("Choose a day to continue").assertIsNotEnabled()
        tapLabel("Tuesday 1 December")
        tapLabel("Thursday 10 December")
        see("1–10 December, 10 days")
        tap("Show report")
        see("₹23,155")
        see("₹14,810 more than 21–30 November")
    }

    @Test fun compareBanksThenAppsAndOpenOne() {
        tab("Accounts")
        see("Used most: Kotak Bank")
        see("Most money: HDFC Bank")
        tap("Payment apps")
        see("Used most: Google Pay")
        tap("Most money: Samsung Pay")
        see("₹7,594")
        app.onNodeWithText("See 5 payments").performScrollTo().performClick()
        see("5 payments, 1–15 December")
        see("₹8,393")
    }

    @Test fun searchByShopAndByAmount() {
        tapLabel("Search")
        app.onNode(hasSetTextAction()).performTextInput("green leaf")
        see("10 payments")
        tapLabel("Clear search")
        app.onNode(hasSetTextAction()).performTextInput("12,652")
        see("Nothing found")
    }

    @Test fun addACategoryOnlyOnce() {
        tapLabel("Settings")
        tap("Categories")
        tap("New category")
        app.onNode(hasSetTextAction()).performTextInput("Groceries")
        tapLabel("Pets")
        press("Save category")
        see("This name is already used")
        app.onNode(hasSetTextAction()).performTextInput(" for pets")
        press("Save category")
        see("Groceries for pets")
    }

    @Test fun backUpDeleteEverythingAndRestore() = runBlocking {
        val password = "a long password".toCharArray()
        val before = session()
        val file = before.backUp(password)
        application.deleteEverything()
        val after = session()
        assertNotSame(before, after)
        assertEquals(0, after.repository.paymentCount().first())
        see("No spending yet")
        assertThrows(BackupNotReadable::class.java) { runBlocking { after.readBackup(file, "a wrong password".toCharArray()) } }
        after.replaceWith(after.readBackup(file, password))
        see("₹30,380")
    }

    @Test fun everythingYouCanTapIsLargeEnoughAndHasAName() {
        val problems = mutableListOf<String>()
        fun check(screen: String) {
            app.waitForIdle()
            val least = with(app.density) { 47.5.dp.toPx() }
            for (node in app.onAllNodes(hasClickAction()).fetchSemanticsNodes()) {
                val box = node.touchBoundsInRoot
                val name = nameOf(node)
                // The tap area can be larger than what is drawn. Rows out of view have no tap area yet, so their own size counts.
                val width = maxOf(box.width, node.size.width.toFloat())
                val height = maxOf(box.height, node.size.height.toFloat())
                if (name.isBlank()) problems += "$screen: no name at $box"
                if (width < least || height < least) problems += "$screen: “$name” is ${width.toInt()} x ${height.toInt()}"
            }
        }
        check("Home")
        tab("Transactions"); check("Transactions")
        app.onNode(hasContentDescription("Filter by bank")).performClick(); check("Bank filter")
        tap("HDFC Bank"); tap("Show 20 payments"); check("Filtered"); tap("Home Needs"); check("Payment")
        tapLabel("Edit"); check("Edit payment"); tapLabel("Close"); tapLabel("Back")
        tab("Reports"); see("Money in and out"); check("Reports")
        tab("Accounts"); see("Banks and cards"); check("Accounts")
        tapLabel("Settings"); check("Settings")
        tap("Alert sources"); see("Senders you allow"); check("Alert sources"); tapLabel("Back")
        tap("Find earlier payments"); see("How far back"); check("Find earlier payments"); tapLabel("Back"); tapLabel("Back")
        tab("Home"); tap("Review"); see("What was this for?"); check("Review")
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private fun nameOf(node: SemanticsNode): String {
        val own = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText)?.text, node.config.getOrNull(SemanticsActions.OnClick)?.label)
        return own.joinToString(" ")
    }
}
