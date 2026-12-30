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
        Text(t("lg.net"), fontSize = F.small.sp, color = C.sub)
        BigMoney(net, size = 38, colorize = true)
        Row(Modifier.padding(top = 14.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OwedTile(t("gv.owedToYou"), owedToYou, "trending-up", C.green, Modifier.weight(1f))
            OwedTile(t("gv.youOwe"), youOwe, "trending-down", C.red, Modifier.weight(1f))
        }

        GroupTitle(t("gv.people"))
        if (people.isEmpty()) {
            Text(t("gv.noPeopleHint"), fontSize = F.small.sp, color = C.sub, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 14.dp))
        } else {
            val shown = if (allPeople) people else people.take(5)
            shown.forEach { (c, balance) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { UiStore.open(Overlay.Contact(c.recordID)) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Avatar(c, size = 40)
                    Text(displayName(c), fontSize = F.body.sp, color = C.ink, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Money(balance, signed = true, colorize = true, size = 15, compact = true)
                }
            }
            if (people.size > 5) Btn(
                small = true, variant = "ghost",
                label = if (allPeople) t("act.showLess") else "${t("act.showAll")} (${people.size})",
                icon = if (allPeople) "chevron-up" else "chevron-down",
                onPress = { allPeople = !allPeople },
            )
        }
        Spacer(Modifier.height(10.dp))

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
private fun OwedTile(label: String, value: Double, icon: String, tone: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val C = C()
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(C.cardAlt).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MdiIcon(icon, 18, tone)
            Text(label, fontSize = F.tiny.sp, color = C.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (AppStore.state.settings.hideBalances) Text("•••", fontSize = F.title.sp, color = C.faint)
        else FitText(com.callmony.lib.money(value), F.title, C.ink, modifier = Modifier.padding(top = 4.dp))
    }
}
