package com.callmony.ui.overlays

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.callmony.lib.Messengers
import com.callmony.lib.Overlay
import com.callmony.lib.UiStore
import com.callmony.lib.lineTotal
import com.callmony.lib.listShareText
import com.callmony.lib.listTotals
import com.callmony.lib.now
import com.callmony.lib.ownerNameOf
import com.callmony.lib.parseAmount
import com.callmony.lib.r2
import com.callmony.lib.todayStr
import com.callmony.lib.uid
import com.callmony.model.CalcList
import com.callmony.model.ListDiscount
import com.callmony.model.ListItem
import com.callmony.model.Payment
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.ui.components.Sheet
import com.callmony.ui.kit.Btn
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Chip
import com.callmony.ui.kit.Confirm
import com.callmony.ui.kit.Field
import com.callmony.ui.kit.GroupTitle
import com.callmony.ui.kit.IconBtn
import com.callmony.ui.kit.MenuRow
import com.callmony.ui.kit.ToggleRow
import com.callmony.ui.kit.pickIsoDate
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.Money
import com.callmony.ui.kit.Pill
import com.callmony.ui.kit.Toasts
import com.callmony.ui.kit.Segmented
import com.callmony.ui.components.ScrollRow

/* ListDetail + ListEdit. Port of src/overlays/ListOverlays.tsx. */

internal val LIST_KIND_ICON = mapOf(
    "calculating" to "calculator-variant-outline",
    "simple" to "format-list-bulleted",
    "checklist" to "check-circle-outline",
    "todo" to "clipboard-check-outline",
)

private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

