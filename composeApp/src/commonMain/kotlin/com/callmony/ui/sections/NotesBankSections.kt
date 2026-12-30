package com.callmony.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.Overlay
import com.callmony.lib.UiStore
import com.callmony.lib.maskAccount
import com.callmony.lib.relTime
import com.callmony.model.BankAccount
import com.callmony.model.Note
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.ui.components.BottomSheet
import com.callmony.ui.components.SwipeAction
import com.callmony.ui.components.SwipeRow
import com.callmony.ui.kit.Btn
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Confirm
import com.callmony.ui.kit.EmptyState
import com.callmony.ui.kit.IconBtn
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.Money
import com.callmony.ui.kit.Toasts

/* NotesSection — pinned-first note cards with tags, colors, swipe actions.
   Port of src/sections/NotesSection.tsx. */

val NOTE_COLORS = listOf("#E4EDE7", "#F7E8DF", "#E5E8F9", "#F4E5EE", "#F4EEDB")

@Composable
fun NotesSection(ownerId: String) {
    val C = C()
    val notes = AppStore.state.notes

    val mine = remember(notes, ownerId) {
        notes.filter { it.ownerId == ownerId && it.deletedAt == null }
            .sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.updatedAt })
    }

    if (mine.isEmpty()) {
        EmptyState(
            icon = "notebook-outline",
            title = t("nt.noNotes"),
            hint = if (ownerId == "general") t("nt.generalNotesHint") else t("nt.notesHint"),
            actionLabel = t("nt.newNote"),
            onAction = { UiStore.open(Overlay.NoteEdit(null, ownerId)) },
        )
        return
    }

    Column {
        Row(Modifier.padding(bottom = 10.dp)) {
            Btn(small = true, label = t("nt.newNote"), icon = "plus", onPress = { UiStore.open(Overlay.NoteEdit(null, ownerId)) })
        }
        mine.forEach { n ->
            Column(Modifier.padding(bottom = 8.dp)) {
                SwipeRow(
                    key = n.id,
                    left = listOf(SwipeAction(t("nt.pinned"), if (n.pinned) "pin-off-outline" else "pin", C.amber) {
                        AppStore.saveNote(n.copy(pinned = !n.pinned, updatedAt = com.callmony.lib.now()))
                    }),
                    right = listOf(
                        SwipeAction(t("act.edit"), "pencil-outline", C.blue) {
                            UiStore.open(Overlay.NoteEdit(n.id, ownerId))
                        },
                        SwipeAction(t("act.delete"), "trash-can-outline", C.red) {
                            Confirm.ask(t("nt.deleteTitle"), t("nt.deleteMsg", mapOf("title" to n.title.ifEmpty { t("nt.untitled") })), t("act.delete"), danger = true) { ok ->
                                if (ok) { AppStore.deleteNote(n.id); Toasts.toastUndo() }
                            }
                        },
                    ),
                    onTap = { UiStore.open(Overlay.NoteEdit(n.id, ownerId)) },
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.card)
                            .border(1.dp, C.line, RoundedCornerShape(16.dp)).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            n.color?.let { Box(Modifier.size(10.dp).clip(CircleShape).background(noteDot(it))) }
                            Text(
                                n.title.ifEmpty { t("nt.untitled") },
                                fontSize = F.body.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = C.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (n.pinned) MdiIcon("pin", 15, C.amber)
                        }
                        if (n.body.isNotEmpty()) {
                            Text(n.body, fontSize = F.small.sp, color = C.sub, lineHeight = 20.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                n.tags.joinToString("  ") { "#$it" },
                                fontSize = F.tiny.sp, color = C.brand, fontWeight = FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                            )
                            Text(relTime(n.updatedAt), fontSize = F.tiny.sp, color = C.sub)
                        }
                    }
                }
            }
        }
    }
}

/** The saved note tints are pale paper colours; as a small dot on white they
 *  need more body, so the same hue is drawn deeper. */
internal fun noteDot(hex: String): Color = when (hex.uppercase()) {
    "#E4EDE7" -> Color(0xFF4FA37A)
    "#F7E8DF" -> Color(0xFFE0854A)
    "#E5E8F9" -> Color(0xFF6B7FE0)
    "#F4E5EE" -> Color(0xFFD0659C)
    "#F4EEDB" -> Color(0xFFCFA22B)
    else -> com.callmony.ui.kit.parseHexColor(hex)
}

/* BankSection — account cards with masked numbers, reveal/copy/share.
   Port of src/sections/BankSection.tsx. */

