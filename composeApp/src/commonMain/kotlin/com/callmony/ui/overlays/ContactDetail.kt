package com.callmony.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.Calls
import com.callmony.lib.Messengers
import com.callmony.lib.Overlay
import com.callmony.lib.UiStore
import com.callmony.model.contactOwnerId
import com.callmony.lib.displayName
import com.callmony.lib.durationStr
import com.callmony.lib.fd
import com.callmony.lib.fdEpoch
import com.callmony.lib.ft
import com.callmony.lib.money
import com.callmony.lib.normalizePhone
import com.callmony.lib.openListsPending
import com.callmony.lib.ownerFullBalance
import com.callmony.lib.prettyPhone
import com.callmony.lib.primaryPhone
import com.callmony.lib.shareContactVcard
import com.callmony.model.DeviceContact
import com.callmony.model.DevicePhone
import com.callmony.model.SocialLink
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.ui.components.BottomSheet
import com.callmony.ui.components.LongPressText
import com.callmony.ui.components.PressableRow
import com.callmony.ui.components.Sheet
import com.callmony.ui.kit.Avatar
import com.callmony.ui.kit.Btn
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Field
import com.callmony.ui.kit.IconBtn
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.Money
import com.callmony.ui.kit.Divider
import com.callmony.ui.kit.Pill
import com.callmony.ui.kit.Segmented
import com.callmony.ui.kit.Spinner
import com.callmony.ui.kit.Toasts
import com.callmony.ui.sections.BankSection
import com.callmony.ui.sections.LedgerSection
import com.callmony.ui.sections.ListsSection
import com.callmony.ui.sections.NotesSection
import com.callmony.ui.sections.RemindersSection
import com.callmony.ui.components.ScrollRow

/* ContactDetail — nav-bar header (avatar · name · number · pencil · star · ⋯),
   balance line, the 6×2 quick-action grid, segmented sections and the Info
   tab with per-contact call history. Port of src/overlays/ContactDetail.tsx. */

private val SOCIAL_APPS = listOf(
    Triple("telegram", "Telegram", "send"),
    Triple("whatsapp", "WhatsApp", "whatsapp"),
    Triple("signal", "Signal", "shield-half-full"),
    Triple("viber", "Viber", "phone-classic"),
    Triple("instagram", "Instagram", "instagram"),
    Triple("x", "X", "twitter"),
    Triple("other", "Other", "link-variant"),
)

private fun socialIcon(app: String): String = SOCIAL_APPS.find { it.first == app }?.third ?: "link-variant"

internal fun socialUrl(link: SocialLink): String {
    val h = link.handle.trim()
    if (h.startsWith("http://", true) || h.startsWith("https://", true)) return h
    val name = h.removePrefix("@")
    val cc = AppStore.state.settings.countryCode
    // the chat apps that are addressed by phone number
    val intl = normalizePhone(h, cc)
    val isNumber = h.none { it.isLetter() } && h.count { it.isDigit() } >= 7
    return when (link.app) {
        "telegram" -> if (isNumber) "https://t.me/+$intl" else "https://t.me/$name"
        "whatsapp" -> "https://wa.me/$intl"
        "signal" -> if (isNumber) "https://signal.me/#p/+$intl" else "https://$h"
        "viber" -> if (isNumber) "viber://chat?number=%2B$intl" else "https://$h"
        "instagram" -> "https://instagram.com/$name"
        "x" -> "https://x.com/$name"
        "facebook" -> "https://facebook.com/$name"
        "tiktok" -> "https://tiktok.com/@$name"
        "linkedin" -> if (h.contains("/")) "https://$h" else "https://linkedin.com/in/$name"
        else -> if (h.contains("://")) h else "https://$h"
    }
}

