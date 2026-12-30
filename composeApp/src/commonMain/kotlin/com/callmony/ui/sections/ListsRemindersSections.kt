package com.callmony.ui.sections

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.Overlay
import com.callmony.lib.UiStore
import com.callmony.lib.dueStatus
import com.callmony.lib.fd
import com.callmony.lib.fdEpoch
import com.callmony.lib.ft
import com.callmony.lib.listTotals
import com.callmony.lib.repeatLabelOf
import com.callmony.lib.now
import com.callmony.lib.relTime
import com.callmony.model.CalcList
import com.callmony.model.Reminder
import com.callmony.theme.F
import com.callmony.ui.components.BottomSheet
import com.callmony.ui.components.PressableRow
import com.callmony.ui.components.SwipeAction
import com.callmony.ui.components.SwipeRow
import com.callmony.ui.kit.Btn
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Card
import com.callmony.ui.kit.Confirm
import com.callmony.ui.kit.EmptyState
import com.callmony.ui.kit.IconBtn
import com.callmony.ui.kit.MenuRow
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.Money
import com.callmony.ui.kit.Pill
import com.callmony.ui.kit.SectionHeader
import com.callmony.ui.kit.Toasts

/* ListsSection — calculating / checklist / todo / simple lists + templates.
   Port of src/sections/ListsSection.tsx. */

private val KIND_ICON = mapOf(
    "calculating" to "calculator-variant-outline",
    "simple" to "format-list-bulleted",
    "checklist" to "check-circle-outline",
    "todo" to "clipboard-check-outline",
)

@Composable
fun ListsSection(ownerId: String) {
    val C = C()
    val lists = AppStore.state.lists
    var kindPicker by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<CalcList?>(null) }

    val mine = remember(lists, ownerId) {
        lists.filter { it.ownerId == ownerId && it.deletedAt == null && !it.isTemplate }.sortedByDescending { it.updatedAt }
    }
    val templates = remember(lists, ownerId) {
        lists.filter { it.ownerId == ownerId && it.deletedAt == null && it.isTemplate }
    }

    Column {
        Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Btn(small = true, label = t("ls.newList"), icon = "plus", onPress = { kindPicker = true })
        }

        if (mine.isEmpty()) {
            EmptyState(
                icon = "clipboard-list-outline",
                title = t("ls.noLists"),
                hint = t("ls.listsHint"),
                actionLabel = t("ls.newList"),
                onAction = { kindPicker = true },
            )
        }

        mine.forEach { l ->
            val totals = listTotals(l)
            val isCalc = l.kind == "calculating"
            Column {
                SwipeRow(
                    key = l.id,
                    onLongPress = { menuFor = l },
                    left = listOf(SwipeAction(t("act.open"), "open-in-new", C.brand) { UiStore.open(Overlay.ListDetail(l.id)) }),
                    right = listOf(
                        SwipeAction(t("act.duplicate"), "content-duplicate", C.blue) {
                            AppStore.duplicateList(l.id)
                            Toasts.toast(t("ls.listDuplicated"))
                        },
                        SwipeAction(t("act.delete"), "trash-can-outline", C.red) {
                            Confirm.ask(t("ls.deleteListTitle"), t("ls.deleteListMsg"), t("act.delete"), danger = true) { ok ->
                                if (ok) { AppStore.deleteList(l.id); Toasts.toastUndo() }
                            }
                        },
                    ),
                    onTap = { UiStore.open(Overlay.ListDetail(l.id)) },
                ) {
                    ListRow(l, totals, isCalc)
                }
                Box(Modifier.padding(start = 52.dp).fillMaxWidth().height(1.dp).background(C.line))
            }
        }

        // templates
        if (templates.isNotEmpty()) {
            Column(Modifier.padding(top = 10.dp)) {
                SectionHeader(t("ls.templates"), subtitle = t("ls.reuseTemplate"))
                templates.forEach { tpl ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { UiStore.open(Overlay.ListDetail(tpl.id)) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KindIcon(tpl.kind)
                        Text(tpl.title, fontSize = F.body.sp, fontWeight = FontWeight.Medium, color = C.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Btn(small = true, label = t("act.new"), icon = "plus", variant = "soft", onPress = {
                            AppStore.duplicateList(tpl.id, fresh = true)?.let { UiStore.open(Overlay.ListDetail(it)) }
                        })
                        IconBtn("dots-vertical", { menuFor = tpl }, size = 40)
                    }
                }
            }
        }
    }

    // list long-press menu
    menuFor?.let { l ->
        BottomSheet(title = l.title, onClose = { menuFor = null }) {
            Column {
                MenuRow("open-in-new", t("act.open")) { menuFor = null; UiStore.open(Overlay.ListDetail(l.id)) }
                MenuRow("pencil-outline", t("ls.renameEdit")) { menuFor = null; UiStore.open(Overlay.ListEdit(l.id, l.ownerId)) }
                MenuRow("content-duplicate", t("act.duplicate")) { menuFor = null; AppStore.duplicateList(l.id, asTemplate = l.isTemplate); Toasts.toast(t("ls.listDuplicated")) }
                if (!l.isTemplate) MenuRow("content-save-edit-outline", t("ls.saveAsTemplate")) {
                    menuFor = null; AppStore.duplicateList(l.id, asTemplate = true, fresh = true); Toasts.toast(t("ls.savedAsTemplate"))
                }
                MenuRow("trash-can-outline", t("act.delete"), danger = true) {
                    menuFor = null
                    Confirm.ask(t("ls.deleteListTitle"), t("ls.deleteListMsg"), t("act.delete"), danger = true) { ok ->
                        if (ok) { AppStore.deleteList(l.id); Toasts.toastUndo() }
                    }
                }
            }
        }
    }

    // kind picker
    if (kindPicker) {
        BottomSheet(title = t("ls.newList"), onClose = { kindPicker = false }) {
            Column {
                Text(t("ls.listsHint"), fontSize = F.small.sp, color = C.sub, modifier = Modifier.padding(bottom = 12.dp))
                listOf("calculating", "checklist", "todo", "simple").forEach { k ->
                    MenuRow(KIND_ICON[k] ?: "", t("ls.kind${k.replaceFirstChar { it.uppercase() }}")) {
                        kindPicker = false
                        UiStore.open(Overlay.ListEdit(null, ownerId, k))
                    }
                }
            }
        }
    }
}

