package com.callmony.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.Overlay
import com.callmony.lib.UiStore
import com.callmony.lib.compactMoney
import com.callmony.lib.displayName
import com.callmony.lib.entrySignedRemaining
import com.callmony.lib.listTotals
import com.callmony.lib.r2
import com.callmony.theme.F
import com.callmony.ui.kit.Avatar
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Card
import com.callmony.lib.ownerBalances
import com.callmony.model.contactOwnerId
import com.callmony.ui.kit.BigMoney
import com.callmony.ui.kit.Btn
import com.callmony.ui.kit.FitText
import com.callmony.ui.kit.GroupTitle
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.Money
import com.callmony.ui.kit.SectionHeader
import com.callmony.ui.kit.Segmented
import com.callmony.ui.sections.BankSection
import com.callmony.ui.sections.LedgerSection
import com.callmony.ui.sections.ListsSection
import com.callmony.ui.sections.NotesSection
import com.callmony.ui.sections.RemindersSection

/* General tab — global income/expense/net hero, people with balances, and
   the five shared sections scoped to owner "general".
   Port of src/screens/GeneralScreen.tsx. */

@Composable
fun GeneralScreen() {
    val C = C()
    val entries = AppStore.state.entries
    val lists = AppStore.state.lists
    val contacts = AppStore.state.deviceContacts
    var seg by remember { mutableStateOf("ledger") }

    val people = remember(entries, lists, contacts) {
        val byOwner = ownerBalances(entries, lists)
        contacts.map { it to (byOwner[contactOwnerId(it.recordID)] ?: 0.0) }
            .filter { kotlin.math.abs(it.second) > 0.005 }
            .sortedByDescending { kotlin.math.abs(it.second) }
    }
    val owedToYou = remember(people) { people.filter { it.second > 0 }.sumOf { it.second } }
    val youOwe = remember(people) { people.filter { it.second < 0 }.sumOf { -it.second } }
    /* everything: people, your own income and expenses, and counted lists */
    val net = remember(entries, lists) { r2(ownerBalances(entries, lists).values.sum()) }
    var allPeople by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            // the round + floats over the end of the list
            .padding(top = 8.dp, bottom = 96.dp),
    ) {
        // the one number, on ink
        val dark = C.mode == "dark"
        val heroBg = if (dark) C.cardAlt else C.brand
        val heroInk = if (dark) C.ink else C.onBrand
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(heroBg).padding(16.dp)) {
            Text(t("lg.net"), fontSize = F.body.sp, fontWeight = FontWeight.SemiBold, color = heroInk)
            Text(t("gv.acrossEveryone"), fontSize = F.tiny.sp, color = heroInk.copy(alpha = 0.68f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (AppStore.state.settings.hideBalances) Text("•••", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = heroInk)
            else FitText(com.callmony.lib.money(net), 40, heroInk, minSize = 18, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OwedTile(t("gv.owedToYou"), owedToYou, "arrow-bottom-left", Color(0xFF6FE0AE), heroInk, Modifier.weight(1f))
                OwedTile(t("gv.youOwe"), youOwe, "arrow-top-right", Color(0xFFFF9C93), heroInk, Modifier.weight(1f))
            }
        }

        Text(t("gv.people"), fontSize = F.h2.sp, fontWeight = FontWeight.Bold, color = C.ink, modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.tile)) {
            if (people.isEmpty()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MdiIcon("account-outline", 24, C.sub)
                    Text(t("gv.noPeopleHint"), fontSize = F.small.sp, color = C.sub, lineHeight = 20.sp)
                }
            } else {
                Spacer(Modifier.height(5.dp))
                (if (allPeople) people else people.take(4)).forEach { (c, balance) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { UiStore.open(Overlay.Contact(c.recordID)) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Avatar(c, size = 42)
                        Column(Modifier.weight(1f)) {
                            Text(displayName(c), fontSize = F.body.sp, color = C.ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (balance > 0) t("cd.theyOweYou") else t("cd.youOweThem"), fontSize = F.tiny.sp, color = C.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Money(balance, signed = true, colorize = true, size = 16, compact = true)
                    }
                }
                if (people.size > 4) Row(
                    Modifier.fillMaxWidth().clickable { allPeople = !allPeople }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (allPeople) t("act.showLess") else "${t("act.showAll")} (${people.size})", fontSize = F.small.sp, fontWeight = FontWeight.SemiBold, color = C.ink)
                    MdiIcon(if (allPeople) "chevron-up" else "chevron-down", 18, C.ink)
                } else Spacer(Modifier.height(5.dp))
            }
        }
        Spacer(Modifier.height(16.dp))

        // segmented sections
        Segmented(
            listOf(
                Triple("ledger", t("tab.ledger"), null),
                Triple("lists", t("tab.lists"), null),
                Triple("notes", t("tab.notes"), null),
                Triple("reminders", t("tab.reminders"), null),
                Triple("accounts", t("tab.accounts"), null),
            ),
            seg,
        ) { seg = it }
        Spacer(Modifier.height(12.dp))
        when (seg) {
            "lists" -> ListsSection("general")
            "notes" -> NotesSection("general")
            "reminders" -> RemindersSection(ownerId = "general")
            "accounts" -> BankSection("general")
            else -> LedgerSection("general")
        }
    }
}

@Composable
private fun OwedTile(label: String, value: Double, icon: String, tone: Color, ink: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(ink.copy(alpha = 0.1f)).padding(horizontal = 13.dp, vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            MdiIcon(icon, 15, tone)
            FitText(label, F.tiny, ink.copy(alpha = 0.75f), FontWeight.Medium, minSize = 10)
        }
        if (AppStore.state.settings.hideBalances) Text("•••", fontSize = F.h2.sp, color = ink)
        else FitText(com.callmony.lib.money(value), 19, ink, minSize = 11, modifier = Modifier.padding(top = 3.dp))
    }
}