@Composable
fun ContactDetailOverlay(recordID: String, initialSeg: String? = null) {
    val C = C()
    val pop = { UiStore.pop() }
    val contact = AppStore.state.deviceContacts.find { it.recordID == recordID }
    val entries = AppStore.state.entries
    val lists = AppStore.state.lists
    val countryCode = AppStore.state.settings.countryCode
    var seg by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialSeg ?: "ledger") }
    var numPicker by remember { mutableStateOf<String?>(null) } // "call" | "sms" | "whatsapp"
    var moreOpen by remember { mutableStateOf(false) }
    var socialSheet by remember { mutableStateOf<String?>(null) }
    var phoneSheet by remember { mutableStateOf<String?>(null) }
    var tgPicker by remember { mutableStateOf(false) }
    var emailPicker by remember { mutableStateOf(false) }
    var bodyReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { bodyReady = true }

    if (contact == null) {
        Sheet(title = t("cd.notFound"), subtitle = t("cd.notFoundHint"), onBack = pop) {
            Text(t("cd.notFoundHint"), color = C.sub, fontSize = F.body.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 30.dp))
        }
        return
    }

    val ownerId = contactOwnerId(contact.recordID)
    val xEntry = AppStore.contactXOf(contact.recordID)
    val socials = xEntry?.socials ?: emptyList()
    val isFav = xEntry?.favorite == true
    val balance = ownerFullBalance(entries, lists, ownerId)
    val pendingLists = openListsPending(lists, ownerId)
    val phone = primaryPhone(contact)
    val email = contact.emails.firstOrNull()?.address

    fun dedupePhones(): List<DevicePhone> {
        val seen = mutableSetOf<String>()
        val out = mutableListOf<DevicePhone>()
        contact.phones.forEach { p ->
            val key = normalizePhone(p.number, countryCode).replace(Regex("\\D"), "").ifEmpty { p.number.replace(Regex("\\D"), "") }
            if (seen.add(key)) out.add(p)
        }
        return out
    }

    fun fireAction(action: String, number: String?) {
        if (number == null) {
            Toasts.toast(t("cd.noPhone"), "error")
            return
        }
        when (action) {
            "call" -> Calls.placeCallWithToast(number)
            "sms" -> Messengers.smsLink(number)
            "whatsapp" -> {
                val text = when {
                    balance > 0.005 -> t("msg.theyOwe", mapOf("name" to displayName(contact), "amount" to money(balance), "date" to fdEpoch(com.callmony.lib.now())))
                    balance < -0.005 -> t("msg.youOwe", mapOf("name" to displayName(contact), "amount" to money(-balance)))
                    else -> null
                }
                Messengers.waLink(number, text)
            }
        }
        numPicker = null
    }

    fun runAction(action: String) {
        if (dedupePhones().isEmpty()) {
            Toasts.toast(t("cd.noPhone"), "error")
            return
        }
        numPicker = action
    }

    // v1.6.26 — THE FIRST ICON ROW, REBUILT (user reports: "make the first
    // icons row scrollable and remove the ledger icon from the first row,
    // but its last icon should be a More icon that doesn't scroll with the
    // others"). The row is now: a SIDE-SCROLLING strip of the communication
    // actions (Call · SMS · WhatsApp · Telegram · Email) with a FIXED More
    // tile pinned at the end that never scrolls away. The old 6×2 grid and
    // its Ledger/Bank/Lists/Notes/Reminders/Info tiles are GONE — those
    // destinations live in the segmented tabs right below (which now carry
    // their own icons), and the full action set lives in the More grid.
    val scrollActions = listOf(
        Triple("phone", t("act.call")) { runAction("call") },
        Triple("message-text-outline", t("act.sms")) { runAction("sms") },
        Triple("whatsapp", t("act.whatsapp")) { runAction("whatsapp") },
        Triple("send", t("act.telegram")) { tgPicker = true },
        Triple("dots-horizontal-circle-outline", t("cd.more")) { moreOpen = true },
    )

    fun toggleFav() {
        AppStore.toggleFavorite(contact.recordID)
        Toasts.toast(if (isFav) t("cd.removedFromFavorites") else t("cd.addToFavorites"))
    }

    fun copyNumber() {
        if (phone != null) {
            Platform.share.copyText(phone)
            Toasts.toast(t("cd.numberCopied"))
        }
    }

    val scroll = rememberScrollState()
    // the bar takes the name over once the big one has scrolled away
    val nameGone = with(androidx.compose.ui.platform.LocalDensity.current) { 124.dp.toPx() }
    val named by remember(nameGone) { androidx.compose.runtime.derivedStateOf { scroll.value > nameGone } }
    val numberLine = phone?.let { prettyPhone(it, countryCode) } ?: contact.company ?: t("cd.noPhone")
    val lastCall = remember(contact, AppStore.state.systemCalls) {
        val mine = contact.phones.map { normalizePhone(it.number, countryCode).replace(Regex("\\D"), "") }.toSet()
        AppStore.state.systemCalls.filter { normalizePhone(it.number, countryCode).replace(Regex("\\D"), "") in mine }.maxByOrNull { it.date }
    }
    Sheet(
        title = if (named) displayName(contact) else "",
        onBack = pop,
        avatar = if (named) ({ Avatar(contact, size = 34) }) else null,
        headerRight = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(CircleShape).clickable { UiStore.open(Overlay.ContactEdit(recordID)) }, contentAlignment = Alignment.Center) {
                    MdiIcon("pencil-outline", 21, C.ink)
                }
                Box(Modifier.size(42.dp).clip(CircleShape).clickable { toggleFav() }, contentAlignment = Alignment.Center) {
                    MdiIcon(if (isFav) "star" else "star-outline", 20, if (isFav) Color(0xFFb97d10) else C.ink)
                }
                Box(Modifier.size(42.dp).clip(CircleShape).clickable { moreOpen = true }, contentAlignment = Alignment.Center) {
                    MdiIcon("dots-vertical", 21, C.ink)
                }
            }
        },
        scrollable = false,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                // the round + floats over the end of the page
                .padding(bottom = 96.dp),
        ) {
            // who it is
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(contact, size = 84)
                Text(
                    displayName(contact), fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, color = C.ink,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp),
                )
                // tap: every number · hold: copy
                LongPressText(
                    text = numberLine,
                    onLong = { copyNumber() },
                    onTap = if (phone != null) ({ runAction("call") }) else null,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (phone != null && Calls.isBlocked(phone)) Box(Modifier.padding(top = 6.dp)) { Pill(t("cd.blocked"), "red") }
            }
            // what to do: calling is the one that stands out
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                scrollActions.forEachIndexed { i, (icon, label, run) ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (i == 0) C.brand else C.tile)
                            .clickable { run() }
                            .padding(vertical = 11.dp, horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        MdiIcon(icon, 22, if (i == 0) C.onBrand else C.ink)
                        com.callmony.ui.kit.FitText(label, 12, if (i == 0) C.onBrand else C.ink, FontWeight.Medium, minSize = 9)
                    }
                }
            }
            // where you two stand, and when you last spoke
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 6.dp)
                    .clip(RoundedCornerShape(22.dp)).background(C.tile),
            ) {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = if (lastCall == null) 14.dp else 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        when {
                            balance > 0.005 -> MdiIcon("arrow-bottom-left", 15, C.green)
                            balance < -0.005 -> MdiIcon("arrow-top-right", 15, C.red)
                            else -> MdiIcon("scale-balance", 15, C.ink)
                        }
                        Text(
                            when {
                                balance > 0.005 -> t("cd.theyOweYou")
                                balance < -0.005 -> t("cd.youOweThem")
                                else -> t("lg.net")
                            },
                            fontSize = F.small.sp, color = C.sub, fontWeight = FontWeight.Medium,
                        )
                    }
                    if (AppStore.state.settings.hideBalances) Text("•••", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = C.faint)
                    else com.callmony.ui.kit.FitText(
                        money(kotlin.math.abs(balance)), 32,
                        if (balance > 0.005) C.green else if (balance < -0.005) C.red else C.ink,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (kotlin.math.abs(pendingLists) > 0.005) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(t("lg.openLists"), fontSize = F.tiny.sp, color = C.sub)
                            Money(pendingLists, signed = true, size = F.tiny, compact = true)
                        }
                    }
                }
                if (lastCall != null) Row(
                    Modifier.fillMaxWidth().clickable { seg = "info" }.padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 13.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val missed = lastCall.type == 3 || lastCall.type == 5 || lastCall.type == 6
                    MdiIcon(if (missed) "phone-missed" else if (lastCall.type == 2) "phone-outgoing" else "phone-incoming", 16, if (missed) C.red else C.ink)
                    Text(
                        "${com.callmony.lib.dayGroup(lastCall.date)}, ${ft(lastCall.date)}" + if (lastCall.duration > 0) " · ${durationStr(lastCall.duration)}" else "",
                        fontSize = F.small.sp, color = C.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    Text(t("cd.callHistory"), fontSize = F.tiny.sp, color = C.sub, maxLines = 1)
                    MdiIcon("chevron-right", 18, C.sub)
                }
            }
            Segmented(
                listOf(
                    Triple("ledger", t("tab.ledger"), null),
                    Triple("lists", t("tab.lists"), null),
                    Triple("notes", t("tab.notes"), null),
                    Triple("bank", t("tab.bank"), null),
                    Triple("reminders", t("tab.reminders"), null),
                    Triple("info", t("tab.info"), null),
                ),
                seg,
                iconOf = { key ->
                    when (key) {
                        "ledger" -> "book-outline"
                        "lists" -> "format-list-checks"
                        "notes" -> "note-text-outline"
                        "bank" -> "bank-outline"
                        "reminders" -> "bell-outline"
                        else -> "information-outline"
                    }
                },
                inset = 16.dp,
            ) { seg = it }
            // v1.6.18 — SECTION SEPARATION; v1.6.25 compact (4dp system):
            // 6dp to the hairline, 8dp to the tab body card, 16dp card
            // corners, 10dp inset.
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp)) {
                if (!bodyReady) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 34.dp), contentAlignment = Alignment.Center) { Spinner(22) }
                } else {
                    when (seg) {
                        "lists" -> ListsSection(ownerId)
                        "notes" -> NotesSection(ownerId)
                        "bank" -> BankSection(ownerId)
                        "reminders" -> RemindersSection(ownerId = ownerId)
                        "info" -> ContactInfo(
                            contact = contact,
                            socials = socials,
                            onPhoneOptions = { phoneSheet = it },
                            onAddSocial = { socialSheet = it },
                            onRemoveSocial = { AppStore.removeSocial(recordID, it) },
                        )
                        else -> LedgerSection(ownerId)
                    }
                }
            }
        }
    }

    // number picker
    numPicker?.let { action ->
        NumberPickerSheet(
            phones = dedupePhones(),
            countryCode = countryCode,
            // v1.6.18 — the row icon matches the action the sheet was opened
            // for: a call icon when Call was tapped, a message icon for SMS.
            actionIcon = when (action) { "sms" -> "message-text-outline"; "whatsapp" -> "whatsapp"; else -> "phone" },
            onPick = { fireAction(action, it) },
            onClose = { numPicker = null },
            onAddEdit = {
                numPicker = null
                UiStore.open(Overlay.ContactEdit(recordID))
            },
            // v1.6.26 — favourite-number stars in the chooser
            recordID = recordID,
            favouriteNumber = xEntry?.primaryPhone,
        )
    }

    // telegram chooser
    if (tgPicker) {
        TelegramPickerSheet(
            socials = socials.filter { it.app == "telegram" },
            numbers = dedupePhones().map { it.number },
            countryCode = countryCode,
            onClose = { tgPicker = false },
            onAddHandle = { tgPicker = false; socialSheet = "telegram" },
            onAddEditNumbers = { tgPicker = false; UiStore.open(Overlay.ContactEdit(recordID)) },
        )
    }

    // email chooser
    if (emailPicker) {
        EmailPickerSheet(
            emails = contact.emails.map { it.address },
            onClose = { emailPicker = false },
            onAddEdit = { emailPicker = false; UiStore.open(Overlay.ContactEdit(recordID)) },
        )
    }

    // ＋ add-to-contact chooser — v1.6.18: GONE; everything lives in the
    // More sheet now (see below).

    // more sheet — v1.6.26 REBUILD AS A GRID (user report: "when it is
    // clicked it should show all in a grid: the social media icons + what
    // is in the first row icons + add new social media/link + an edit
    // button; social media or links should have labels when created").
    // Layout: [Quick actions grid — the first-row icons] → [Social grid —
    // every saved social WITH ITS LABEL + per-number WhatsApp/Telegram]
    // containing the ＋ Add tile and the Edit tile → the Add-to rows →
    // general actions → Block/Unblock (kept from v1.6.18 — nothing lost).
    // v1.6.25 crash-safety note: NO inner verticalScroll — BottomSheet
    // already scrolls (the nested-scrollable measure crash fix).
    if (moreOpen) {
        val blockedNow = phone != null && Calls.isBlocked(phone)
        BottomSheet(title = displayName(contact), onClose = { moreOpen = false }) {
            Column {
                // quick actions grid — the first-row icons
                Text(t("cd.quickActions"), fontSize = F.small.sp, fontWeight = FontWeight.ExtraBold, color = C.sub, modifier = Modifier.padding(bottom = 8.dp))
                MoreGrid(
                    buildList {
                        add(MoreTileSpec("phone", t("act.call"), C.brand) { moreOpen = false; runAction("call") })
                        add(MoreTileSpec("message-text-outline", t("act.sms"), C.brand) { moreOpen = false; runAction("sms") })
                        add(MoreTileSpec("whatsapp", t("act.whatsapp"), C.ink) { moreOpen = false; runAction("whatsapp") })
                        add(MoreTileSpec("send", t("act.telegram"), C.blue) { moreOpen = false; tgPicker = true })
                        add(MoreTileSpec("email-outline", t("act.email"), C.amber) { moreOpen = false; emailPicker = true })
                    },
                )
                Divider()
                // social grid — saved socials (with their labels) + every
                // number's WhatsApp/Telegram + the Add and Edit tiles
                Text(t("cd.socialLinks"), fontSize = F.small.sp, fontWeight = FontWeight.ExtraBold, color = C.sub, modifier = Modifier.padding(bottom = 8.dp))
                MoreGrid(
                    buildList {
                        dedupePhones().forEach { p ->
                            val digits = normalizePhone(p.number, countryCode).replace(Regex("\\D"), "")
                            if (digits.length >= 7) {
                                add(MoreTileSpec("whatsapp", "WhatsApp", C.ink) { Messengers.waLink(p.number) })
                                add(MoreTileSpec("send", "Telegram", C.blue) { Messengers.tgLink(p.number) })
                            }
                        }
                        socials.forEach { s ->
                            val label = s.label.ifEmpty { SOCIAL_APPS.find { it.first == s.app }?.second ?: s.app }
                            add(MoreTileSpec(socialIcon(s.app), label, C.sub) {
                                Platform.share.openUrl(socialUrl(s))
                            })
                        }
                    },
                )
                Divider()
                // add-to group
                Text(t("cd.addTo"), fontSize = F.small.sp, fontWeight = FontWeight.ExtraBold, color = C.sub, modifier = Modifier.padding(bottom = 2.dp))
                listOf(
                    Triple("phone-plus", t("ce.addPhone")) { moreOpen = false; UiStore.open(Overlay.ContactEdit(recordID)) },
                    Triple("email-plus-outline", t("ce.addEmail")) { moreOpen = false; UiStore.open(Overlay.ContactEdit(recordID)) },
                    Triple("link-plus", t("ce.addSocial")) { moreOpen = false; socialSheet = "telegram" },
                ).forEach { (icon, label, run) ->
                    PressableRow(onClick = { run() }) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MdiIcon(icon, 20, C.ink)
                            Text(label, fontSize = 16.sp, color = C.ink)
                        }
                    }
                }
                Divider()
                // general group
                listOf(
                    Triple("pencil-outline", t("cd.editContact")) { UiStore.open(Overlay.ContactEdit(recordID)) },
                    Triple("card-account-details-outline", t("cd.shareVcard")) { shareContactVcard(contact) },
                    Triple("email-outline", t("act.email")) { email?.let { Messengers.mailTo(it) } ?: Toasts.toast(t("cd.noEmail"), "error") },
                    Triple("content-copy", t("cd.copyNumber")) { copyNumber() },
                    Triple("dialpad", t("cd.openInDialer")) { phone?.let { Platform.calls.dial(it) } ?: Toasts.toast(t("cd.noPhone"), "error") },
                ).forEach { (icon, label, run) ->
                    PressableRow(onClick = { moreOpen = false; run() }) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MdiIcon(icon, 20, C.ink)
                            Text(label, fontSize = 16.sp, color = C.ink)
                        }
                    }
                }
                Divider()
                // v1.6.18 — block / unblock (in-app block list; calls from the
                // keypad / detail / search show the blocked notice)
                val blockLabel = if (blockedNow) t("cd.unblockContact") else t("cd.blockContact")
                PressableRow(onClick = {
                    if (phone != null) {
                        AppStore.toggleBlocked(phone)
                        Toasts.toast(if (blockedNow) t("cd.numberUnblocked") else t("cd.numberBlocked"))
                        moreOpen = false
                    } else Toasts.toast(t("cd.noPhone"), "error")
                }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MdiIcon(if (blockedNow) "lock-off-outline" else "lock-outline", 20, if (blockedNow) C.green else C.red)
                        Column(Modifier.weight(1f)) {
                            Text(blockLabel, fontSize = 16.sp, color = if (blockedNow) C.green else C.red)
                            Text(t("cd.blockedHint"), fontSize = F.tiny.sp, color = C.faint, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    // add-social sheet
    socialSheet?.let { app ->
        AddSocialSheet(
            initialApp = app,
            phoneNumber = phone,
            countryCode = countryCode,
            onClose = { socialSheet = null },
            // v1.6.26 — socials get a LABEL when created (user report:
            // "social media or links should have labels when created") —
            // shown on the More-grid tile and the Info tab.
            onSave = { a, handle, label ->
                AppStore.addSocial(recordID, a, handle, label)
                Toasts.toast("${t("ce.addSocial")} ✓")
            },
        )
    }

    // per-phone options
    phoneSheet?.let { number ->
        BottomSheet(title = prettyPhone(number, countryCode), onClose = { phoneSheet = null }) {
            Column {
                listOf(
                    Triple("phone", t("act.call")) { Calls.placeCallWithToast(number) },
                    Triple("whatsapp", t("act.whatsapp")) { Messengers.waLink(number) },
                    Triple("message-text-outline", t("act.sms")) { Messengers.smsLink(number) },
                    Triple("content-copy", t("act.copy")) { Platform.share.copyText(number); Toasts.toast(t("act.copied")) },
                    Triple("star", t("cd.setPrimary")) {
                        AppStore.setPrimaryPhone(recordID, number)
                        Toasts.toast(t("cd.primaryUpdated"))
                    },
                ).forEach { (icon, label, run) ->
                    PressableRow(onClick = { phoneSheet = null; run() }) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MdiIcon(icon, 20, C.ink)
                            Text(label, fontSize = 16.sp, color = C.ink)
                        }
                    }
                }
            }
        }
    }
}