@Composable
fun BankSection(ownerId: String) {
    val C = C()
    val banks = AppStore.state.banks
    var revealed by remember { mutableStateOf(setOf<String>()) }
    var shareFor by remember { mutableStateOf<BankAccount?>(null) }

    val mine = remember(banks, ownerId) {
        banks.filter { it.ownerId == ownerId && it.deletedAt == null }.sortedByDescending { it.updatedAt }
    }
    val totalBalance = mine.sumOf { it.balance ?: 0.0 }

    if (mine.isEmpty()) {
        EmptyState(
            icon = "bank-outline",
            title = t("bk.noAccounts"),
            hint = t("bk.noAccountsHint"),
            actionLabel = t("bk.addAccount"),
            onAction = { UiStore.open(Overlay.BankEdit(null, ownerId)) },
        )
        return
    }

    fun toggleReveal(id: String) {
        revealed = if (revealed.contains(id)) revealed - id else revealed + id
    }

    Column {
        Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(small = true, label = t("bk.addAccount"), icon = "plus", onPress = { UiStore.open(Overlay.BankEdit(null, ownerId)) })
            if (totalBalance != 0.0) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Money(totalBalance, size = 16, weight = FontWeight.ExtraBold, compact = true)
                }
            }
        }
        mine.forEach { b ->
            Column(Modifier.padding(bottom = 8.dp)) {
                SwipeRow(
                    key = b.id,
                    left = listOf(SwipeAction(t("bk.showNumber"), "eye-outline", C.blue) { toggleReveal(b.id) }),
                    right = listOf(
                        SwipeAction(t("act.share"), "share-variant-outline", C.brand) { shareFor = b },
                        SwipeAction(t("act.delete"), "trash-can-outline", C.red) {
                            Confirm.ask(t("bk.deleteTitle"), t("bk.deleteMsg", mapOf("name" to (b.bankName ?: b.label))), t("act.delete"), danger = true) { ok ->
                                if (ok) { AppStore.deleteBank(b.id); Toasts.toastUndo() }
                            }
                        },
                    ),
                    onTap = { UiStore.open(Overlay.BankEdit(b.id, ownerId)) },
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.card)
                            .border(1.dp, C.line, RoundedCornerShape(16.dp)).padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
                    ) {
                        Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(C.chip), contentAlignment = Alignment.Center) {
                                MdiIcon("bank-outline", 20, C.brand)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(b.bankName ?: b.label, fontSize = F.body.sp, fontWeight = FontWeight.SemiBold, color = C.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                b.holderName?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, fontSize = F.tiny.sp, color = C.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            b.balance?.let { Money(it, size = 15, compact = true) }
                        }
                        if (!b.accountNumber.isNullOrEmpty()) {
                            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                val shown = b.id in revealed
                                Text(
                                    if (shown) b.accountNumber!! else maskAccount(b.accountNumber),
                                    fontSize = F.body.sp, color = C.ink, fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconBtn(if (shown) "eye-off-outline" else "eye-outline", { toggleReveal(b.id) }, size = 40, color = C.sub)
                                IconBtn("content-copy", {
                                    Platform.share.copyText(b.accountNumber!!)
                                    Toasts.toast(t("bk.detailsCopied"))
                                }, size = 40, color = C.sub)
                                IconBtn("share-variant-outline", { shareFor = b }, size = 40, color = C.sub)
                            }
                        } else Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }

    // share sheet
    shareFor?.let { b ->
        val text = buildString {
            append(b.bankName ?: b.label)
            b.holderName?.takeIf { it.isNotBlank() }?.let { append("\n${t("bk.holder")}: $it") }
            append("\n${t("bk.accountNumber")}: ${b.accountNumber?.ifEmpty { null } ?: t("bk.noNumber")}")
        }
        BottomSheet(title = t("bk.shareAsText"), onClose = { shareFor = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text, fontSize = F.body.sp, color = C.ink, lineHeight = 24.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.chip).padding(14.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn(label = t("act.copy"), icon = "content-copy", variant = "secondary", modifier = Modifier.weight(1f), onPress = {
                        Platform.share.copyText(text)
                        Toasts.toast(t("bk.detailsCopied"))
                        shareFor = null
                    })
                    Btn(label = t("act.share"), icon = "share-variant-outline", modifier = Modifier.weight(1f), onPress = {
                        Platform.share.shareText(text, b.bankName ?: b.label)
                        shareFor = null
                    })
                }
            }
        }
    }
}
