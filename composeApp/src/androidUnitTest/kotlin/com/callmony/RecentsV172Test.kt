package com.callmony

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.UiStore
import com.callmony.lib.todayStr
import com.callmony.model.ContactX
import com.callmony.model.DeviceContact
import com.callmony.model.DevicePhone
import com.callmony.model.LedgerEntry
import com.callmony.platform.DeviceCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/* v1.7.2: favourites fold with the scroll, the top cards filter, no owe chips. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
class RecentsV172Test {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun person(id: String, name: String, phone: String) =
        DeviceContact(recordID = id, displayName = name, givenName = name, familyName = "", phones = listOf(DevicePhone("p$id", "mobile", phone)))

    @Before
    fun seed() {
        rule.waitUntil(20_000) { AppStore.state.hydrated }
        rule.runOnUiThread {
            val now = System.currentTimeMillis()
            AppStore.state.apply {
                settings = settings.copy(onboarded = true, language = "en")
                deviceContacts = listOf(person("1", "Abebe", "0912345678"), person("2", "Sara", "0922114455"))
                contactX = listOf(ContactX("1", favorite = true))
                entries = listOf(
                    LedgerEntry("a", "c:1", "credit", "credit", 700.0, date = todayStr()),
                    LedgerEntry("b", "c:2", "debit", "debit", 300.0, date = todayStr()),
                )
                systemCalls = (0 until 40).map { DeviceCall("k$it", null, if (it % 2 == 0) "0912345678" else "0922114455", 1, now - it * 60_000L, 5) }
                callLogPerm = "granted"
            }
            UiStore.closeAll(); UiStore.setTab("recents")
        }
        rule.waitForIdle()
    }

    private fun stripHeight() = rule.onNodeWithTag("favStrip").fetchSemanticsNode().boundsInRoot.height.toInt()

    @Test
    fun favouritesFoldAwayOnScrollAndComeBackAtTheTop() {
        val open = stripHeight()
        assertTrue(open > 0)
        rule.onNodeWithTag("recentsList").performTouchInput { swipeUp() }
        rule.waitForIdle()
        assertEquals(0, stripHeight())
        repeat(6) { rule.onNodeWithTag("recentsList").performTouchInput { swipeDown() }; rule.waitForIdle() }
        assertEquals(open, stripHeight())
    }

    @Test
    fun theTopCardsFilterAndTheOweChipsAreGone() {
        fun calls(n: String) = rule.onAllNodes(hasText(n) and hasAnyAncestor(hasTestTag("recentsList"))).fetchSemanticsNodes().size
        assertTrue(calls("Abebe") > 0 && calls("Sara") > 0)
        rule.onAllNodes(hasText(t("cd.theyOweYou")) and hasClickAction() and !hasAnyAncestor(hasTestTag("recentsList"))).assertCountEquals(0)
        val pay = hasText(t("cd.toPay")) and hasClickAction()
        rule.onNode(pay).performClick(); rule.waitForIdle()
        assertTrue(calls("Abebe") == 0 && calls("Sara") > 0)
        rule.onNode(pay).performClick(); rule.waitForIdle()
        assertTrue(calls("Abebe") > 0)
    }
}