/* ---------------- Info tab ---------------- */

@Composable
fun ContactInfo(
    contact: DeviceContact,
    socials: List<SocialLink>,
    onPhoneOptions: (String) -> Unit,
    onAddSocial: (String) -> Unit,
    onRemoveSocial: (String) -> Unit,
) {
    val C = C()
    val countryCode = AppStore.state.settings.countryCode
    val systemCalls = AppStore.state.systemCalls

    /* call history — the real system log matched against every number */
    val history = remember(contact.recordID, systemCalls) {
        val myNumbers = contact.phones.map { normalizePhone(it.number, countryCode).replace(Regex("\\D"), "") }.toSet()
        systemCalls.filter { c -> normalizePhone(c.number, countryCode).replace(Regex("\\D"), "") in myNumbers }
            .sortedByDescending { it.date }
            .take(10)
    }

    fun copy(text: String) { Platform.share.copyText(text); Toasts.toast(t("act.copied")) }

    Column {
        if (contact.phones.isNotEmpty()) {
            InfoBlock(t("cd.phones")) {
                contact.phones.forEach { p ->
                    InfoLine(
                        "phone-outline", prettyPhone(p.number, countryCode), phoneLabel(p.label),
                        onPress = { onPhoneOptions(p.number) },
                    ) {
                        if (contact.phones.size > 1 && isPrimaryMark(p.number, contact)) MdiIcon("star", 16, C.amber)
                        IconBtn("content-copy", { copy(p.number) }, size = 40, color = C.sub)
                        IconBtn("phone", { Calls.placeCallWithToast(p.number) }, size = 40, color = C.brand)
                    }
                }
            }
        }
        if (contact.emails.isNotEmpty()) {
            InfoBlock(t("cd.emails")) {
                contact.emails.forEach { e ->
                    InfoLine("email-outline", e.address, phoneLabel(e.label), onPress = { Messengers.mailTo(e.address) }) {
                        IconBtn("content-copy", { copy(e.address) }, size = 40, color = C.sub)
                    }
                }
            }
        }
        InfoBlock(t("cd.socials")) {
            contact.phones.forEach { p ->
                if (normalizePhone(p.number, countryCode).count { it.isDigit() } >= 7) {
                    val pretty = prettyPhone(p.number, countryCode)
                    InfoLine("whatsapp", "WhatsApp", pretty, tint = C.ink, onPress = { Messengers.waLink(p.number) }) {
                        MdiIcon("open-in-new", 18, C.faint)
                    }
                    InfoLine("send", "Telegram", pretty, tint = C.blue, onPress = { Messengers.tgLink(p.number) }) {
                        MdiIcon("open-in-new", 18, C.faint)
                    }
                }
            }
            socials.forEach { s ->
                InfoLine(
                    socialIcon(s.app),
                    s.label.ifEmpty { SOCIAL_APPS.find { it.first == s.app }?.second ?: s.app },
                    s.handle,
                    onPress = { Platform.share.openUrl(socialUrl(s)) },
                ) { IconBtn("trash-can-outline", { onRemoveSocial(s.id) }, size = 40, danger = true) }
            }
            InfoLine("plus", t("ce.addSocial"), tint = C.brand, onPress = { onAddSocial("telegram") })
        }
        contact.birthday?.let {
            InfoBlock(t("cd.birthday")) {
                val ownerId = contactOwnerId(contact.recordID)
                val has = AppStore.state.reminders.any { r -> r.ownerId == ownerId && r.kind == "birthday" && r.deletedAt == null }
                InfoLine(
                    "cake-variant-outline",
                    if (it.startsWith("--")) com.callmony.lib.fdShort("2000${it.drop(1)}") else fd(it),
                ) {
                    if (!has) IconBtn("bell-plus-outline", {
                        com.callmony.lib.nextBirthdayAt(it)?.let { at ->
                            AppStore.saveReminder(
                                com.callmony.model.Reminder(
                                    id = com.callmony.lib.uid(), ownerId = ownerId,
                                    title = "${t("cd.birthday")} · ${displayName(contact)}",
                                    kind = "birthday", dueAt = at, repeat = "yearly",
                                )
                            )
                            Toasts.toast(t("rm.savedCountdown", mapOf("left" to com.callmony.lib.timeLeftStr(at))))
                        }
                    }, size = 40, color = C.brand)
                }
            }
        }
        if (!contact.company.isNullOrEmpty() || !contact.jobTitle.isNullOrEmpty()) {
            InfoBlock(t("cd.work")) {
                InfoLine("domain", contact.company?.ifEmpty { null } ?: contact.jobTitle!!, contact.jobTitle.takeIf { !contact.company.isNullOrEmpty() })
            }
        }
        if (contact.addresses.isNotEmpty()) {
            InfoBlock(t("cd.addresses")) {
                contact.addresses.forEach { a ->
                    InfoLine("map-marker-outline", a.formatted, phoneLabel(a.label), onPress = { copy(a.formatted) })
                }
            }
        }
        contact.note?.let {
            if (it.isNotEmpty()) InfoBlock(t("ce.note")) { Text(it, fontSize = 15.sp, color = C.ink, modifier = Modifier.padding(vertical = 6.dp)) }
        }
        InfoBlock(t("cd.callHistory")) {
            if (history.isEmpty()) Text(t("cd.noCallsYet"), fontSize = F.small.sp, color = C.sub, modifier = Modifier.padding(vertical = 6.dp))
            history.forEach { c ->
                val (dir, icon, tint) = when (c.type) {
                    2 -> Triple("outgoing", "phone-outgoing", C.brand)
                    3, 5, 6 -> Triple("missed", "phone-missed", C.red)
                    else -> Triple("incoming", "phone-incoming", C.green)
                }
                InfoLine(
                    icon, t("cd.$dir"),
                    "${relTimeOf(c.date)} · ${ft(c.date)}" + if (c.duration > 0) " · ${durationStr(c.duration)}" else "",
                    tint = tint, onPress = { Calls.placeCallWithToast(c.number) },
                )
            }
        }
    }
}

