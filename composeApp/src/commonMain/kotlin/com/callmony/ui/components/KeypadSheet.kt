package com.callmony.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.Calls
import com.callmony.lib.Messengers
import com.callmony.lib.KeypadIndex
import com.callmony.lib.Overlay
import com.callmony.lib.UiStore
import com.callmony.model.contactOwnerId
import com.callmony.lib.displayName
import com.callmony.lib.nationalDigits
import com.callmony.lib.normalizePhone
import com.callmony.lib.ownerBalances
import com.callmony.lib.prettyPhone
import com.callmony.lib.primaryPhone
import com.callmony.platform.Platform
import com.callmony.ui.kit.Avatar
import com.callmony.ui.kit.C
import com.callmony.ui.kit.IconBtn
import com.callmony.ui.kit.keyDip
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.Money
import com.callmony.ui.kit.focusRing
import com.callmony.ui.kit.pressVeil
import com.callmony.ui.kit.Toasts
import com.callmony.ui.kit.vibrate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/* KeypadSheet — the dialer half-modal rising over Recents (260 ms slide).
   Port of src/components/KeypadSheet.tsx. */

/** Hoisted once — Regex objects compile on construction; constructing them
 *  inside the recomposing body meant a fresh compile on every keystroke. */
private val NON_DIGIT_RE = Regex("\\D")

private data class Key(val d: String, val letters: String? = null)