@Composable
private fun KindIcon(kind: String) {
    val C = C()
    Box(Modifier.size(40.dp).clip(CircleShape).background(C.chip), contentAlignment = Alignment.Center) {
        MdiIcon(KIND_ICON[kind] ?: "format-list-bulleted", 20, C.sub)
    }
}

@Composable
private fun ListRow(l: CalcList, totals: com.callmony.lib.ListTotals, isCalc: Boolean) {
    val C = C()
    Row(
        Modifier.fillMaxWidth().background(C.canvas).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KindIcon(l.kind)
        Column(Modifier.weight(1f)) {
            Text(l.title, fontSize = F.body.sp, fontWeight = FontWeight.Medium, color = C.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    "${totals.paidCount}/${totals.count}",
                    relTime(l.updatedAt),
                    repeatLabelOf(l.repeat).ifBlank { null },
                    if (l.postToLedger) t("ls.countPending") else null,
                ).joinToString(" · "),
                fontSize = F.tiny.sp, color = C.sub, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (isCalc) Money(totals.grand, currency = l.currency, size = 15, weight = FontWeight.SemiBold, compact = true)
            when {
                totals.count == 0 -> {}
                (isCalc && totals.pending <= 0.005) || (!isCalc && totals.paidCount == totals.count) -> Text(t("ls.allSettled"), fontSize = F.tiny.sp, color = C.green)
                isCalc && totals.paid > 0.005 -> Text("${t("lg.pending")} ${com.callmony.lib.compactMoney(totals.pending, l.currency)}", fontSize = F.tiny.sp, color = C.amber, maxLines = 1)
            }
        }
    }
}

/* RemindersSection — grouped by status, kind chips, snooze actions, done
   toggle. Used by General, ContactDetail and the Reminders tab.
   Port of src/sections/RemindersSection.tsx. */

