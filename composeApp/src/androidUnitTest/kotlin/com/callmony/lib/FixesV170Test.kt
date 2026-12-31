package com.callmony.lib

import com.callmony.model.CalcList
import com.callmony.model.ContactX
import com.callmony.model.LedgerEntry
import com.callmony.model.ListItem
import com.callmony.model.Payment
import com.callmony.model.Reminder
import com.callmony.model.Settings
import com.callmony.model.SocialLink
import com.callmony.ui.components.evalExpression
import com.callmony.ui.components.fmtResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/* v1.7.0: regressions for the bugs fixed in this release, each one checked at
   the store/parser level where it lived. */
class FixesV170Test {

    private val hour = 3_600_000L
    private val day = 24 * hour

    @Before
    @After
    fun reset() {
        AppStore.state.apply {
            entries = emptyList(); lists = emptyList(); reminders = emptyList()
            notes = emptyList(); contactX = emptyList(); banks = emptyList()
            settings = Settings()
        }
    }

    /* ---- reminders ---- */

    private fun reminder(due: Long, repeat: String = "none", leads: List<Int> = emptyList()) =
        Reminder("r", "general", "Rent", kind = "payment", dueAt = due, repeat = repeat, leadMinutes = leads)

    @Test
    fun tickingARepeatingReminderMovesItOnAndTickingAOneShotEndsIt() {
        val due = (now() - hour) / 1000 * 1000 // due times are whole seconds
        AppStore.state.reminders = listOf(reminder(due, "daily"))
        assertEquals(due + day, AppStore.completeReminder("r"))
        assertFalse(AppStore.state.reminders[0].done)

        AppStore.state.reminders = listOf(reminder(due))
        assertNull(AppStore.completeReminder("r"))
        assertTrue(AppStore.state.reminders[0].done)
    }

    @Test
    fun doneOnARungAlertNeverSkipsTheNextOccurrence() {
        // ringing already moved the reminder to tomorrow
        val next = now() + day - hour
        AppStore.state.reminders = listOf(reminder(next, "daily"))
        AppStore.acknowledgeReminder("r")
        assertEquals(next, AppStore.state.reminders[0].dueAt)
    }

    @Test
    fun aMissedRepeatingReminderStillGetsItsNextAlarmAndLeads() {
        val out = AppStore.alarmsFor(reminder(now() - hour, "daily", listOf(60)))
        assertEquals(2, out.size)
        assertTrue(AppStore.alarmsFor(reminder(now() - hour)).isEmpty())
    }

    /* ---- amounts and phone numbers ---- */

    @Test
    fun typedAmountsUnderstandThousandsAndDecimalCommas() {
        assertEquals(1500.0, parseAmount("1,500")!!, 0.0)
        assertEquals(1250000.5, parseAmount("1,250,000.50")!!, 0.0)
        assertEquals(1.5, parseAmount("1,5")!!, 0.0)
        assertEquals("2", numPlain(2.0))
        assertEquals("10000000", numPlain(1.0E7))
    }

    @Test
    fun theSameNumberInTwoFormatsIsTheSameNumber() {
        assertTrue(samePhone("0912 345 678", "+251912345678"))
        assertFalse(samePhone("0912345678", "0912345679"))
    }

    @Test
    fun birthdaysWithoutAYearFindTheirNextDate() {
        val from = KmpDate(2026, 5, 15, 12, 0, 0).time()
        assertEquals(KmpDate(2027, 1, 11, 9, 0, 0).time(), nextBirthdayAt("--02-11", from))
        assertEquals(KmpDate(2026, 10, 3, 9, 0, 0).time(), nextBirthdayAt("1990-11-03", from))
        assertNull(nextBirthdayAt("soon", from))
    }

    @Test
    fun amountsAndNumbersKeepTheirOrderInsideArabicText() {
        assertFalse(money(5.0).contains('\u2066'))
        AppStore.state.settings = Settings(language = "ar")
        assertTrue(money(5.0).startsWith("\u2066"))
        assertTrue(prettyPhone("0912345678").startsWith("\u2066+251"))
    }

    @Test
    fun datesFollowALanguageSwitchAtOnce() {
        AppStore.state.settings = Settings(language = "ar")
        val arabic = fd("2026-12-30")
        AppStore.state.settings = Settings(language = "en")
        assertEquals("Dec 30, 2026", fd("2026-12-30"))
        assertFalse(arabic == fd("2026-12-30"))
    }

    /* ---- calculator ---- */

    @Test
    fun calculatorHandlesSignsPercentAndPrecedence() {
        fun ev(s: String) = fmtResult(evalExpression(s) ?: error("no result for $s"))
        assertEquals("14", ev("2+3×4"))
        assertEquals("-6", ev("-2×3").replace("−", "-"))
        assertEquals("110", ev("100+10%"))
    }

    /* ---- list payments ---- */