@Composable
fun ListDetailOverlay(listId: String) {
    val C = C()
    val pop = { UiStore.pop() }
    val list = AppStore.state.lists.find { it.id == listId && it.deletedAt == null }
    var menu by remember { mutableStateOf(false) }
    var totalsEdit by remember { mutableStateOf(false) }
    var expandedItem by remember { mutableStateOf<String?>(null) }
    var payItem by remember { mutableStateOf<String?>(null) }
    var editItem by remember { mutableStateOf<String?>(null) }
    var groupSame by remember { mutableStateOf(false) }
    var movePicker by remember { mutableStateOf(false) }

    if (list == null) {
        Sheet(title = t("ls.listNotFound"), onBack = pop) {
            Text(t("ls.listNotFoundHint"), fontSize = F.body.sp, color = C.sub)
        }
        return
    }

    if (movePicker) {
        com.callmony.ui.components.ContactPicker(
            title = t("act.move"),
            onPick = { c ->
                movePicker = false
                AppStore.moveEntity("list", list.id, com.callmony.model.contactOwnerId(c.recordID))
                Toasts.toast(t("ls.listMoved"))
            },
            onBack = { movePicker = false },
        )
        return
    }

    val totals = listTotals(list)
    val isCalc = list.kind == "calculating"
    val cur = list.currency
    val ownerPhone = if (list.ownerId.startsWith("c:"))
        AppStore.contactByRecord(list.ownerId.substring(2))?.let { com.callmony.lib.primaryPhone(it) }
    else null

    fun askDelete() = Confirm.ask(t("ls.deleteListTitle"), t("ls.deleteListMsg"), t("act.delete"), danger = true) { ok ->
        if (ok) { AppStore.deleteList(list.id); Toasts.toastUndo(); pop() }
    }

    Sheet(
        title = list.title,
        subtitle = "${t("ls.kind${cap(list.kind)}")} · ${ownerNameOf(list.ownerId)}",
        onBack = pop,
        headerRight = { IconBtn("dots-vertical", { menu = true }, size = 40) },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ownerPhone != null) Btn(small = true, label = t("act.whatsapp"), icon = "whatsapp", variant = "soft", modifier = Modifier.weight(1.3f), onPress = {
                    Messengers.waLink(ownerPhone, listShareText(list))
                })
                Btn(small = true, label = t("act.share"), icon = "share-variant-outline", variant = "secondary", modifier = Modifier.weight(1f), onPress = {
                    Platform.share.shareText(listShareText(list), list.title)
                })
                Btn(small = true, label = t("ls.remind"), icon = "bell-outline", variant = "secondary", modifier = Modifier.weight(1f), onPress = {
                    val d = com.callmony.lib.dateOf(now())
                    AppStore.saveReminder(
                        com.callmony.model.Reminder(
                            id = uid(), ownerId = list.ownerId,
                            title = list.title,
                            kind = "payment",
                            dueAt = com.callmony.lib.KmpDate(d.year, d.month0, d.day + 1, 9, 0, 0).time(),
                            createdAt = now(), updatedAt = now(),
                        )
                    )
                    Toasts.toast(t("ls.remindSet"))
                })
            }
        },
    ) {
        Column {
            /* summary: one glance says how much, how far */
            val share = if (isCalc && totals.grand > 0.005) (totals.paid / totals.grand).toFloat().coerceIn(0f, 1f)
            else if (totals.count > 0) totals.paidCount.toFloat() / totals.count else 0f
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, C.line, RoundedCornerShape(16.dp))
                    .then(if (isCalc) Modifier.clickable { totalsEdit = true } else Modifier)
                    .padding(16.dp),
            ) {
                if (isCalc) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("ls.total"), fontSize = F.tiny.sp, color = C.sub, modifier = Modifier.weight(1f))
                        MdiIcon("pencil-outline", 16, C.faint)
                    }
                    Money(totals.grand, currency = cur, size = 26, weight = FontWeight.Bold)
                    if (totals.listDiscount > 0.005 || totals.listTax > 0.005 || totals.extra > 0.005) {
                        Column(Modifier.padding(top = 6.dp)) {
                            TotalRow(t("ls.subtotal"), totals.subtotal, cur)
                            if (totals.listDiscount > 0.005) TotalRow(t("ls.discount"), -totals.listDiscount, cur)
                            if (totals.listTax > 0.005) TotalRow("${t("ls.taxPct")} ${com.callmony.lib.numPlain(list.taxPct ?: 0.0)}", totals.listTax, cur)
                            if (totals.extra > 0.005) TotalRow(t("ls.extraCharge"), totals.extra, cur)
                        }
                    }
                }
                Box(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(C.track)) {
                    Box(Modifier.fillMaxWidth(share).height(6.dp).clip(CircleShape).background(C.brand))
                }
                if (isCalc) {
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(t("lg.paid"), fontSize = F.tiny.sp, color = C.sub)
                            Money(totals.paid, currency = cur, size = 15, weight = FontWeight.SemiBold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(t("lg.pending"), fontSize = F.tiny.sp, color = C.sub)
                            Money(maxOf(totals.pending, 0.0), currency = cur, size = 15, weight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Text(t("ls.doneOf", mapOf("a" to totals.paidCount.toString(), "b" to totals.count.toString())), fontSize = F.small.sp, color = C.sub)
                }
            }
            list.note?.takeIf { it.isNotBlank() }?.let {
                Text(it, fontSize = F.small.sp, color = C.sub, modifier = Modifier.padding(top = 10.dp))
            }
            if (list.isTemplate || list.repeat != "none") {
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (list.repeat != "none") Pill(repeatLabel(list.repeat), "neutral", icon = "repeat")
                    Btn(small = true, label = if (list.isTemplate) t("ls.newFromTemplate") else t("ls.makeNext"), icon = "content-duplicate", variant = "soft", onPress = {
                        AppStore.duplicateList(list.id, fresh = true)?.let { id ->
                            pop()
                            UiStore.open(Overlay.ListDetail(id))
                            Toasts.toast(t("ls.duplicatedNext"))
                        }
                    })
                }
            }

            Spacer(Modifier.height(6.dp))
            if (isCalc && !list.isTemplate) ToggleRow(t("ls.countPending"), list.postToLedger, t("ls.countPendingHint")) { v ->
                AppStore.saveList(list.copy(postToLedger = v, updatedAt = now()))
            }
            val groups = remember(list.items) { com.callmony.lib.groupItems(list.items) }
            val canGroup = groups.any { it.size > 1 }
            if (canGroup) ToggleRow(t("ls.groupSameItems"), groupSame, t("ls.groupSameHint")) { groupSame = it }

            GroupTitle(t("ls.items").replaceFirstChar { it.uppercase() })
            if (list.items.isEmpty()) {
                Text(t("ls.noItemsHintA"), fontSize = F.small.sp, color = C.sub, modifier = Modifier.padding(bottom = 12.dp))
            }
            (if (groupSame && canGroup) groups else listOf(list.items)).forEach { group ->
                if (groupSame && canGroup && group.size > 1) {
                    Row(Modifier.padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${group.first().name} × ${com.callmony.lib.numPlain(group.sumOf { it.qty })}", fontSize = F.small.sp, fontWeight = FontWeight.SemiBold, color = C.brand, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Money(r2(group.sumOf { lineTotal(it) }), currency = cur, size = 14, weight = FontWeight.SemiBold)
                    }
                }
                group.forEach { item ->
                    key(item.id) {
                        ItemRow(
                            item = item,
                            isCalc = isCalc,
                            currency = cur,
                            expanded = expandedItem == item.id,
                            onTap = { expandedItem = if (expandedItem == item.id) null else item.id },
                            onTick = { AppStore.toggleItemChecked(listId, item.id) },
                            onPay = { payItem = item.id },
                            onEdit = { editItem = item.id },
                            listId = listId,
                        )
                    }
                }
            }
            AddItemForm(listId, isCalc = isCalc)
            Spacer(Modifier.height(10.dp))
        }
    }

    if (menu) {
        com.callmony.ui.components.BottomSheet(title = list.title, onClose = { menu = false }) {
            Column {
                MenuRow("pencil-outline", t("ls.renameEdit")) { menu = false; UiStore.open(Overlay.ListEdit(list.id, list.ownerId)) }
                MenuRow("account-arrow-right-outline", t("act.move")) { menu = false; movePicker = true }
                MenuRow("content-duplicate", t("act.duplicate"), t("ls.copyWithPayments")) { menu = false; AppStore.duplicateList(list.id); Toasts.toast(t("ls.listDuplicated")) }
                if (!list.isTemplate) MenuRow("content-save-edit-outline", t("ls.saveAsTemplate"), t("ls.reuseTemplate")) {
                    menu = false; AppStore.duplicateList(list.id, asTemplate = true, fresh = true); Toasts.toast(t("ls.savedAsTemplate"))
                }
                if (list.items.isNotEmpty()) {
                    MenuRow("check-all", if (isCalc) t("ls.markAllPaid") else t("act.done"), if (isCalc) t("ls.onePaymentPerRow") else null) {
                        menu = false; AppStore.markAllPaid(list.id); if (isCalc) Toasts.toast(t("ls.allPaid"))
                    }
                    MenuRow("broom", t("ls.clearPayments")) {
                        menu = false
                        Confirm.ask(t("ls.removeTickTitle"), t("ls.removeTickMsg"), t("ls.clearPayments"), danger = true) { ok ->
                            if (ok) { AppStore.clearPaid(list.id); Toasts.toast(t("ls.paymentsCleared")) }
                        }
                    }
                }
                MenuRow("trash-can-outline", t("act.delete"), danger = true) { menu = false; askDelete() }
            }
        }
    }

    if (totalsEdit) TotalsSheet(list) { totalsEdit = false }
    payItem?.let { id -> list.items.find { it.id == id }?.let { ItemPaymentSheet(list.id, it, cur) { payItem = null } } }
    editItem?.let { id -> list.items.find { it.id == id }?.let { ItemEditSheet(list.id, it, isCalc) { editItem = null } } }
}