@Composable
fun RemindersSection(
    ownerId: String? = null,
    status: String = "all",
    kindFilter: String = "all",
    maxRows: Int? = null,
    onSeeAll: (() -> Unit)? = null,
) {
    val C = C()
    val reminders = AppStore.state.reminders
    var menuFor by remember { mutableStateOf<Reminder?>(null) }
    menuFor?.let { r -> ReminderMenu(r) { menuFor = null } }

    val filtered = remember(reminders, ownerId, status, kindFilter, maxRows) {
        var list = reminders.filter { it.deletedAt == null }
        if (ownerId != null) list = list.filter { it.ownerId == ownerId }
        if (status != "all") {
            if (status == "done") list = list.filter { it.done }
            else list = list.filter { !it.done && dueStatus(it.snoozedUntil ?: it.dueAt) == status }
        }
        if (kindFilter != "all") list = list.filter { it.kind == kindFilter }
        list.sortedWith { a, b ->
            val ka = if (a.done) a.doneAt ?: 0 else a.snoozedUntil ?: a.dueAt
            val kb = if (b.done) b.doneAt ?: 0 else b.snoozedUntil ?: b.dueAt
            ka.compareTo(kb)
        }.let { if (maxRows != null) it.take(maxRows) else it }
    }

    val groups = remember(filtered) {
        val order = listOf(t("rm.overdue"), t("rm.today"), t("rm.upcoming"), t("rm.done"))
        val map = linkedMapOf<String, MutableList<Reminder>>()
        filtered.forEach { r ->
            val key = when {
                r.done -> t("rm.done")
                dueStatus(r.snoozedUntil ?: r.dueAt) == "overdue" -> t("rm.overdue")
                dueStatus(r.snoozedUntil ?: r.dueAt) == "today" -> t("rm.today")
                else -> t("rm.upcoming")
            }
            map.getOrPut(key) { mutableListOf() }.add(r)
        }
        map.entries.sortedBy { order.indexOf(it.key) }
    }

    if (filtered.isEmpty()) {
        EmptyState(
            icon = "bell-off-outline",
            title = when (status) {
                "done" -> t("rm.done")
                "overdue" -> t("rm.nothingOverdue")
                "today" -> t("rm.nothingToday")
                else -> t("rm.noReminders")
            },
            hint = if (ownerId == "general") t("rm.remindersGeneralHint") else t("rm.remindersHint"),
            actionLabel = t("rm.addReminder"),
            onAction = { UiStore.open(Overlay.ReminderEdit(null, ownerId ?: "general")) },
        )
        return
    }

    Column {
        groups.forEach { (label, list) ->
            Column(Modifier.padding(bottom = 8.dp)) {
                Text(
                    "$label · ${list.size}",
                    fontSize = F.tiny.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = when (label) {
                        t("rm.overdue") -> C.red
                        t("rm.today") -> C.amber
                        else -> C.sub
                    },
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                list.forEach { r ->
                    Column {
                        SwipeRow(
                            key = r.id,
                            left = listOf(
                                SwipeAction(
                                    if (r.done) t("rm.reopen") else t("act.done"),
                                    if (r.done) "restore" else "check",
                                    if (r.done) C.blue else C.green,
                                ) { toggleDone(r) },
                            ),
                            right = listOf(
                                SwipeAction(t("rm.snooze1h"), "alarm-clock-plus", C.amber) {
                                    AppStore.snoozeReminder(r.id, now() + 3_600_000L)
                                    Toasts.toast(t("rm.snoozed", mapOf("label" to "1h")))
                                },
                                SwipeAction(t("act.delete"), "trash-can-outline", C.red) {
                                    Confirm.ask(t("rm.deleteReminder"), t("rm.deleteMsg", mapOf("title" to r.title)), t("act.delete"), danger = true) { ok ->
                                        if (ok) { AppStore.deleteReminder(r.id); Toasts.toastUndo() }
                                    }
                                },
                            ),
                            onTap = { UiStore.open(Overlay.ReminderEdit(r.id, r.ownerId)) },
                        ) {
                            ReminderRow(r) { menuFor = r }
                        }
                        Box(Modifier.padding(start = 44.dp).fillMaxWidth().height(1.dp).background(C.line))
                    }
                }
            }
        }
        if (ownerId != null) Btn(
            small = true, label = t("rm.addReminder"), icon = "plus", variant = "soft",
            onPress = { UiStore.open(Overlay.ReminderEdit(null, ownerId)) },
            modifier = Modifier.padding(top = 4.dp),
        )
        if (maxRows != null && filtered.size >= maxRows && onSeeAll != null) {
            Row(Modifier.padding(top = 6.dp)) {
                Btn(small = true, label = t("act.showAll"), variant = "soft", onPress = onSeeAll)
            }
        }
    }
}

/* reminder long-press/⋮ menu */
@Composable
fun ReminderMenu(r: Reminder, onClose: () -> Unit) {
    val C = C()
    BottomSheet(title = r.title.ifEmpty { t("rm.kindCustom") }, onClose = onClose) {
        Column {
            data class Item(val icon: String, val label: String, val danger: Boolean = false, val run: () -> Unit)
            val items = listOf(
                Item(if (r.done) "restore" else "check", if (r.done) t("rm.reopen") else t("act.done")) {
                    toggleDone(r)
                },
                Item("alarm-clock-plus", t("rm.snooze10")) {
                    AppStore.snoozeReminder(r.id, now() + 600000)
                    Toasts.toast(t("rm.snoozed", mapOf("label" to "10m")))
                },
                Item("alarm-clock-plus", t("rm.snooze1h")) {
                    AppStore.snoozeReminder(r.id, now() + 3_600_000L)
                    Toasts.toast(t("rm.snoozed", mapOf("label" to "1h")))
                },
                Item("alarm-clock-plus", t("rm.snooze3h")) {
                    AppStore.snoozeReminder(r.id, now() + 3 * 3600000)
                    Toasts.toast(t("rm.snoozed", mapOf("label" to "3h")))
                },
                Item("alarm-clock-plus", t("rm.snoozeTomorrow")) {
                    val d = com.callmony.lib.dateOf(now() + 86400000)
                    val t9 = com.callmony.lib.KmpDate(d.year, d.month0, d.day, 9, 0, 0).time()
                    AppStore.snoozeReminder(r.id, t9)
                    Toasts.toast(t("rm.snoozed", mapOf("label" to t("rm.snoozeTomorrow"))))
                },
                Item("pencil-outline", t("act.edit")) {
                    UiStore.open(Overlay.ReminderEdit(r.id, r.ownerId))
                },
                Item("trash-can-outline", t("act.delete"), danger = true) {
                    Confirm.ask(t("rm.deleteReminder"), t("rm.deleteMsg", mapOf("title" to r.title)), t("act.delete"), danger = true) { ok ->
                        if (ok) { AppStore.deleteReminder(r.id); Toasts.toastUndo() }
                    }
                },
            )
            items.forEach { item -> MenuRow(item.icon, item.label, danger = item.danger) { onClose(); item.run() } }
        }
    }
}

/** Tick or untick. A repeating reminder is not finished by a tick, it moves on
 *  to its next date, so say which. */
private fun toggleDone(r: Reminder) {
    if (r.done) { AppStore.reopenReminder(r.id); return }
    val next = AppStore.completeReminder(r.id)
    if (next != null) Toasts.toast(t("rm.nextOn", mapOf("date" to "${fdEpoch(next)} · ${ft(next)}")))
}

@Composable
private fun ReminderRow(r: Reminder, onMenu: () -> Unit) {
    val C = C()
    val at = r.snoozedUntil ?: r.dueAt
    val late = !r.done && dueStatus(at) == "overdue"
    Row(
        Modifier.fillMaxWidth().background(C.canvas),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).clickable { toggleDone(r) }, contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .border(2.dp, if (r.done) C.brand else if (late) C.red else C.faint, CircleShape)
                    .background(if (r.done) C.brand else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) { if (r.done) MdiIcon("check", 16, C.onBrand) }
        }
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(
                r.title.ifEmpty { t("rm.kindCustom") },
                fontSize = F.body.sp,
                fontWeight = FontWeight.Medium,
                color = if (r.done) C.sub else C.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (r.done) TextDecoration.LineThrough else null,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (r.isAlarm && !r.done) MdiIcon("alarm-check-outline", 14, C.sub)
                if (r.snoozedUntil != null && !r.done) MdiIcon("alarm-clock-plus", 14, C.amber)
                Text("${fdEpoch(at)} · ${ft(at)}", fontSize = F.tiny.sp, color = C.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (r.repeat != "none") MdiIcon("repeat", 14, C.sub)
            }
            val repeat = repeatLabelOf(r.repeat)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!r.done) com.callmony.ui.kit.LiveCountdown(at)
                if (repeat.isNotBlank()) Text(repeat, fontSize = F.tiny.sp, color = C.sub, maxLines = 1)
            }
        }
        IconBtn("dots-vertical", onMenu, size = 40)
    }
}
