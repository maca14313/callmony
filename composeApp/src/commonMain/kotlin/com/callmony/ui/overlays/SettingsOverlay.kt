package com.callmony.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.currentLang
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.model.COUNTRY_CODES
import com.callmony.model.CURRENCIES
import com.callmony.lib.UiStore
import com.callmony.lib.exportContactsCsv
import com.callmony.lib.exportContactsVcard
import com.callmony.lib.exportTransactionsCsv
import com.callmony.lib.hashPin
import com.callmony.lib.now
import com.callmony.ui.components.BottomSheet
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.ui.components.PickOption
import com.callmony.ui.components.PickSheet
import com.callmony.ui.components.Sheet
import com.callmony.ui.kit.Btn
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Confirm
import com.callmony.ui.kit.Field
import com.callmony.ui.kit.GroupTitle
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.SettingRow
import com.callmony.ui.kit.ToggleRow
import com.callmony.ui.kit.Segmented
import com.callmony.ui.kit.Toasts
import com.callmony.ui.kit.vibrate

/* SettingsOverlay + LockScreen + PinFlow. Port of src/overlays/SettingsOverlay.tsx. */

@Composable
fun SettingsOverlay() {
    val C = C()
    val pop = { UiStore.pop() }
    val settings = AppStore.state.settings
    var picker by remember { mutableStateOf<String?>(null) } // lang | currency | country | autolock
    var pinFlow by remember { mutableStateOf<String?>(null) } // set | change | remove
    var pasteSheet by remember { mutableStateOf(false) }

    val lockOptions = listOf(
        PickOption("0", t("st.immediately")),
        PickOption("1", t("st.after1")),
        PickOption("5", t("st.after5")),
        PickOption("-1", t("st.never")),
    )

    Sheet(title = t("hdr.settings"), onBack = pop) {
        Column {
            GroupTitle(t("st.appearance"), Modifier.padding(top = 0.dp))
            Segmented(
                listOf(Triple("light", t("st.light"), null), Triple("dark", t("st.dark"), null), Triple("auto", t("st.auto"), null)),
                settings.theme,
            ) { v -> AppStore.updateSettings { it.copy(theme = v) } }
            SettingRow("translate", t("st.language"), currentLang().native) { picker = "lang" }
            ToggleRow(t("st.hideBalances"), settings.hideBalances) { v -> AppStore.updateSettings { it.copy(hideBalances = v) } }

            GroupTitle(t("st.region"))
            SettingRow("cash-multiple", t("st.currency"), settings.currency) { picker = "currency" }
            SettingRow("phone-outline", t("st.countryCode"), COUNTRY_CODES.find { it.code == settings.countryCode }?.let { com.callmony.lib.ltr("+${it.dial}") } ?: settings.countryCode) { picker = "country" }
            ToggleRow("${t("st.clockFormat")} · ${t("st.clock24")}", settings.clock24) { v -> AppStore.updateSettings { it.copy(clock24 = v) } }

            GroupTitle(t("st.notifications"))
            SettingRow("bell-outline", t("st.allowNotifications"), hint = t("st.notificationsHint")) {
                Platform.notify.requestNotifPermission { ok ->
                    Toasts.toast(if (ok) t("rm.notifGranted") else t("rm.notifDeclined"), if (ok) "ok" else "info")
                    if (!ok) Platform.share.openUrl("package:com.callmony")
                }
            }

            GroupTitle(t("st.security"))
            if (settings.pinHash == null) {
                SettingRow("lock-outline", t("st.setPin"), hint = t("st.pinHint")) { pinFlow = "set" }
            } else {
                SettingRow("lock-outline", t("st.changePin")) { pinFlow = "change" }
                SettingRow("clock-outline", t("st.autolock"), hint = lockOptions.find { it.key == settings.autolockMin.toString() }?.label) { picker = "autolock" }
                SettingRow("lock-off-outline", t("st.removePin"), danger = true) { pinFlow = "remove" }
            }

            GroupTitle(t("st.backup"))
            val autoAt = com.callmony.lib.AutoBackup.lastExportAt()
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.cardAlt).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MdiIcon("check-circle-outline", 22, C.brand)
                Column(Modifier.weight(1f)) {
                    Text(t("bkp.autoLocal"), fontSize = F.small.sp, fontWeight = FontWeight.SemiBold, color = C.ink)
                    Text(t("bkp.autoLocalNote"), fontSize = F.tiny.sp, color = C.sub, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
                    Text(
                        if (autoAt > 0) t("bkp.autoLocalLast", mapOf("date" to com.callmony.lib.fdEpoch(autoAt))) else t("bkp.autoLocalNever"),
                        fontSize = F.tiny.sp, color = C.sub, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            SettingRow("download", t("bkp.exportBackup"), hint = settings.lastBackupAt?.let { "${t("bkp.lastBackup")}: ${com.callmony.lib.fdEpoch(it)}" }) {
                val json = com.callmony.lib.Backup.exportAll()
                Platform.share.shareFile("callmony-backup-${com.callmony.lib.todayStr()}.json", json, "application/json")
                AppStore.updateSettings { it.copy(lastBackupAt = now()) }
            }
            SettingRow("file-restore-outline", t("bkp.restoreFromFile")) { RestoreFlow.fromFile() }
            SettingRow("content-paste", t("bkp.pasteText")) { pasteSheet = true }

            GroupTitle(t("ie.importExport"))
            SettingRow("card-account-details-outline", t("ie.exportVcf")) { exported(exportContactsVcard(), "ie.contactsExported", "ie.noContactsToExport", AppStore.state.deviceContacts.size) }
            SettingRow("file-delimited-outline", t("ie.exportCsv")) { exported(exportContactsCsv(), "ie.contactsExported", "ie.noContactsToExport", AppStore.state.deviceContacts.size) }
            SettingRow("file-delimited-outline", t("ie.exportTx")) { exported(exportTransactionsCsv(), "ie.txExported", "ie.noTxToExport", AppStore.state.entries.count { it.deletedAt == null }) }

            GroupTitle(t("st.data"))
            SettingRow("trash-can-outline", t("st.deleteAllData"), hint = t("st.deleteAllHint"), danger = true) {
                Confirm.ask(t("st.reallyDeleteTitle"), t("st.reallyDeleteMsg"), t("st.wipeMyData"), danger = true) { ok1 ->
                    if (ok1) Confirm.ask(t("st.deleteAllTitle"), t("st.deleteAllMsg"), t("st.deleteEverything"), danger = true) { ok2 ->
                        if (ok2) {
                            AppStore.wipeAll()
                            Toasts.toast(t("st.allDataDeleted"))
                            pop()
                        }
                    }
                }
            }
            SettingRow("information-outline", t("st.aboutApp"), com.callmony.lib.APP_VERSION) { UiStore.open(com.callmony.lib.Overlay.About) }
        }
    }

    when (picker) {
        "lang" -> com.callmony.ui.components.LanguageSheet { picker = null }
        "currency" -> PickSheet(t("st.currency"), CURRENCIES.map { PickOption(it.code, it.label, it.code) }, settings.currency, { picker = null }, ::customCurrency) { v ->
            AppStore.updateSettings { it.copy(currency = v) }
        }
        "country" -> PickSheet(t("st.countryCode"), COUNTRY_CODES.map { PickOption(it.code, it.name, com.callmony.lib.ltr("+${it.dial}")) }, settings.countryCode, { picker = null }) { v ->
            AppStore.updateSettings { it.copy(countryCode = v) }
        }
        "autolock" -> PickSheet(t("st.autolock"), lockOptions, settings.autolockMin.toString(), { picker = null }) { v ->
            AppStore.updateSettings { it.copy(autolockMin = v.toIntOrNull() ?: -1) }
        }
    }

    if (pasteSheet) {
        var paste by remember { mutableStateOf("") }
        BottomSheet(title = t("bkp.pasteText"), onClose = { pasteSheet = false }) {
            Column {
                Field(value = paste, onChangeText = { paste = it }, placeholder = "{ \"app\": \"callmony\" … }", multiline = true)
                Btn(label = t("st.restore"), disabled = paste.isBlank(), modifier = Modifier.fillMaxWidth(), onPress = {
                    if (com.callmony.lib.Backup.parse(paste) == null) Toasts.toast(t("bkp.notValidBackup"), "error")
                    else { pasteSheet = false; RestoreFlow.offer(paste) }
                })
            }
        }
    }

    pinFlow?.let { mode ->
        PinFlowSheet(mode) { pinFlow = null }
    }
}

private fun exported(ok: Boolean, done: String, none: String, n: Int) =
    if (ok) Toasts.toast(t(done, mapOf("n" to n.toString()))) else Toasts.toast(t(none), "error")

/* ---------------- PIN flow ---------------- */

@Composable
fun PinFlowSheet(mode: String, onClose: () -> Unit) {
    val C = C()
    val settings = AppStore.state.settings
    var phase by remember { mutableStateOf(if (mode == "change") "enter-current" else mode) } // set | remove | enter-current | new | confirm
    var entered by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(false) }
    var currentPin by remember { mutableStateOf("") }

    val title = when (phase) {
        "set" -> t("st.choosePin")
        "enter-current" -> t("st.enterCurrentPin")
        "new" -> t("st.enterNewPin")
        "confirm" -> t("st.reenterPin")
        "remove" -> t("st.enterCurrentPin")
        else -> t("st.changePin")
    }

    fun submit(pin: String) {
        vibrate(longArrayOf(10))
        when (phase) {
            "set" -> { firstPin = pin; phase = "confirm" }
            "enter-current" -> {
                if (AppStore.state.settings.pinHash != null && verifyPin(pin)) phase = "new"
                else if (AppStore.state.settings.pinHash == null) phase = "new"
                else { shake = true; Toasts.toast(t("st.wrongPin"), "error") }
            }
            "new" -> { firstPin = pin; phase = "confirm" }
            "confirm" -> {
                if (pin == firstPin) {
                    val h = hashPin(pin)
                    AppStore.setPin(com.callmony.model.PinHash(h.hash, h.salt))
                    Toasts.toast(t("act.saved"))
                    onClose()
                } else { shake = true; firstPin = ""; phase = "new"; Toasts.toast(t("st.pinsDontMatch"), "error") }
            }
            "remove" -> {
                if (verifyPin(pin)) {
                    AppStore.setPin(null)
                    Toasts.toast(t("st.pinRemoved"))
                    onClose()
                } else { shake = true; Toasts.toast(t("st.wrongPin"), "error") }
            }
        }
        entered = ""
    }

    BottomSheet(title = title, onClose = onClose) {
        // v1.6.17: fillMaxWidth so horizontalAlignment actually centers the
        // dots + pad (a wrap-width Column inside the sheet used to stick to
        // the LEFT edge — "the PIN keypad is aligned to left").
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (i < entered.length) C.brand else C.track)
                            .then(if (shake) Modifier.border(2.dp, C.red, CircleShape) else Modifier),
                    )
                }
            }
            PinPad(onKey = { d ->
                if (entered.length < 4) {
                    shake = false
                    entered += d
                    // v1.6.34 — THE 4TH-DOT FIX, PART 2 (user report: "the PIN
                    // 4th dot gets coloured every time but not on the
                    // fourth" — on THIS surface, the set/change/remove PIN
                    // sheet). The v1.6.25 fix only covered the LockScreen;
                    // here submit() still ran in the same frame the 4th digit
                    // landed AND every submit path ends with entered = "" —
                    // so the dots recomposed straight back to EMPTY and the
                    // 4th dot never painted filled. The submit now runs from
                    // the LaunchedEffect below, one beat after the dot paints.
                }
            }, onBack = { if (entered.isNotEmpty()) entered = entered.dropLast(1) })

            // v1.6.34 — submit one beat after the 4th digit paints (same
            // pattern the LockScreen has carried since v1.6.25)
            if (entered.length == 4) {
                LaunchedEffect(entered) {
                    kotlinx.coroutines.delay(160)
                    submit(entered)
                }
            }
        }
    }
}