@Composable
private fun TotalsSheet(list: CalcList, onClose: () -> Unit) {
    var dType by remember { mutableStateOf(list.discount?.type ?: "pct") }
    var dValue by remember { mutableStateOf(list.discount?.value?.let { com.callmony.lib.numPlain(it) } ?: "") }
    var taxPct by remember { mutableStateOf(list.taxPct?.let { com.callmony.lib.numPlain(it) } ?: "") }
    var extra by remember { mutableStateOf(list.extraCharge?.let { com.callmony.lib.numPlain(it) } ?: "") }
    com.callmony.ui.components.BottomSheet(title = t("ls.totalsCharges"), onClose = onClose) {
        Column {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { Field(label = t("ls.listDiscount"), value = dValue, onChangeText = { dValue = it }, keyboardType = "decimal-pad", placeholder = "0") }
                Row(Modifier.padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip(label = "%", active = dType == "pct", onPress = { dType = "pct" })
                    Chip(label = t("lg.amount"), active = dType == "amount", onPress = { dType = "amount" })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { Field(label = t("ls.taxPercent"), value = taxPct, onChangeText = { taxPct = it }, keyboardType = "decimal-pad", placeholder = "0") }
                Box(Modifier.weight(1f)) { Field(label = t("ls.extraCharge"), value = extra, onChangeText = { extra = it }, keyboardType = "decimal-pad", placeholder = "0") }
            }
            Btn(label = t("act.save"), modifier = Modifier.fillMaxWidth(), onPress = {
                val live = AppStore.state.lists.find { it.id == list.id } ?: list
                AppStore.saveList(
                    live.copy(
                        discount = parseAmount(dValue)?.takeIf { it > 0 }?.let { ListDiscount(dType, it) },
                        taxPct = parseAmount(taxPct)?.takeIf { it > 0 },
                        extraCharge = parseAmount(extra)?.takeIf { it > 0 },
                        updatedAt = now(),
                    )
                )
                onClose()
            })
        }
    }
}