private val KEYS = listOf(
    Key("1"), Key("2", "ABC"), Key("3", "DEF"),
    Key("4", "GHI"), Key("5", "JKL"), Key("6", "MNO"),
    Key("7", "PQRS"), Key("8", "TUV"), Key("9", "WXYZ"),
    Key("*"), Key("0", "+"), Key("#"),
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun KeypadSheet() {
    val C = C()
    val close = { UiStore.keypadOpen = false }
    var number by remember { mutableStateOf("") }
    // v1.6.27 — pressed-state for the 12 keys: they use pointerInput +
    // detectTapGestures (long-press needs it), which BYPASSES the app-root
    // press veil (LocalIndication only reaches clickable/combinedClickable)
    // — the keypad keys never visibly reacted (user report: every input
    // should react when tapped). The pressed key now swaps its tile tone.
    var pressedKey by remember { mutableStateOf<String?>(null) }

    val contacts = AppStore.state.deviceContacts
    val countryCode = AppStore.state.settings.countryCode

    /* v1.6.16 FIX (slow open + typing lag + mid-typing kill):
       the contact index used to be built synchronously inside this composable
       — normalizing EVERY phone of EVERY contact with regexes on the UI
       thread, once per open, plus a per-row full-ledger scan per keystroke.
       Now KeypadIndex keeps the normalized index on a background dispatcher
       (shared across opens — the sheet itself opens with ZERO index work),
       and row balances come from a one-shot map instead of per-row scans. */
    KeypadIndex.ensure(contacts, countryCode, AppStore.scope)
    val index = KeypadIndex.entries

    val balByOwner = remember(AppStore.state.entries, AppStore.state.lists) {
        ownerBalances(AppStore.state.entries, AppStore.state.lists)
    }

    val digits = number.replace(NON_DIGIT_RE, "")

    /* live matches — phone prefix 4 > substring/suffix 3.5 > T9 3 */
    val matches = remember(digits, index, countryCode) {
        if (digits.length < 2) emptyList()
        else {
            val qnat = nationalDigits(digits, countryCode)
            val t9Keys = digits.filter { it in '2'..'9' }
            val out = mutableListOf<KeypadIndex.Entry>()
            outer@ for (c in index) {
                var score = -1.0
                if (c.t9Match(t9Keys)) score = 3.0
                for (t in c.phones) {
                    val (raw, norm, nat) = t
                    if (raw.startsWith(digits) || norm.startsWith(digits) || (qnat.isNotEmpty() && nat.startsWith(qnat))) {
                        score = 4.0; break
                    }
                    if (raw.contains(digits) || norm.contains(digits) || (qnat.isNotEmpty() && (nat.contains(qnat) || nat.endsWith(qnat)))) {
                        if (score < 3.5) score = 3.5; break
                    }
                }
                if (score > 0) {
                    c.score = score
                    out.add(c)
                    if (out.size >= 60) break@outer
                }
            }
            out.sortedWith(compareByDescending<KeypadIndex.Entry> { it.score }.thenBy { it.nameLower })
                .map { it.c }
        }
    }

    /* exact-match pill — ≥6 digits fully equal (uses the same index) */
    val exactMatch = remember(number, index, countryCode) {
        if (digits.length < 6) null
        else {
            val typed = normalizePhone(number, countryCode).replace(NON_DIGIT_RE, "")
            index.find { ix -> ix.phones.any { it.second == typed } }?.c
        }
    }

    fun pressKey(d: String) {
        vibrate(longArrayOf(10))
        if (number.length < 24) number += d
    }

    fun longPressKey(d: String) {
        if (d == "0") {
            // the press itself already typed the 0: turn it into the +
            number = number.removeSuffix("0") + "+"
            vibrate(longArrayOf(14))
            return
        }
        if (d in "2".."9") {
            val recordID = AppStore.state.contactX.find { it.speedDial == d }?.recordID
                ?: AppStore.state.settings.speedDial[d]
            val target = recordID?.let { rid -> contacts.find { it.recordID == rid } }
            // v1.6.27 — speed dial calls the FAVOURITE number first, like
            // every other dial surface in the app.
            val phone = primaryPhone(target)
            if (target != null && phone != null) {
                Toasts.toast("${t("act.call")} · ${displayName(target)}", "info")
                close()
                Calls.placeCallWithToast(phone)
                return
            }
            number = number.removeSuffix(d)
            UiStore.open(Overlay.SpeedDial)
        }
    }

    fun backspace() {
        if (number.isNotEmpty()) number = number.dropLast(1)
        vibrate(longArrayOf(8))
    }

    fun pasteFromClipboard() {
        val raw = Platform.share.readClipboard() ?: ""
        val strict = raw.replace(Regex("[\\s\\-().\u2013\u2014]"), "")
        var clean = if (Regex("^\\+?[0-9*#]+$").matches(strict)) strict else ""
        if (clean.isEmpty()) {
            val g = Regex("\\+?[0-9][0-9\\s\\-().\u2013\u2014]{6,}[0-9*#]").find(raw)
            if (g != null) {
                val d = g.value.replace(Regex("[\\s\\-().\u2013\u2014]"), "")
                if (d.replace(Regex("\\D"), "").length >= 9) clean = d
            }
        }
        if (clean.isEmpty()) {
            Toasts.toast(t("kp.noNumberInClipboard"), "info")
            return
        }
        number = clean.take(24)
        vibrate(longArrayOf(12))
        Toasts.toast(t("kp.pasted"))
    }

    fun onChangeNumber(text: String) {
        val compact = text.replace(Regex("[\\s\\-().\u2013\u2014]"), "")
        var clean: String? = if (Regex("^\\+?[0-9*#]+$").matches(compact)) compact.take(24) else null
        if (clean == null) {
            val g = Regex("\\+?[0-9][0-9\\s\\-().\u2013\u2014]{6,}[0-9*#]").find(text)
            if (g != null) {
                val d = g.value.replace(Regex("[\\s\\-().\u2013\u2014]"), "")
                if (d.replace(Regex("\\D"), "").length >= 9) clean = d.take(24)
            }
        }
        if (clean == null) {
            val dialable = text.replace(Regex("[^0-9*+#]"), "")
            clean = dialable.take(24).ifEmpty { null }
        }
        if (clean == null) {
            if (text.trim().isNotEmpty()) Toasts.toast(t("kp.noNumberInClipboard"), "info")
            return
        }
        val cleanedSomething = clean != text.replace(Regex("[\\s\\-().\u2013\u2014]"), "").take(24)
        number = clean
        if (cleanedSomething) {
            vibrate(longArrayOf(12))
            Toasts.toast(t("kp.pasted"))
        }
    }

    fun call() {
        if (number.isEmpty()) {
            // like every phone: call on an empty display brings back the last
            // number dialled, a second press calls it
            val last = AppStore.state.recents.firstOrNull { it.direction == "outgoing" }?.phone
                ?: AppStore.state.systemCalls.firstOrNull { it.type == 2 }?.number
            if (last.isNullOrBlank()) Toasts.toast(t("kp.enterNumber"), "info") else number = last
            return
        }
        vibrate(longArrayOf(16))
        close()
        when (Calls.placeCall(number)) {
            "blocked" -> Toasts.toast(t("cd.blocked"), "error")
            "denied", "dialer" -> Toasts.toast(t("cl.continuedInDialer"), "info")
            "failed" -> Toasts.toast(t("act.call") + " ✕", "error")
        }
    }

    fun addContact() {
        if (number.isEmpty()) return
        close()
        UiStore.open(Overlay.ContactNew(phone = number))
    }

    // panel
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(C.card),
            // v1.6.26: no navigationBarsPadding — the keypad sheet anchors on
            // top of the always-visible app nav inside the content area.
    ) {
        // grabber — v1.6.39: slimmer (the compact-container spec)
        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(C.line))
        }
        // header: speed-dial grid · Keypad · ✕ — v1.6.39: 36dp (compact)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(36.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { UiStore.open(Overlay.SpeedDial) },
                contentAlignment = Alignment.Center,
            ) { MdiIcon("view-grid-outline", 20, C.sub) }
            Text(
                t("nav.keypad"),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = C.sub,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            IconBtn("close", close, size = 36)
        }
        // live matches — v1.6.27 — THE "KEYPAD PUSHED UNDER THE NAVBAR" FIX.
        // The list used heightIn(max=250): with matches + exact pill + number
        // display + the 12-key grid + the action row the panel exceeded the
        // content area, and a bottom-anchored Column CLIPS ITS TAIL — the
        // bottom rows of the keypad ended up UNDER the always-visible nav.
        // The list is now a WEIGHTED child (fill=false): it takes whatever
        // space is LEFT above the fixed keypad portion, scrolls inside it,
        // and the keypad grid + action row stay anchored above the nav no
        // matter how many matches there are (contacts at the top, keypad
        // exactly where it was — the user's expected behavior).
        if (matches.isNotEmpty()) {
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(horizontal = 10.dp),
            ) {
                itemsIndexed(matches, key = { i, c -> "$i-${c.recordID}" }) { _, c ->
                    val bal = balByOwner[contactOwnerId(c.recordID)] ?: 0.0
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                // v1.6.27 — the FAVOURITE number dials first
                                // (ContactX.primaryPhone → first phone).
                                val phone = primaryPhone(c)
                                if (phone != null) {
                                    close()
                                    Calls.placeCallWithToast(phone)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Avatar(c, size = 36)
                        Column(Modifier.weight(1f)) {
                            Text(
                                displayName(c),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = C.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                // show the favourite number first (v1.6.27)
                                primaryPhone(c)?.let { prettyPhone(it, countryCode) } ?: t("cd.noPhone"),
                                fontSize = 13.sp,
                                color = C.faint,
                                maxLines = 1,
                            )
                        }
                        if (bal != 0.0) Money(bal, signed = true, colorize = true, compact = true, size = 13)
                    }
                }
            }
        }
        // exact-match pill
        if (exactMatch != null) {
            Row(
                Modifier
                    .padding(top = 3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(C.brandSoft)
                    .clickable {
                        close()
                        UiStore.open(Overlay.Contact(exactMatch.recordID))
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Avatar(exactMatch, size = 20)
                Text(
                    displayName(exactMatch),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = C.brand,
                )
            }
        }
        // the number: a real native field (Copy, Cut, Paste, Select all) with
        // the system keyboard held back; the grid below does the typing
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).heightIn(min = 56.dp, max = 68.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.size(44.dp)) // balances the backspace: the number sits dead centre
            NoImeNumberField(
                value = number,
                onValueChange = { onChangeNumber(it) },
                fontSizeSp = when {
                    number.length <= 11 -> 34
                    number.length <= 14 -> 28
                    number.length <= 18 -> 23
                    else -> 19
                },
                textColor = C.ink,
                cursorColor = C.brand,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .pressVeil(corner = 10.dp),
            )
            // paste + backspace
            if (number.isEmpty()) {
                IconBtn("content-paste", { pasteFromClipboard() }, size = 44, color = C.sub)
            } else {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onLongClick = { number = ""; vibrate(longArrayOf(24)) },
                            onClick = { backspace() },
                        ),
                    contentAlignment = Alignment.Center,
                ) { MdiIcon("backspace-outline", 24, C.sub) }
            }
        }
        if (number.isNotEmpty() && exactMatch == null) Spacer(Modifier.height(2.dp))
        // 3×4 grid of soft pill keys, letters under the digits
        com.callmony.ui.kit.LtrOnly {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (row in listOf(0, 3, 6, 9)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (k in KEYS.subList(row, row + 3)) {
                        Column(
                            Modifier
                                .weight(1f)
                                .height(62.dp)
                                .keyDip(pressedKey == k.d)
                                .clip(CircleShape)
                                // v1.6.27 — pressed-state feedback (the keys
                                // bypass LocalIndication, see pressedKey above)
                                .background(if (pressedKey == k.d) C.brandSoft else C.tile)
                                .semantics {
                                    role = Role.Button
                                    onClick { pressKey(k.d); true }
                                }
                                .pointerInput(k.d) {
                                    detectTapGestures(
                                        onPress = {
                                            pressedKey = k.d
                                            pressKey(k.d)
                                            tryAwaitRelease()
                                            pressedKey = null
                                        },
                                        onLongPress = { longPressKey(k.d) },
                                    )
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(k.d, fontSize = 28.sp, lineHeight = 31.sp, fontWeight = FontWeight.Medium, color = if (k.d == "*" || k.d == "#") C.sub else C.ink)
                            if (k.letters != null) {
                                Text(
                                    k.letters,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = C.faint,
                                    letterSpacing = 1.5.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        // message, call, save: one row, the call button takes the width
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val on = number.isNotEmpty()
            Box(
                Modifier.size(58.dp).clip(CircleShape).background(C.tile)
                    .clickable(enabled = on) { close(); Messengers.smsLink(number) },
                contentAlignment = Alignment.Center,
            ) { MdiIcon("message-text-outline", 23, if (on) C.brand else C.faint) }
            Row(
                Modifier.weight(1f).height(58.dp).clip(CircleShape).background(C.brand).clickable { call() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
            ) {
                MdiIcon("phone", 24, C.onBrand)
                Text(t("act.call"), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = C.onBrand, maxLines = 1)
            }
            Box(
                Modifier.size(58.dp).clip(CircleShape).background(C.tile)
                    .clickable(enabled = on) { addContact() },
                contentAlignment = Alignment.Center,
            ) { MdiIcon("account-plus-outline", 23, if (on) C.brand else C.faint) }
        }
    }
}