private fun verifyPin(pin: String): Boolean {
    val h = AppStore.state.settings.pinHash ?: return false
    return hashPin(pin, h.salt).hash == h.hash
}

@Composable
fun PinPad(onKey: (String) -> Unit, onBack: () -> Unit) {
    val C = C()
    com.callmony.ui.kit.LtrOnly {
Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "⌫"),
        ).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { k ->
                    if (k.isEmpty()) {
                        Box(Modifier.size(72.dp))
                    } else {
                        Box(
                            Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(if (k == "⌫") Color.Transparent else C.cardAlt)
                                .clickable { if (k == "⌫") onBack() else onKey(k) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (k == "⌫") MdiIcon("backspace-outline", 24, C.sub)
                            else Text(k, fontSize = 28.sp, color = C.ink)
                        }
                    }
                }
            }
        }
    }
}
}

/* ---------------- LockScreen ---------------- */

@Composable
fun LockScreen() {
    val C = C()
    var entered by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(false) }

    fun submit(pin: String) {
        vibrate(longArrayOf(10))
        if (verifyPin(pin)) {
            UiStore.pinMisses = 0
            UiStore.locked = false
        } else {
            // five wrong in a row: half a minute's pause, so nobody can sit
            // and try all ten thousand
            if (++UiStore.pinMisses % 5 == 0) UiStore.pinWaitUntil = now() + 30_000
            shake = true
            entered = ""
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.canvas)
            // v1.6.14: the lock screen renders outside the shell column — pad
            // the system bars so the PIN pad never sits under the nav bar.
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(C.brand),
            contentAlignment = Alignment.Center,
        ) { com.callmony.ui.LogoTile(62, corner = 18) }
        Text("callmony", fontSize = F.title.sp, fontWeight = FontWeight.ExtraBold, color = C.ink, modifier = Modifier.padding(top = 10.dp))
        var waitS by remember { mutableStateOf(0L) }
        LaunchedEffect(UiStore.pinWaitUntil) {
            while (true) {
                waitS = maxOf(0L, (UiStore.pinWaitUntil - now() + 999) / 1000)
                if (waitS == 0L) break
                kotlinx.coroutines.delay(500)
            }
        }
        Text(
            when {
                waitS > 0 -> t("st.tryAgainIn", mapOf("n" to waitS.toString()))
                shake -> t("st.wrongPin")
                else -> t("st.enterPin")
            },
            fontSize = F.small.sp, color = if (waitS > 0 || shake) C.red else C.sub, modifier = Modifier.padding(top = 4.dp),
        )
        Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { i ->
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (i < entered.length) C.brand else C.track)
                        .then(if (shake) Modifier.border(2.dp, C.red, CircleShape) else Modifier),
                )
            }
        }
        PinPad(onKey = { d ->
            if (entered.length < 4 && UiStore.pinWaitUntil <= now()) {
                shake = false
                entered += d
                // v1.6.25 — THE 4TH-DOT FIX: submit used to run synchronously
                // in the same frame the 4th digit landed, so the recomposition
                // that unlocks (or shakes + clears) happened BEFORE the 4th
                // dot ever painted — "the dots get coloured every time but not
                // on the fourth". The submit now runs from a LaunchedEffect
                // one beat later (see below), letting the filled 4th dot
                // render first. It still works exactly as before.
            }
        }, onBack = { if (entered.isNotEmpty()) entered = entered.dropLast(1) })

        // v1.6.25 — submit one beat after the 4th digit paints
        if (entered.length == 4) {
            LaunchedEffect(entered) {
                kotlinx.coroutines.delay(160)
                submit(entered)
            }
        }
        // v1.6.34 — the "Forgot PIN?" link is REMOVED (user report: "the
        // forgot password [is] not needed for now"). The PIN stays a pure
        // lock — the in-app Backup → Restore flow remains the data path.
        Spacer(Modifier.weight(1f))
    }
}