@Composable
private fun ItemPaymentSheet(listId: String, item: ListItem, currency: String?, onClose: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var payDate by remember { mutableStateOf(todayStr()) }
    var method by remember { mutableStateOf("cash") }
    val remaining = r2(lineTotal(item) - item.payments.sumOf { it.amount })
    com.callmony.ui.components.BottomSheet(title = t("lg.recordPayment"), onClose = onClose) {
        Column {
            Field(label = t("lg.paymentAmount"), value = amount, onChangeText = { amount = it }, keyboardType = "decimal-pad", placeholder = "0")
            if (remaining > 0.005) {
                Row(Modifier.padding(bottom = 12.dp)) {
                    Btn(small = true, label = "${t("lg.fillRemaining")}: ${com.callmony.lib.money(remaining, currency)}", variant = "soft", onPress = { amount = com.callmony.lib.numPlain(remaining) })
                }
            }
            com.callmony.ui.kit.PickerField(
                label = t("lg.paymentDate"),
                value = com.callmony.lib.fd(payDate),
                icon = "calendar-blank-outline",
                onPress = { pickIsoDate(payDate) { payDate = it } },
            )
            Text(t("lg.paymentMethod"), fontSize = F.small.sp, color = C().sub)
            Segmented(
                listOf(
                    Triple("cash", t("lg.pmCash"), null),
                    Triple("bank", t("lg.pmBank"), null),
                    Triple("card", t("lg.pmCard"), null),
                    Triple("mobile", t("lg.pmMobile"), null),
                    Triple("other", t("cd.other"), null),
                ),
                method,
            ) { method = it }
            Btn(label = t("act.save"), modifier = Modifier.padding(top = 12.dp).fillMaxWidth(), disabled = (parseAmount(amount) ?: 0.0) <= 0, onPress = {
                val v = parseAmount(amount) ?: return@Btn
                AppStore.addItemPayment(listId, item.id, Payment(id = uid(), amount = v, date = payDate, method = method, createdAt = now()))
                Toasts.toast(t("lg.paymentAdded"))
                onClose()
            })
        }
    }
}

@Composable
private fun ItemEditSheet(listId: String, item: ListItem, isCalc: Boolean, onClose: () -> Unit) {
    fun np(v: Double) = com.callmony.lib.numPlain(v)
    var name by remember { mutableStateOf(item.name) }
    var qty by remember { mutableStateOf(np(item.qty)) }
    var unit by remember { mutableStateOf(item.unit ?: "") }
    var price by remember { mutableStateOf(np(item.unitPrice)) }
    var note by remember { mutableStateOf(item.note ?: "") }
    var date by remember { mutableStateOf(item.date) }
    var priority by remember { mutableStateOf(item.priority) }
    com.callmony.ui.components.BottomSheet(title = t("ls.editItem"), onClose = onClose) {
        Column {
            Field(label = t("ls.itemName"), value = name, onChangeText = { name = it })
            if (isCalc) QtyRow(qty, { qty = it }, unit, { unit = it }, price, { price = it })
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.callmony.ui.kit.PickerField(
                    label = t("ls.rowDate"),
                    value = date?.let { com.callmony.lib.fd(it) } ?: t("act.none"),
                    icon = "calendar-blank-outline",
                    onPress = { pickIsoDate(date) { date = it } },
                    modifier = Modifier.weight(1f),
                )
                if (date != null) IconBtn("close", { date = null }, size = 40)
            }
            Text(t("ls.priority"), fontSize = F.small.sp, fontWeight = FontWeight.SemiBold, color = C().sub, modifier = Modifier.padding(bottom = 6.dp))
            Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null, "low", "medium", "high").forEach { p ->
                    Chip(label = if (p == null) t("act.none") else t("ls.$p"), active = priority == p, onPress = { priority = p })
                }
            }
            Field(label = t("ls.itemNote"), value = note, onChangeText = { note = it }, multiline = true)
            Btn(label = t("act.save"), modifier = Modifier.fillMaxWidth(), disabled = name.isBlank(), onPress = {
                AppStore.updateListItem(listId, item.id) {
                    it.copy(
                        name = name.trim(),
                        qty = parseAmount(qty)?.takeIf { q -> q > 0 } ?: it.qty,
                        unit = unit.trim().ifEmpty { null },
                        unitPrice = parseAmount(price)?.takeIf { p -> p >= 0 } ?: 0.0,
                        note = note.trim().ifEmpty { null },
                        date = date,
                        priority = priority,
                    )
                }
                onClose()
            })
        }
    }
}