private fun relTimeOf(epoch: Long): String = com.callmony.lib.relTime(epoch)

private fun isPrimaryMark(number: String, contact: DeviceContact): Boolean {
    val p = primaryPhone(contact) ?: return false
    return p.replace(Regex("\\D"), "") == number.replace(Regex("\\D"), "")
}

@Composable
private fun InfoBlock(title: String, children: @Composable () -> Unit) {
    val C = C()
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
        Text(title, fontSize = F.tiny.sp, fontWeight = FontWeight.SemiBold, color = C.sub, modifier = Modifier.padding(bottom = 4.dp))
        children()
    }
}

/** One line of the info tab: icon, text (with an optional caption), actions. */
@Composable
private fun InfoLine(
    icon: String,
    text: String,
    caption: String? = null,
    tint: Color? = null,
    onPress: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val C = C()
    Row(
        Modifier.fillMaxWidth()
            .then(if (onPress != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable { onPress() } else Modifier)
            .heightIn(min = 48.dp).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MdiIcon(icon, 20, tint ?: C.sub)
        Column(Modifier.weight(1f)) {
            Text(text, fontSize = 15.sp, color = C.ink)
            if (!caption.isNullOrEmpty()) Text(caption, fontSize = F.tiny.sp, color = C.sub)
        }
        Row(verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}

/** v1.6.26 — the More-sheet GRID (user report: "show all in a grid").
 *  Tiles wrap into equal-width rows of 4; a short last row keeps the same
 *  tile width via invisible spacers. */
private data class MoreTileSpec(val icon: String, val label: String, val tint: Color, val onPress: () -> Unit)

@Composable
private fun MoreGrid(tiles: List<MoreTileSpec>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(4).forEach { rowTiles ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowTiles.forEach { spec ->
                    MoreGridTile(spec, Modifier.weight(1f))
                }
                repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One labeled tile of the More grid. */
@Composable
private fun MoreGridTile(spec: MoreTileSpec, modifier: Modifier = Modifier) {
    val C = C()
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(C.chip)
            .clickable { spec.onPress() }
            .padding(horizontal = 4.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MdiIcon(spec.icon, 22, spec.tint)
        Text(
            spec.label,
            fontSize = F.tiny.sp,
            color = C.sub,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/* ---------------- pickers ---------------- */

@Composable
fun NumberPickerSheet(
    phones: List<DevicePhone>,
    countryCode: String,
    onPick: (String) -> Unit,
    onClose: () -> Unit,
    onAddEdit: () -> Unit,
    actionIcon: String = "phone",
    /** v1.6.26 — when set, every row carries a STAR that marks that number
     *  as the contact's FAVOURITE number (user report: "add icon to make it
     *  favourite in the choose a number"). The favourite is what the app
     *  dials first everywhere (Recents card, keypad, detail navbar). */
    recordID: String? = null,
    favouriteNumber: String? = null,
) {
    val C = C()
    BottomSheet(title = t("cd.chooseNumber"), onClose = onClose) {
        Column {
            phones.forEach { p ->
                val isFav = recordID != null && favouriteNumber != null &&
                    p.number.replace(Regex("\\D"), "") == favouriteNumber.replace(Regex("\\D"), "")
                PressableRow(onClick = { onPick(p.number) }, onLongClick = { Platform.share.copyText(p.number); Toasts.toast(t("act.copied")) }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill(p.label, "brand")
                        Text(prettyPhone(p.number, countryCode), fontSize = F.body.sp, color = C.ink, modifier = Modifier.weight(1f))
                        // copy icon (also long-press the row) — v1.6.27
                        IconBtn("content-copy", { Platform.share.copyText(p.number); Toasts.toast(t("act.copied")) }, size = 28)
                        // v1.6.26 — the favourite star (sets the primary
                        // number; filled amber when already the favourite).
                        // v1.6.27 — tapping the FILLED star UNSETS it (and it
                        // sits directly before the action icon, matching the
                        // recents long-press picker).
                        if (recordID != null) {
                            IconBtn(
                                if (isFav) "star" else "star-outline",
                                {
                                    if (isFav) {
                                        AppStore.clearPrimaryPhone(recordID)
                                        Toasts.toast(t("cd.favNumberUnset"))
                                    } else {
                                        AppStore.setPrimaryPhone(recordID, p.number)
                                        Toasts.toast(t("cd.favNumberSet"))
                                    }
                                },
                                size = 30,
                                color = if (isFav) Color(0xFFb97d10) else C.faint,
                            )
                        }
                        // v1.6.18 — every row carries the ACTION icon (call /
                        // message) so the list reads like a list of dial buttons.
                        IconBtn(actionIcon, { onPick(p.number) }, size = 30)
                    }
                }
            }
            if (phones.isEmpty()) Text(t("cd.noPhone"), fontSize = F.small.sp, color = C.faint, modifier = Modifier.padding(vertical = 8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(C.tile)
                    .clickable { onAddEdit() }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                MdiIcon("plus", 15, C.brand)
                Text(" ${t("cd.addOrEditNumbers")}", fontSize = F.small.sp, color = C.brand, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun TelegramPickerSheet(
    socials: List<SocialLink>,
    numbers: List<String>,
    countryCode: String,
    onClose: () -> Unit,
    onAddHandle: () -> Unit,
    onAddEditNumbers: () -> Unit,
) {
    val C = C()
    BottomSheet(title = t("act.telegram"), onClose = onClose) {
        Column {
            socials.forEach { s ->
                PressableRow(onClick = { Platform.share.openUrl(socialUrl(s)); onClose() }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MdiIcon("send", 18, C.blue)
                        Text(s.handle, fontSize = F.body.sp, color = C.ink, modifier = Modifier.weight(1f))
                    }
                }
            }
            numbers.forEach { n ->
                PressableRow(onClick = { Messengers.tgLink(n); onClose() }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MdiIcon("send", 18, C.sub)
                        Text(prettyPhone(n, countryCode), fontSize = F.body.sp, color = C.ink, modifier = Modifier.weight(1f))
                    }
                }
            }
            ChooserAddRow("at", t("cd.noTelegram")) { onAddHandle() }
            ChooserAddRow("pencil-outline", t("cd.addOrEditNumbers")) { onAddEditNumbers() }
        }
    }
}

@Composable
fun EmailPickerSheet(emails: List<String>, onClose: () -> Unit, onAddEdit: () -> Unit) {
    val C = C()
    BottomSheet(title = t("cd.chooseEmail"), onClose = onClose) {
        Column {
            if (emails.isEmpty()) Text(t("cd.noEmail"), fontSize = F.small.sp, color = C.faint, modifier = Modifier.padding(vertical = 8.dp))
            emails.forEach { e ->
                PressableRow(onClick = { Messengers.mailTo(e); onClose() }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MdiIcon("email-outline", 18, C.blue)
                        Text(e, fontSize = F.body.sp, color = C.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            ChooserAddRow("email-plus-outline", t("cd.addOrEditNumbers")) { onAddEdit() }
        }
    }
}

@Composable
private fun ChooserAddRow(icon: String, label: String, onPress: () -> Unit) {
    val C = C()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(C.tile)
            .clickable { onPress() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MdiIcon(icon, 15, C.brand)
        Text(label, fontSize = F.small.sp, color = C.brand, fontWeight = FontWeight.Bold)
    }
}

/* ---------------- add-social sheet ---------------- */

@Composable
fun AddSocialSheet(
    initialApp: String,
    phoneNumber: String?,
    countryCode: String,
    onClose: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    val C = C()
    var app by remember { mutableStateOf(initialApp) }
    val suggested = phoneNumber?.let { "+" + normalizePhone(it, countryCode) } ?: ""
    fun suggestFor(key: String) = if (key in setOf("telegram", "whatsapp", "signal", "viber")) suggested else ""
    var handle by remember(initialApp) {
        mutableStateOf(
            suggestFor(app)
        )
    }
    // v1.6.26 — the LABEL the tile shows ("Work", "Family"…); optional —
    // the app name is the fallback (user report: "social media or links
    // should have labels when created").
    var label by remember(initialApp) { mutableStateOf("") }

    BottomSheet(title = t("ce.addSocial"), onClose = onClose) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                ScrollRow {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SOCIAL_APPS.forEach { (key, lbl, icon) ->
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (app == key) C.brandSoft else C.chip)
                                    .clickable {
                                        // keep what was typed; only swap the suggestion
                                        if (handle.isBlank() || handle == suggested) handle = suggestFor(key)
                                        app = key
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    MdiIcon(icon, 16, if (app == key) C.brand else C.sub)
                                    Text(lbl, fontSize = F.small.sp, color = if (app == key) C.brand else C.sub, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            Field(
                label = t("ce.socialLabel"),
                value = label,
                onChangeText = { label = it },
                placeholder = t("ce.socialLabelPh"),
            )
            Field(
                label = t("ce.socialPlaceholder"),
                value = handle,
                onChangeText = { handle = it },
                placeholder = if (app == "other") "https://…" else if (suggestFor(app).isNotEmpty() || app in setOf("whatsapp", "signal", "viber")) "+251…" else "@username",
            )
            Btn(label = t("act.save"), onPress = {
                if (handle.isNotBlank()) {
                    onSave(app, handle.trim(), label.trim())
                    onClose()
                }
            })
        }
    }
}
