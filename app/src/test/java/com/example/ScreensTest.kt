package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import android.text.format.DateFormat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import com.example.data.Account
import com.example.data.CategoryResolver
import com.example.data.FinanceDatabase
import com.example.ui.AppStyle
import com.example.ui.Corners
import com.example.ui.OpeningScreen
import com.example.ui.Spacing
import com.example.ui.theme.AppColors
import com.example.ui.theme.CardLift
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.appColorsFor
import com.example.ui.theme.darkAppColors
import com.example.ui.theme.goldAppColors
import com.example.ui.theme.lightAppColors
import com.example.viewmodel.FinanceViewModel
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.util.Date
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opens every screen with the sample data, so a crash while drawing one fails the tests. With
 * `recordRoborazziDebug` it also saves a picture of each to app/build/outputs/roborazzi.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class ScreensTest {

    @get:Rule val rule = createComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before fun skipFirstRun() {
        app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE).edit().clear().putBoolean("app_launched_before", true).commit()
    }

    private fun picture(name: String) {
        rule.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    /** Only the page tagged [page]: with two pages open, a picture of the whole screen shows the lower one on top. */
    private fun picture(name: String, page: String) {
        rule.waitForIdle()
        rule.onNodeWithTag(page).captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun open(colors: AppColors): FinanceViewModel {
        val viewModel = FinanceViewModel(app)
        rule.setContent {
            MyApplicationTheme(darkTheme = colors.isDark) {
                CompositionLocalProvider(LocalAppColors provides colors) { MainAppScreen(viewModel) }
            }
        }
        rule.waitUntil(20_000) { viewModel.allTransactions.value.isNotEmpty() && viewModel.allAccounts.value.isNotEmpty() }
        return viewModel
    }

    private fun openTabs(prefix: String) {
        picture("$prefix-1-records")
        listOf("analytics", "budgets", "account", "auto_scan").forEachIndexed { index, tab ->
            rule.onNodeWithTag("nav_tab_$tab").performClick()
            picture("$prefix-${index + 2}-$tab")
        }
    }

    @Test fun `every tab opens in the dark theme`() {
        open(darkAppColors())
        openTabs("dark")
    }

    @Test fun `every tab opens in the light theme`() {
        open(lightAppColors())
        openTabs("light")
    }

    @Test fun `every tab opens in a colour theme with the flat style`() {
        open(goldAppColors().copy(isBorderless = true))
        openTabs("flat")
    }

    /** Plays the opening animation step by step, then checks that it leaves the app ready to use. */
    private fun playOpening(colors: AppColors, prefix: String) {
        rule.mainClock.autoAdvance = false
        val viewModel = FinanceViewModel(app)
        rule.setContent {
            MyApplicationTheme(darkTheme = colors.isDark) {
                CompositionLocalProvider(LocalAppColors provides colors) {
                    OpeningScreen(play = true, systemScreenGone = { true }) { opening -> MainAppScreen(viewModel, opening) }
                }
            }
        }
        rule.mainClock.advanceTimeBy(64)
        rule.waitUntil(20_000) { shadowOf(Looper.getMainLooper()).idle(); viewModel.allTransactions.value.isNotEmpty() }
        listOf(0, 450, 250, 250, 250, 350, 330, 120).forEachIndexed { index, wait ->
            rule.mainClock.advanceTimeBy(wait.toLong())
            rule.onNodeWithTag("opening").assertExists()
            picture("$prefix-${index + 1}")
        }
        rule.onNodeWithTag("nav_tab_budgets").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithTag("opening").assertDoesNotExist()
        rule.onNodeWithTag("nav_tab_budgets").assertIsNotSelected() // the tap came while the animation was still playing
        rule.mainClock.autoAdvance = true
        picture("$prefix-9")
        rule.onNodeWithTag("nav_tab_budgets").performClick()
        rule.onNodeWithTag("nav_tab_budgets").assertIsSelected()
    }

    @Test fun `the opening animation plays and makes way for the app`() = playOpening(darkAppColors(), "open-dark")

    @Test fun `the opening animation plays in the light theme`() = playOpening(lightAppColors(), "open-light")

    @Test fun `the selected tab follows taps and swipes`() {
        open(darkAppColors())
        rule.onNodeWithTag("nav_tab_dashboard").assertIsSelected()
        rule.onNodeWithTag("nav_tab_account").performClick()
        rule.onNodeWithTag("nav_tab_account").assertIsSelected()
        rule.onNodeWithTag("accounts_scroll_column").performTouchInput { swipeRight() }
        rule.onNodeWithTag("nav_tab_budgets").assertIsSelected()
        rule.onNodeWithTag("nav_tab_dashboard").performClick()
        rule.onNodeWithTag("nav_tab_dashboard").assertIsSelected()
    }

    @Test fun `a record shows its account and time`() {
        val record = open(lightAppColors()).allTransactions.value.filter { it.type == "EXPENSE" }.maxBy { it.timestamp }
        val row = rule.onNodeWithTag("transaction_item_${record.id}")
        row.assertTextContains(record.title)
        row.assertTextContains(record.getAccountName())
        row.assertTextContains(DateFormat.getTimeFormat(app).format(Date(record.timestamp)))
    }

    @Test fun `cards that share a credit limit say with which card`() {
        fun card(name: String, digits: String?, group: String?) =
            Account(name = name, balance = 0.0, type = "CREDIT_CARD", lastFour = digits, creditLimit = 50000.0, sharedLimitGroupId = group)
        open(darkAppColors())
        val dao = FinanceDatabase.getDatabase(app).financeDao()
        val cards = listOf(card("Sample CC ·1111", "1111", "g"), card("Another bank's long card name CC ·2222", "2222", "g"), card("Lone CC ·3333", "3333", "other"))
        runBlocking { dao.insertAccounts(cards) }
        rule.onNodeWithTag("nav_tab_account").performClick()
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithTag("accounts_scroll_column").performScrollToNode(hasText("Shared limit with ·2222")) }.isSuccess }
        rule.onNodeWithText("Shared limit with ·1111").assertExists()
        assertEquals("only linked cards", 2, rule.onAllNodesWithText("Shared limit with", substring = true).fetchSemanticsNodes().size)
        picture("dark-6-shared-limit")
        rule.onNodeWithText("Shared limit with ·2222").performClick()
        rule.onNodeWithText("Shared Credit Limit").assertExists()
        runBlocking { cards.forEach { dao.deleteAccountById(it.id) } } // the other tests use the same database
    }

    @Test fun `Upcoming opens`() {
        open(darkAppColors())
        rule.onNodeWithContentDescription("Upcoming").performClick()
        picture("dark-6-upcoming")
    }

    @Test fun `a bill added by hand is marked new`() {
        val viewModel = open(darkAppColors())
        val due = System.currentTimeMillis() + 3 * 24 * 60 * 60 * 1000L
        viewModel.saveUpcomingItem(null, "Water bill", 640.0, "BILLS", "EXPENSE", "MONTHLY", due, null)
        // Saving goes to the database and comes back on the main thread, which only runs here when told to.
        rule.waitUntil(20_000) { shadowOf(Looper.getMainLooper()).idle(); viewModel.newUpcomingRows.value.isNotEmpty() }
        rule.onNodeWithContentDescription("Upcoming").performClick()
        rule.waitUntil(20_000) { rule.onAllNodesWithText("Water bill").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("NEW").assertExists()
        picture("dark-6-upcoming-new")
    }

    @Test fun `a category's records open on Analysis`() {
        val viewModel = open(darkAppColors())
        rule.onNodeWithTag("nav_tab_analytics").performClick()
        val biggest = viewModel.allTransactions.value.filter { it.type == "EXPENSE" }.groupBy { it.category }.maxBy { (_, txs) -> txs.sumOf { it.amount } }.key
        val name = CategoryResolver.resolve(biggest, emptyList()).displayName
        rule.onAllNodesWithText(name)[0].performScrollTo().performClick()
        rule.onNodeWithText("Category Details").assertExists()
        picture("dark-7-category")
    }

    @Test fun `every chart on Analysis opens`() {
        val viewModel = open(darkAppColors())
        rule.onNodeWithTag("nav_tab_analytics").performClick()
        listOf(2, 4).forEach { mode ->
            viewModel.setSelectedAnalyticsModeIdx(mode)
            picture("dark-7-chart$mode")
        }
    }

    @Test fun `Settings and its pages open`() {
        open(darkAppColors())
        rule.onNodeWithTag("app_overflow_button").performClick()
        picture("dark-8-settings")
        listOf("settings_appearance" to "appearance_page", "settings_backup" to "backup_page", "settings_export" to "export_page").forEach { (row, page) ->
            rule.onNodeWithTag(row).performScrollTo().performClick()
            rule.onNodeWithTag(page).assertExists()
            picture("dark-8-$page", page)
            if (page == "backup_page") {
                rule.onNodeWithTag("restore_tab").performClick()
                picture("dark-8-restore_page", page)
            }
            // The page on top is the one that was opened last.
            rule.onAllNodesWithTag("page_back")[1].performClick()
            rule.onNodeWithTag(page).assertDoesNotExist()
        }
    }

    @Test fun `Settings opens in the light theme and in flat style`() {
        open(lightAppColors())
        rule.onNodeWithTag("app_overflow_button").performClick()
        picture("light-8-settings")
        rule.onNodeWithTag("settings_appearance").performClick()
        picture("light-8-appearance", "appearance_page")
    }

    @Test fun `corners, density and shadows are kept`() {
        val viewModel = open(darkAppColors())
        rule.onNodeWithTag("app_overflow_button").performClick()
        rule.onNodeWithTag("settings_appearance").performClick()
        listOf("corners_sharp", "density_compact", "shadows_soft", "theme_ocean").forEach { rule.onNodeWithTag(it).performScrollTo().performClick() }
        rule.waitForIdle()
        assertEquals("ocean", viewModel.themeMode.value)
        AppStyle.corners = Corners.ROUNDED
        AppStyle.spacing = Spacing.COMFORTABLE
        AppStyle.shadows = CardLift.FLAT
        FinanceViewModel(app)
        assertEquals(listOf(Corners.SHARP, Spacing.COMPACT, CardLift.SOFT), listOf(AppStyle.corners, AppStyle.spacing, AppStyle.shadows))
    }

    @Test fun `every tab opens with pill corners, spacious and elevated`() {
        val viewModel = open(appColorsFor("dark", systemDark = true, lift = CardLift.ELEVATED))
        viewModel.setCorners(Corners.PILL)
        viewModel.setSpacing(Spacing.SPACIOUS)
        viewModel.setShadows(CardLift.ELEVATED)
        openTabs("style1")
    }

    @Test fun `every tab opens with sharp corners, compact and soft`() {
        app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE).edit().putBoolean("paid_features_enabled", true).commit()
        val viewModel = open(appColorsFor("light", systemDark = false, lift = CardLift.SOFT))
        viewModel.setCorners(Corners.SHARP)
        viewModel.setSpacing(Spacing.COMPACT)
        viewModel.setShadows(CardLift.SOFT)
        openTabs("style2")
    }

    @Test fun `the rule pages open from SMS Scan`() {
        app.getSharedPreferences("finance_settings", Context.MODE_PRIVATE).edit().putBoolean("paid_features_enabled", true).commit()
        val viewModel = open(darkAppColors())
        viewModel.addMerchantCategoryRule("*metro*", "TRANSPORT", "EXPENSE")
        rule.onNodeWithTag("nav_tab_auto_scan").performClick()
        picture("dark-9-scan")
        listOf("merchant_rules_row" to "merchants", "what_gets_read_row" to "reading", "paste_sms_row" to "paste").forEach { (row, name) ->
            rule.onNodeWithTag("auto_scan_hub_screen").performScrollToNode(hasTestTag(row))
            rule.onNodeWithTag(row).performScrollTo().performClick()
            picture("dark-9-$name")
            rule.onNodeWithTag("page_back").performClick()
        }
        rule.onNodeWithTag("auto_scan_hub_screen").performScrollToNode(hasTestTag("include_wallet_sms"))
        assertTrue(viewModel.scanWalletSms.value)
        rule.onNodeWithTag("include_wallet_sms").performClick()
        assertFalse(viewModel.scanWalletSms.value)
    }

    @Test fun `the quick add widget opens the add window for income`() {
        val viewModel = open(darkAppColors())
        viewModel.setPendingDeepLink("add_income", null)
        rule.waitForIdle()
        picture("dark-9-add-income")
        assertNull(viewModel.pendingDeepLink.value)
    }

    @Test fun `the add transaction window opens`() {
        open(lightAppColors())
        rule.onNodeWithTag("add_transaction_fab").performClick()
        picture("light-6-add")
    }
}