@Composable
private fun QtyRow(qty: String, onQty: (String) -> Unit, unit: String, onUnit: (String) -> Unit, price: String, onPrice: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(0.7f)) { Field(label = t("lg.qty"), value = qty, onChangeText = onQty, keyboardType = "decimal-pad") }
        Box(Modifier.weight(0.8f)) { Field(label = t("lg.unit"), value = unit, onChangeText = onUnit) }
        Box(Modifier.weight(1.2f)) { Field(label = t("lg.unitPrice"), value = price, onChangeText = onPrice, keyboardType = "decimal-pad", placeholder = "0") }
    }
}

@Composable
private fun TotalRow(label: String, value: Double, currency: String?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = F.tiny.sp, color = C().sub)
        Money(value, currency = currency, size = 13, weight = FontWeight.Medium, signed = value < 0)
    }
}

@Composable
private fun ItemRow(
    item: ListItem,
    isCalc: Boolean,
    currency: String?,
    expanded: Boolean,
    onTap: () -> Unit,
    onTick: () -> Unit,
    onPay: () -> Unit,
    onEdit: () -> Unit,
    listId: String,
) {
    val C = C()
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onTap() }.heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { onTick() }, contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .border(2.dp, if (item.checked) C.brand else C.faint, CircleShape)
                        .background(if (item.checked) C.brand else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) { if (item.checked) MdiIcon("check", 15, C.onBrand) }
            }
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    item.name,
                    fontSize = F.body.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (item.checked) C.sub else C.ink,
                    textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                )
                val paid = item.payments.sumOf { it.amount }
                val meta = listOfNotNull(
                    if (isCalc) "${com.callmony.lib.numPlain(item.qty)}${item.unit?.let { " $it" } ?: ""} × ${com.callmony.lib.numPlain(item.unitPrice)}" else null,
                    item.date?.let { com.callmony.lib.fdShort(it) },
                    if (paid > 0.005) "${t("lg.paid")} ${com.callmony.lib.compactMoney(paid, currency)}" else null,
                    item.priority?.let { t("ls.$it") },
                ).joinToString(" · ")
                if (meta.isNotEmpty()) Text(meta, fontSize = F.tiny.sp, color = if (item.priority == "high" && !item.checked) C.red else C.sub)
            }
            if (isCalc) Money(lineTotal(item), currency = currency, size = 15, weight = FontWeight.SemiBold)
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().padding(start = 50.dp, bottom = 10.dp)) {
                item.note?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = F.small.sp, color = C.sub, modifier = Modifier.padding(bottom = 6.dp)) }
                item.payments.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${com.callmony.lib.fd(p.date)}  ${com.callmony.lib.money(p.amount, currency)}", fontSize = F.small.sp, color = C.ink, modifier = Modifier.weight(1f))
                        IconBtn("close", {
                            AppStore.removeItemPayment(listId, item.id, p.id)
                            if (item.checked) AppStore.updateListItem(listId, item.id) { it.copy(checked = false) }
                        }, size = 36)
                    }
                }
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isCalc) Btn(small = true, label = t("lg.addPayment"), icon = "plus", variant = "soft", onPress = onPay)
                    Btn(small = true, label = t("act.edit"), variant = "secondary", onPress = onEdit)
                    IconBtn("trash-can-outline", {
                        Confirm.ask(t("ls.removeRowTitle"), t(if (item.payments.isEmpty()) "ls.rowRemoved" else "ls.rowRemovedHistory"), t("act.remove"), danger = true) { ok ->
                            if (ok) AppStore.removeListItem(listId, item.id)
                        }
                    }, size = 40, danger = true)
                }
            }
        }
        Box(Modifier.padding(start = 50.dp).fillMaxWidth().height(1.dp).background(C.line))
    }
}