    @Test
    fun markAllPaidSettlesTheListIncludingTax() {
        AppStore.state.lists = listOf(
            CalcList(
                "l", "general", "calculating", "Shop",
                items = listOf(ListItem("a", "Cement", 2.0, null, 100.0), ListItem("b", "Sand", 1.0, null, 50.0)),
                taxPct = 15.0,
            )
        )
        AppStore.markAllPaid("l")
        val totals = listTotals(AppStore.state.lists[0])
        assertEquals(287.5, totals.paid, 0.001)
        assertEquals(0.0, totals.pending, 0.001)
    }

    /* ---- merge, restore ---- */

    @Test
    fun mergingContactsCarriesTheirMoneyAndTheirSettings() {
        AppStore.state.entries = listOf(
            LedgerEntry("1", "c:old", "credit", "credit", 100.0, date = "2026-12-01"),
            LedgerEntry("2", "c:new", "debit", "debit", 30.0, date = "2026-12-01"),
        )
        AppStore.state.reminders = listOf(reminder(now() + day).copy(ownerId = "c:old"))
        AppStore.state.contactX = listOf(
            ContactX("old", favorite = true, socials = listOf(SocialLink("s", "telegram", "@a"))), ContactX("new"),
        )
        AppStore.mergeContactData("old", "new")
        assertEquals(70.0, ownerBalances(AppStore.state.entries, emptyList())["c:new"]!!, 0.001)
        assertEquals("c:new", AppStore.state.reminders[0].ownerId)
        val x = AppStore.state.contactX.single()
        assertTrue(x.recordID == "new" && x.favorite && x.socials.size == 1)
    }

    @Test
    fun oldGeneralIncomeAndExpenseCountTheRightWay() {
        // exactly what 1.6.51 wrote from the General tab
        val old = listOf(
            LedgerEntry("i", "general", "income", "credit", 2600.0, date = "2026-12-31"),
            LedgerEntry("x", "general", "expense", "debit", 600.0, date = "2026-12-31"),
            LedgerEntry("c", "c:1", "credit", "credit", 50.0, date = "2026-12-31"),
        )
        val json = kotlinx.serialization.json.Json.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(LedgerEntry.serializer()), old,
        )
        val before = com.callmony.platform.Platform.kv
        com.callmony.platform.Platform.kv = object : com.callmony.platform.KvStore by before {
            override fun read(key: String): String? = if (key == "callmony.entries") json else null
        }
        val loaded = try { Db.loadAll().entries } finally { com.callmony.platform.Platform.kv = before }
        assertEquals(2000.0, ownerBalances(loaded, emptyList())["general"]!!, 0.001)
        assertEquals(2600.0, totalsForOwner(loaded, "general").credit, 0.001)
        assertEquals(600.0, totalsForOwner(loaded, "general").debit, 0.001)
        assertEquals("income", loaded.first { it.id == "i" }.kind)
        assertEquals(old[2], loaded.first { it.id == "c" })

        AppStore.state.entries = emptyList()
        AppStore.restoreBackup(AppStore.snapshot().copy(entries = old), "replace")
        assertEquals(2000.0, ownerBalances(AppStore.state.entries, emptyList())["general"]!!, 0.001)
    }

    @Test
    fun restoringABackupNeverRemovesThisPhonesPin() {
        AppStore.state.entries = listOf(LedgerEntry("1", "general", "credit", "income", 5.0, date = "2026-12-01"))
        val backup = AppStore.snapshot()
        val pin = hashPin("1234").let { com.callmony.model.PinHash(it.hash, it.salt) }
        AppStore.state.settings = AppStore.state.settings.copy(pinHash = pin)
        AppStore.state.entries = emptyList()
        AppStore.restoreBackup(backup, "replace")
        assertEquals(1, AppStore.state.entries.size)
        assertNotNull(AppStore.state.settings.pinHash)
    }

    @Test
    fun mergeRestoreKeepsWhatIsAlreadyHere() {
        fun e(id: String, amount: Double) = LedgerEntry(id, "general", "credit", "income", amount, date = "2026-12-01")
        AppStore.state.entries = listOf(e("1", 5.0), e("2", 7.0))
        val backup = AppStore.snapshot()
        AppStore.state.entries = listOf(e("1", 9.0))
        AppStore.restoreBackup(backup, "merge")
        assertEquals(mapOf("1" to 9.0, "2" to 7.0), AppStore.state.entries.associate { it.id to it.amount })
    }

    @Test
    fun sharedStatementNamesEntriesAndShowsWhatWasPaid() {
        val s = statementText(
            "Abebe",
            listOf(
                LedgerEntry(
                    "1", "c:1", "credit", "credit", 500.0, date = "2026-12-01", calcTitle = "Shop rent",
                    payments = listOf(Payment("p", 200.0, "2026-12-02")),
                )
            ),
        )
        assertTrue(s, s.contains("Shop rent") && s.contains("200") && s.contains("Net: ${money(300.0)}"))
    }
}