/* add-item form */
@Composable
private fun AddItemForm(listId: String, isCalc: Boolean) {
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }

    fun add() {
        if (name.isBlank()) {
            Toasts.toast(t("lg.giveItemName"), "error")
            return
        }
        AppStore.addListItem(
            listId,
            ListItem(
                id = uid(),
                name = name.trim(),
                qty = parseAmount(qty)?.takeIf { it > 0 } ?: 1.0,
                unit = unit.trim().ifEmpty { null },
                unitPrice = parseAmount(price)?.takeIf { it >= 0 } ?: 0.0,
                sortOrder = 0,
                createdAt = now(),
                updatedAt = now(),
            )
        )
        name = ""; qty = "1"; unit = ""; price = ""
    }

    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Field(label = t("lg.addItem"), value = name, onChangeText = { name = it }, placeholder = t("ls.itemName"), onSubmit = { add() })
        if (isCalc) QtyRow(qty, { qty = it }, unit, { unit = it }, price, { price = it })
        Btn(label = t("lg.addItem"), icon = "plus", variant = "soft", modifier = Modifier.fillMaxWidth(), onPress = { add() })
    }
}

/* ---------------- ListEdit ---------------- */

@Composable
fun ListEditOverlay(listId: String?, ownerId: String, kind: String? = null) {
    val C = C()
    val pop = { UiStore.pop() }
    val existing = listId?.let { id -> AppStore.state.lists.find { it.id == id } }

    var title by remember { mutableStateOf(existing?.title ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var kindSel by remember { mutableStateOf(existing?.kind ?: kind ?: "calculating") }
    var repeat by remember { mutableStateOf(existing?.repeat ?: "none") }
    var postToLedger by remember { mutableStateOf(existing?.postToLedger ?: false) }
    var template by remember { mutableStateOf(existing?.isTemplate ?: false) }

    Sheet(
        title = if (existing == null) t("ls.newList") else t("ls.renameEdit"),
        subtitle = ownerNameOf(ownerId),
        onBack = pop,
        footer = {
            Btn(
                label = t("act.save"),
                onPress = {
                    if (title.isBlank()) {
                        Toasts.toast(t("ls.giveListTitle"), "error")
                        return@Btn
                    }
                    val saved =
                        (existing ?: CalcList(id = uid(), ownerId = ownerId, kind = kindSel, title = "", createdAt = now())).copy(
                            ownerId = ownerId,
                            kind = kindSel,
                            title = title.trim(),
                            note = note.ifEmpty { null },
                            isTemplate = template,
                            postToLedger = postToLedger && kindSel == "calculating",
                            repeat = repeat,
                            updatedAt = now(),
                        )
                    AppStore.saveList(saved)
                    Toasts.toast(t("act.saved"))
                    pop()
                    // a brand-new list opens straight away, ready for its items
                    if (existing == null) UiStore.open(Overlay.ListDetail(saved.id))
                },
                modifier = Modifier.fillMaxWidth(),
                disabled = title.isBlank(),
            )
        },
    ) {
        Column {
            Field(label = t("ls.listTitle"), value = title, onChangeText = { title = it }, placeholder = t("ls.listPlaceholder"))
            Field(label = t("ls.listNote"), value = note, onChangeText = { note = it }, placeholder = t("ls.whatFor"), multiline = true)
            Text(t("ls.kindLabel"), fontSize = F.small.sp, color = C.sub, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            Row(Modifier.padding(bottom = 12.dp)) {
                ScrollRow {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("calculating", "simple", "checklist", "todo").forEach { k ->
                            Chip(label = t("ls.kind${k.replaceFirstChar { it.uppercase() }}"), compact = true, active = kindSel == k, onPress = { kindSel = k })
                        }
                    }
                }
            }
            Text(t("rm.repeat"), fontSize = F.small.sp, color = C.sub, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            Row(Modifier.padding(bottom = 12.dp)) {
                ScrollRow {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "none" to t("rm.repeatOnce"),
                            "daily" to t("rm.repeatDaily"),
                            "weekly" to t("rm.repeatWeekly"),
                            "monthly" to t("rm.repeatMonthly"),
                            "yearly" to t("rm.repeatYearly"),
                        ).forEach { (k, label) -> Chip(label = label, compact = true, active = repeat == k, onPress = { repeat = k }) }
                    }
                }
            }
            if (kindSel == "calculating") ToggleRow(t("ls.countPending"), postToLedger, t("ls.countPendingHint")) { postToLedger = it }
            ToggleRow(t("ls.useTemplate"), template, t("ls.reuseTemplate")) { template = it }
        }
    }
}

/** "Weekly", or "Every 3 days" for a custom interval. */
internal fun repeatLabel(repeat: String): String = com.callmony.lib.repeatLabelOf(repeat)
