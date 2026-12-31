package com.callmony.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.LANGUAGES
import com.callmony.i18n.currentLang
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.BootTrace
import com.callmony.lib.Overlay
import com.callmony.lib.UiStore
import com.callmony.lib.dueStatus
import com.callmony.lib.now
import com.callmony.platform.PermState
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.theme.osDark
import androidx.compose.runtime.collectAsState
import com.callmony.ui.components.BottomSheet
import com.callmony.ui.components.KeypadSheet
import com.callmony.ui.components.SheetScrim
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import com.callmony.ui.kit.AppBackHandler
import com.callmony.ui.kit.C
import com.callmony.ui.kit.ConfirmHost
import com.callmony.ui.kit.IconBtn
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.PressIndication
import com.callmony.ui.kit.RootFab
import com.callmony.ui.kit.Spinner
import com.callmony.ui.kit.SystemBarsAppearance
import com.callmony.ui.kit.Toaster
import com.callmony.ui.overlays.AboutOverlay
import com.callmony.ui.overlays.AlarmDialog
import com.callmony.ui.components.CalculatorSheet
import com.callmony.ui.overlays.ContactCreatorOverlay
import com.callmony.ui.overlays.ContactDetailOverlay
import com.callmony.ui.overlays.ContactEditorOverlay
import com.callmony.ui.overlays.EntryEditOverlay
import com.callmony.ui.overlays.ListDetailOverlay
import com.callmony.ui.overlays.ListEditOverlay
import com.callmony.ui.overlays.LockScreen
import com.callmony.ui.overlays.MergeOverlay
import com.callmony.ui.overlays.NoteEditOverlay
import com.callmony.ui.overlays.OnboardingSheet
import com.callmony.ui.overlays.ReminderEditOverlay
import com.callmony.ui.overlays.BankEditOverlay
import com.callmony.ui.overlays.SearchOverlay
import com.callmony.ui.overlays.SettingsOverlay
import com.callmony.ui.overlays.SpeedDialOverlay
import com.callmony.ui.screens.GeneralScreen
import com.callmony.ui.screens.RecentsScreen
import com.callmony.ui.screens.RemindersScreen
import com.callmony.ui.screens.TrashScreen
import androidx.compose.ui.layout.ContentScale
import com.callmony.ui.kit.rememberLogoBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* CallmonyApp — the shell: hydrate → splash → Header + screen + BottomNav
   + overlays + keypad + More + onboarding + alarm + lock.
   Port of App.tsx. */

@Composable
fun CallmonyApp() {
    // v1.6.25 — GLOBAL PRESS FEEDBACK (user report: "every input on this
    // app should have some indication it was clicked"). The app is bare
    // Compose — no MaterialTheme — so LocalIndication's default draws
    // nothing and NO tappable (chips, tiles, keypad keys, cards, tabs…)
    // ever reacted to a press. Providing PressIndication here reaches every
    // default-`clickable`/`combinedClickable` in the whole tree, across all
    // screens, sheets and overlays; scrims/toasts that pass indication=null
    // explicitly stay perfectly quiet.
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.LocalIndication provides PressIndication,
        androidx.compose.material3.LocalTextStyle provides
            androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = com.callmony.ui.kit.appFontFamily()),
        // the whole app mirrors for Arabic, whatever the phone's own language
        androidx.compose.ui.platform.LocalLayoutDirection provides
            if (com.callmony.i18n.isRTL(com.callmony.i18n.currentLang().code)) androidx.compose.ui.unit.LayoutDirection.Rtl
            else androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) { CallmonyAppContent() }
}

@Composable
private fun CallmonyAppContent() {
    val C = C()

    BootTrace.mark("ui.compose")

    /* ---- the new logo (bundled compose resource; decoded once) ---- */
    val logoBmp by rememberLogoBitmap()

    /* ---- v1.6.15: the OS dark mode feeds the app's "auto" theme ----
       (theme.osDark was never synced from the platform flow, so "auto"
       always resolved to LIGHT on Android) */
    LaunchedEffect(Unit) {
        Platform.ui.osDarkFlow.collect { osDark.value = it }
    }

    /* ---- v1.6.15: status/navigation bar icons follow the APP canvas ----
       enableEdgeToEdge() derives icon appearance from the SYSTEM dark mode;
       with the system dark + app theme light the phone's clock/battery/
       signal turned invisible (white icons over the light canvas). */
    val osDarkNow by osDark.collectAsState()
    val lightCanvas = when (AppStore.state.settings.theme) {
        "light" -> true
        "dark" -> false
        else -> !osDarkNow
    }
    SystemBarsAppearance(lightCanvas)

    /* ---- v1.6.15: native back button closes modals / goes back first ----
       (previously back ALWAYS exited the app, even with a sheet open) */
    val canGoBack = UiStore.overlayStack.isNotEmpty() || UiStore.keypadOpen ||
        UiStore.moreOpen || UiStore.tab != "recents"
    AppBackHandler(enabled = canGoBack && !UiStore.locked) {
        when {
            UiStore.overlayStack.isNotEmpty() -> UiStore.pop()
            UiStore.keypadOpen -> UiStore.keypadOpen = false
            UiStore.moreOpen -> UiStore.moreOpen = false
            UiStore.tab != "recents" -> UiStore.setTab("recents")
        }
    }

    /* ---- boot: hydrate with a 5 s bail-out ---- */
    LaunchedEffect(Unit) {
        AppStore.hydrate()
        AppStore.scope.launch {
            delay(5000)
            // v1.6.21 — the bail-out write is a snapshot write too: hop to Main
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (!AppStore.state.hydrated) AppStore.state.hydrated = true
            }
        }
    }

    /* ---- shell boot effect (skipped in safe mode) ---- */
    LaunchedEffect(AppStore.state.hydrated) {
        if (!AppStore.state.hydrated) return@LaunchedEffect
        BootTrace.mark("ui.main")

        // v1.6.34 — THE AUTO-RESTORE OFFER (user report: "every time I
        // install the app the data is all gone"). A fresh install / wiped
        // store boots EMPTY + un-onboarded; if the v1.6.34 auto-backup
        // file survived on public storage (Downloads/Callmony), it is
        // offered back with one tap BEFORE onboarding can even start —
        // Restore brings the whole store (settings.onboarded included)
        // and the phone continues exactly where it left off. This is a
        // pure UI offer on top of hydrated state: nothing here runs in
        // the launch window, nothing can block or crash boot, and the
        // file read + JSON parse run on the background pool.
        val s = AppStore.state
        if (!s.settings.onboarded && s.entries.isEmpty() && s.notes.isEmpty() &&
            s.lists.isEmpty() && s.reminders.isEmpty() && s.banks.isEmpty()
        ) {
            val offer = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.callmony.lib.AutoBackup.parseForOffer(com.callmony.lib.AutoBackup.readBackupText())
            }
            if (offer != null) {
                val (dto, data) = offer
                val when_ = com.callmony.lib.fdEpoch(dto.exportedAt)
                com.callmony.ui.kit.Confirm.ask(
                    com.callmony.i18n.t("bkp.autoFoundTitle"),
                    com.callmony.i18n.t("bkp.autoFoundMsg", mapOf("date" to when_)),
                    com.callmony.i18n.t("bkp.autoLocal"),
                ) { ok ->
                    if (ok) {
                        AppStore.restoreBackup(data, "replace")
                        com.callmony.ui.kit.Toasts.toast(com.callmony.i18n.t("bkp.autoRestoreDone"))
                    }
                }
            }
        }

        // v1.6.34 — the boot-time AUTO-BACKUP safety net: even if the
        // process is killed before an onStop export ever fires, every
        // launch still lands a backup of the store it just hydrated
        // (throttled to once per 10 min; the empty-store guard inside
        // makes an empty boot a no-op).
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.callmony.lib.AutoBackup.exportIfDue()
        }

        // permissions + system calls (Android asks once, dialer-style)
        AppStore.loadSystemCalls()
        // +4 s contacts refresh
        delay(4000)
        AppStore.refreshDeviceContacts()
        // +8 s reminder readiness — v1.6.19: channel creation + alarm
        // (re)arming are binder calls to system services; on slow/low-end
        // devices a stack of them on the MAIN thread janks boot, so they
        // run on the background pool instead (results are identical).
        // v1.6.21 — snapshot the reminder list + localized labels on MAIN
        // first (state reads / t() are snapshot reads too — single-writer
        // rule); the Default hop below is binder-only.
        delay(4000)
        val alarms = AppStore.remindersForRearm()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            Platform.notify.ensureChannel()
            Platform.notify.rearmAll(alarms)
        }
        delay(3000)
        BootTrace.mark("ui.idle")
    }

    /* ---- alarm watcher (15 s interval) — v1.6.17 ----
       Only reminders that JUST became due (within the last 45 s) pop the
       in-app dialog; stale overdue ones no longer ambush the user on every
       launch, and each due moment fires exactly once (session set +
       lastFiredAt persisted via markReminderFired). */
    LaunchedEffect(Unit) {
        val shown = HashSet<String>()
        while (true) {
            val nowMs = now()
            AppStore.state.reminders.forEach { r ->
                if (r.deletedAt == null && !r.done) {
                    val effective = r.snoozedUntil ?: r.dueAt
                    // several early alerts can be on: take the one due now
                    val lead = r.leadMinutes.firstOrNull { l ->
                        l > 0 && !r.firedLeads.contains(l) &&
                            effective - l * 60000L <= nowMs && effective - l * 60000L > nowMs - 45_000
                    } ?: 0
                    val key = "${r.id}@$effective"
                    val justDue = effective <= nowMs && effective > nowMs - 45_000 && !shown.contains(key)
                    val leadAt = effective - lead * 60000L
                    val leadDue = lead > 0 && leadAt <= nowMs && r.snoozedUntil == null
                    if (justDue || leadDue) {
                        shown.add(key)
                        AppStore.markReminderFired(r.id, if (leadDue && !justDue) lead else null)
                        UiStore.pushAlarm(r)
                    }
                }
            }
            delay(15000)
        }
    }

    /* ---- autolock — v1.6.17: real idle tracking ----
       Any touch refreshes `lastActive` (awaitEachGesture observes without
       consuming), so the 1/5-minute options no longer lock the app while
       the user is actively using it; "immediately" locks when the app goes
       to the background (MainActivity keeps UiStore.appInForeground true
       between onResume and onPause).
       v1.6.21 — THE FREEZE FIX (decoded from the v1.6.20 diagnostics
       report: main blocked ~6 s in Snapshot.current at the touch observer):
       this used to be `mutableStateOf` — a Compose SNAPSHOT write on EVERY
       touch, colliding with background workers publishing store state.
       Autolock never needs recomposition (only the idle poller below reads
       the timestamp), so it is now a plain field on a remember'd ref — the
       gesture observer and the poller both run on the main dispatcher
       (single thread, ZERO snapshot traffic per touch).
       v1.6.22 — the v1.6.21 report then exposed the REAL bug underneath:
       the observer's block never awaited an event, so awaitEachGesture's
       internal `while (isActive) { block() }` loop busy-spun the main
       thread from the FIRST touch (RUNNABLE at ForEachGesture.kt:102,
       5003 ms no progress → system ANR → "crashing"). Removing the
       snapshot write only changed what the spin looked like in the dump.
       The block now awaits the down FIRST — see the pointerInput below. */
    val lastActive = remember { TimeRef(now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10000)
            if (AppStore.state.settings.pinHash != null && !UiStore.locked) {
                val idle = now() - lastActive.v
                val limit = AppStore.state.settings.autolockMin
                when {
                    limit == 0 && !UiStore.appInForeground -> UiStore.locked = true
                    limit > 0 && idle > limit * 60000L -> UiStore.locked = true
                }
            }
        }
    }

    if (!AppStore.state.hydrated) {
        // splash
        BootTrace.mark("ui.splash")
        SplashPane(logoBmp)
        splashSeenThisProcess = true
        return
    }

    // lock screen while locked
    if (UiStore.locked) {
        Box(Modifier.fillMaxSize()) {
            LockScreen()
            SplashExitFade(logoBmp)
        }
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(C.canvas)
            // v1.6.17 — autolock idle timer: every touch refreshes it.
            // v1.6.22 — THE FREEZE ROOT CAUSE, decoded from the v1.6.20 +
            // v1.6.21 diagnostics reports: awaitEachGesture REQUIRES its
            // block to await at least one pointer event. This block only
            // wrote the timestamp and returned, so the internal
            // `while (isActive) { block() }` loop busy-spun the main
            // thread at 100% CPU from the FIRST touch until the system
            // ANR-killed the app (v1.6.20: spin + a snapshot write per
            // lap → blocked in SnapshotKt.readable; v1.6.21: plain-field
            // spin → RUNNABLE at ForEachGesture.kt:102 — exactly the
            // reported stack). The block now awaits the down BEFORE
            // writing, so the loop parks between gestures: ~zero CPU,
            // and every gesture still refreshes the timer.
            // awaitFirstDown(requireUnconsumed = false) + no consume =
            // pure observer; children receive every tap exactly as before.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    lastActive.v = now()
                    while (true) {
                        val event = awaitPointerEvent()
                        lastActive.v = now()
                        if (event.changes.all { !it.pressed }) break
                    }
                }
            },
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // an open page carries its own title bar; two stacked ones ate 100dp
            if (UiStore.overlayStack.isEmpty()) Header()
            // v1.6.26 — THE BOTTOM NAV IS ALWAYS VISIBLE (user report: "the
            // bottom navigation should be there always in any places but it
            // should not be any component overlapped or covered by it").
            // Every overlay used to render in a full-screen Box AFTER this
            // Column, hiding the nav under contact detail / search / settings
            // / calculator / keypad / sheets. All of them now compose INSIDE
            // the content area between the header and the nav — sheets anchor
            // on top of the nav, and because the content Box ends where the
            // nav begins, NOTHING can ever render under it either.
            Box(Modifier.weight(1f)) {
                when (UiStore.tab) {
                    "general" -> GeneralScreen()
                    "reminders" -> RemindersScreen()
                    "trash" -> TrashScreen()
                    else -> RecentsScreen()
                }

                // overlay stack (renders above the tab screens, below the nav)
                OverlayHost()

                // v1.6.47 — THE LEDGER'S CIRCULAR ＋ (report: "when the
                // ledger tab is clicked or the ledger is open, it should
                // show cercular + btn on bottom right side that opens new
                // canvas"): rendered ABOVE the overlay stack because the
                // contact detail (an overlay) carries its own ledger — but
                // only while a LEDGER SURFACE is what the user is looking
                // at: the moment any overlay opens on top of it (the entry
                // editor the FAB itself opens, search, settings…) the slot
                // renders nothing. The tab screens and sheets that follow
                // still draw over it.
                RootFab.content.value?.let { fab ->
                    val topOverlay = UiStore.overlayStack.lastOrNull()
                    if (topOverlay == null || topOverlay is Overlay.Contact) fab()
                }

                // keypad half-modal — above the nav now too
                if (UiStore.keypadOpen) {
                    SheetScrim(onDismiss = { UiStore.keypadOpen = false }) { KeypadSheet() }
                }

                // More sheet (BottomSheet carries its own scrim since v1.6.17)
                if (UiStore.moreOpen) {
                    MoreSheet()
                }

                // global toaster + confirm + v1.6.18 host sheets — pinned to
                // the CONTENT area bottom (just above the nav), never under it
                com.callmony.ui.components.SheetPortalHost()
                if (UiStore.alarmQueue.isNotEmpty()) AlarmDialog()
                // a question asked FROM a sheet belongs above that sheet
                ConfirmHost()
                Toaster()
            }
            BottomNav()
        }

        // v1.6.41 — ROOT-LEVEL BOTTOM OVERLAYS: rendered AFTER the bottom
        // nav (a later sibling = higher z), the only slot that can COVER it
        // — the calculator's number keypad pins here while number mode is
        // armed, exactly like the system IME covers the nav (user report:
        // "the number keypads should cover the bottom navigation just like
        // the normal keyboard does it"). Everything else keeps the standing
        // v1.6.26 rule — nothing else may render under the nav.
        com.callmony.ui.kit.RootBottomOverlays.content.value?.invoke()

        // onboarding stays full-screen — it is a blocking first-run wizard
        if (!AppStore.state.settings.onboarded) {
            BootTrace.mark("ui.onboarding")
            Box(Modifier.fillMaxSize().background(C.canvas)) {
                // it covers the shell's sheet host, so its own pickers open in place
                androidx.compose.runtime.CompositionLocalProvider(com.callmony.ui.components.LocalInSheetHost provides true) { OnboardingSheet() }
            }
        }
    }

    // v1.6.28 — the one-shot splash exit fade rides ON TOP of whatever the
    // hydrated frame rendered (later sibling = higher z), so the splash →
    // UI swap reads as a 220 ms fade instead of an abrupt flash.
    SplashExitFade(logoBmp)

    // touch anywhere refreshes the autolock timer (see pointerInput above)
    DisposableEffect(Unit) {
        onDispose { }
    }
}

/* ---------------- splash (v1.6.28: shared pane + one-shot exit fade) ---------------- */

/* v1.6.28 — the "some flash when it opens" fix, part 2. Two plain
   process-lifetime flags (main-thread only, zero snapshot traffic):
   - splashSeenThisProcess: the splash actually rendered this process (with
     the pre-setContent hydrate of v1.6.28, a fast warm boot can finish the
     loads BEFORE the first frame — then the splash never shows at all and
     there is nothing to fade);
   - splashFadeDone: the exit fade ran once; activity recreation (rotation)
     must not replay it over the live UI.
   The fade is a TERMINATING one-shot tween (220 ms) that removes itself —
   nothing infinite (the v1.6.19 freeze lesson was an INFINITE spinner; a
   bounded single animation is the same class as every chip/tap animation). */
private var splashSeenThisProcess = false
private var splashFadeDone = false

/** The full-screen splash visual (canvas + logo tile + wordmark + tagline). */
@Composable
private fun SplashPane(logoBmp: ImageBitmap?) {
    val C = C()
    Box(Modifier.fillMaxSize().background(C.canvas), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val bmp = logoBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "callmony",
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                // v1.6.15: brand tile + wordmark initial — NEVER the old
                // phone-in-talk glyph (the eager decode in Application
                // makes this branch effectively unreachable).
                Box(
                    Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(C.brand),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "c",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = C.onBrand,
                    )
                }
            }
            Text(
                buildString { append("call"); append("mony") },
                fontSize = F.title.sp,
                fontWeight = FontWeight.ExtraBold,
                color = C.ink,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(t("hdr.tagline"), fontSize = F.small.sp, color = C.sub)
        }
    }
}

/** One-shot 220 ms fade-out of the splash over the frame that replaced it. */
@Composable
private fun SplashExitFade(logoBmp: ImageBitmap?) {
    if (!splashSeenThisProcess || splashFadeDone) return
    // named `fade`, NOT `alpha`: GraphicsLayerScope already has an `alpha`
    // property — the receiver would shadow an Animatable of that name.
    val fade = remember { Animatable(1f) }
    var gone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        fade.animateTo(0f, animationSpec = tween(220, easing = FastOutSlowInEasing))
        splashFadeDone = true
        gone = true
    }
    if (!gone) {
        Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = fade.value }) {
            SplashPane(logoBmp)
        }
    }
}

/* ---------------- Header ---------------- */

@Composable
private fun Header() {
    val C = C()
    val tab = UiStore.tab
    Row(
        Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (tab == "recents") {
            LogoTile(40, corner = 12)
            Column(Modifier.weight(1f)) {
                com.callmony.ui.kit.LtrOnly {
                    Text("callmony", fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = C.ink)
                }
                Text(t("hdr.tagline"), fontSize = F.tiny.sp, lineHeight = 17.sp, color = C.sub, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        } else {
            Text(
                when (tab) {
                    "reminders" -> t("tab.reminders")
                    "trash" -> t("hdr.trash")
                    else -> t("nav.general")
                },
                fontSize = F.title.sp, fontWeight = FontWeight.Bold, color = C.ink, modifier = Modifier.weight(1f),
            )
        }
        IconBtn("magnify", { UiStore.open(Overlay.Search()) }, size = 44, color = C.ink, bg = C.tile)
    }
}

/* ---------------- BottomNav ---------------- */

/** 71dp in all (hairline 1 + bar 64 + 6): the calculator's number pad covers
 *  exactly this band, so its height is fixed. */
@Composable
private fun BottomNav() {
    val C = C()
    val overdueCount = AppStore.state.reminders.count { it.deletedAt == null && !it.done && dueStatus(it.snoozedUntil ?: it.dueAt) == "overdue" }
    val calcOpen = UiStore.overlayStack.any { it is Overlay.Calculator }
    // exactly one item is lit: whatever is on top
    val lit = when {
        UiStore.moreOpen -> "more"
        UiStore.keypadOpen -> "keypad"
        calcOpen -> "calculator"
        UiStore.tab == "reminders" || UiStore.tab == "trash" -> "more"
        else -> UiStore.tab
    }
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 6.dp).height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavSlot("history", t("nav.recents"), lit == "recents", Modifier.weight(1f)) {
                UiStore.closeAll()
                UiStore.setTab("recents")
                UiStore.recentsResetTick++
            }
            NavSlot("calculator-variant", t("nav.calculator"), lit == "calculator", Modifier.weight(1f)) {
                UiStore.closeAll()
                if (!calcOpen) UiStore.open(Overlay.Calculator())
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val open = UiStore.keypadOpen
                Box(
                    Modifier
                        .size(56.dp, 44.dp)
                        .clip(CircleShape)
                        .background(if (open) C.brandSoft else C.brand)
                        .clickable {
                            UiStore.closeAll()
                            if (!open) {
                                UiStore.setTab("recents")
                                UiStore.keypadOpen = true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { MdiIcon("dialpad", 24, if (open) C.brand else C.onBrand) }
            }
            NavSlot("wallet-outline", t("nav.general"), lit == "general", Modifier.weight(1f)) {
                UiStore.closeAll()
                UiStore.setTab("general")
            }
            NavSlot("dots-horizontal-circle-outline", t("nav.more"), lit == "more", Modifier.weight(1f), badge = overdueCount) {
                UiStore.moreOpen = !UiStore.moreOpen
            }
        }
    }
}

@Composable
private fun NavSlot(icon: String, label: String, active: Boolean, modifier: Modifier = Modifier, badge: Int = 0, onClick: () -> Unit) {
    val C = C()
    Column(
        modifier.height(64.dp).clip(RoundedCornerShape(16.dp)).clickable { onClick() }.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            // the lit item sits on a soft grey pill
            Modifier.clip(CircleShape).background(if (active) C.brandSoft else Color.Transparent).padding(horizontal = 14.dp, vertical = 3.dp),
        ) {
            MdiIcon(icon, 24, if (active) C.brand else C.sub)
            if (badge > 0) CountBadge(badge, Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-4).dp))
        }
        com.callmony.ui.kit.FitText(
            label, 12, if (active) C.brand else C.sub, if (active) FontWeight.SemiBold else FontWeight.Medium,
            minSize = 9, modifier = Modifier.padding(top = 3.dp),
        )
    }
}

@Composable
private fun CountBadge(n: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.defaultMinSize(minWidth = 17.dp).height(17.dp).clip(RoundedCornerShape(9.dp)).background(C().red).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (n > 9) "9+" else "$n", fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, color = if (C().mode == "dark") C().canvas else Color.White)
    }
}

/* ---------------- Logo tile (the new logo, everywhere) ---------------- */

/** The new logo as a rounded tile; falls back to a plain brand tile while
 *  the bitmap decodes (v1.6.15: no more old-glyph fallback — the eager
 *  decode at process start means the real logo is there from frame one).
 *  Used by the header/navbar, splash and About. */
@Composable
fun LogoTile(sizeDp: Int, corner: Int = sizeDp / 3) {
    val C = C()
    val bmp by rememberLogoBitmap()
    if (bmp != null) {
        Image(
            bitmap = bmp!!,
            contentDescription = "callmony logo",
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(corner.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(corner.dp))
                .background(C.brand),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "c",
                fontSize = (sizeDp * 0.5f).sp,
                fontWeight = FontWeight.ExtraBold,
                color = C.onBrand,
            )
        }
    }
}

/* ---------------- More sheet ---------------- */

@Composable
fun MoreSheet() {
    val settings = AppStore.state.settings
    var langSheet by remember { mutableStateOf(false) }
    var themeSheet by remember { mutableStateOf(false) }
    val overdue = AppStore.state.reminders.count { it.deletedAt == null && !it.done && dueStatus(it.snoozedUntil ?: it.dueAt) == "overdue" }
    BottomSheet(title = t("nav.more"), onClose = { UiStore.moreOpen = false }) {
        Column {
            MoreRow("bell-outline", t("tab.reminders"), badge = overdue) { UiStore.setTab("reminders") }
            MoreRow("view-grid-outline", t("kp.speedDial")) { UiStore.open(Overlay.SpeedDial) }
            MoreRow("account-multiple-plus-outline", t("spd.mergeDuplicates")) { UiStore.open(Overlay.Merge) }
            MoreRow("trash-can-outline", t("hdr.trash")) { UiStore.setTab("trash") }
            Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(1.dp).background(C().line))
            MoreRow("translate", t("st.language"), currentLang().native) { langSheet = true }
            MoreRow(
                when (settings.theme) { "light" -> "weather-sunny"; "dark" -> "weather-night"; else -> "theme-light-dark" },
                t("st.theme"), t("st.${settings.theme}"),
            ) { themeSheet = true }
            MoreRow("cog-outline", t("hdr.settings")) { UiStore.open(Overlay.SettingsSheet) }
            MoreRow("information-outline", t("st.aboutApp")) { UiStore.open(Overlay.About) }
        }
    }
    if (langSheet) com.callmony.ui.components.LanguageSheet { langSheet = false }
    if (themeSheet) com.callmony.ui.components.PickSheet(
        t("st.theme"),
        listOf("light", "dark", "auto").map { com.callmony.ui.components.PickOption(it, t("st.$it")) },
        settings.theme, { themeSheet = false },
    ) { v -> AppStore.updateSettings { it.copy(theme = v) } }
}

@Composable
private fun MoreRow(icon: String, label: String, value: String? = null, badge: Int = 0, onPress: () -> Unit) {
    val C = C()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPress() }.height(52.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MdiIcon(icon, 22, C.sub)
        Text(label, fontSize = F.body.sp, fontWeight = FontWeight.Medium, color = C.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (badge > 0) CountBadge(badge)
        if (value != null) Text(value, fontSize = F.small.sp, color = C.sub, maxLines = 1)
    }
}

/* ---------------- OverlayHost ---------------- */

@Composable
private fun OverlayHost() {
    // v1.6.35 — a stale keyboard no longer covers a freshly opened modal
    // (user report: "when keyboard is open then if some modal opens up,
    // the keyboard is covering it"). Typing in a field leaves the IME
    // up; the moment ANY overlay opens on top of it, focus clears and
    // the keyboard hides — the modal starts clean, and the IME comes
    // back for THAT modal when the user taps one of its fields. Sheets
    // additionally imePad (Sheet.kt) so the keyboard can never cover
    // them from below. SearchOverlay is EXEMPT: it deliberately raises
    // the keyboard on its own (v1.6.15 user request) — never fight it.
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    LaunchedEffect(UiStore.overlayStack.size) {
        if (UiStore.overlayStack.isNotEmpty() &&
            UiStore.overlayStack.lastOrNull() !is Overlay.Search
        ) {
            focus.clearFocus()
            keyboard?.hide()
        }
    }
    // a page that gets another page on top of it (contact, then an entry) comes
    // back where it was left: same tab, same scroll position
    val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val keys = UiStore.overlayStack.mapIndexed { i, o -> "$i:$o" }
    val seen = remember { mutableSetOf<String>() }
    LaunchedEffect(keys) {
        (seen - keys.toSet()).forEach { holder.removeState(it); seen.remove(it) }
        seen.addAll(keys)
    }
    UiStore.overlayStack.lastOrNull()?.let { overlay -> holder.SaveableStateProvider(keys.last()) {
        Box(Modifier.fillMaxSize().background(com.callmony.ui.kit.C().canvas)) {
            when (overlay) {
                is Overlay.Contact -> ContactDetailOverlay(overlay.recordID, overlay.initialSeg)
                is Overlay.ContactEdit -> ContactEditorOverlay(overlay.recordID)
                is Overlay.ContactNew -> ContactCreatorOverlay(overlay.phone, overlay.name)
                is Overlay.ListDetail -> ListDetailOverlay(overlay.listId)
                is Overlay.ListEdit -> ListEditOverlay(overlay.listId, overlay.ownerId, overlay.kind)
                is Overlay.EntryEdit -> EntryEditOverlay(overlay.entryId, overlay.ownerId, overlay.entryType, overlay.kind, overlay.groupId)
                is Overlay.NoteEdit -> NoteEditOverlay(overlay.noteId, overlay.ownerId)
                is Overlay.ReminderEdit -> ReminderEditOverlay(overlay.reminderId, overlay.ownerId)
                is Overlay.BankEdit -> BankEditOverlay(overlay.bankId, overlay.ownerId)
                is Overlay.SettingsSheet -> SettingsOverlay()
                is Overlay.Search -> SearchOverlay()
                is Overlay.Calculator -> CalculatorSheet()
                is Overlay.Merge -> MergeOverlay()
                is Overlay.SpeedDial -> SpeedDialOverlay()
                is Overlay.Backup -> SettingsOverlay()
                is Overlay.About -> AboutOverlay()
            }
        }
    } }
}

/* v1.6.21 — plain mutable timestamp holder for the autolock idle tracker.
   Deliberately NOT Compose state: it is written on every touch (gesture
   observer) and read only by the 10 s idle poller — both on the main
   dispatcher — so it must never enter the snapshot system (the v1.6.20
   freeze report showed the main thread blocked ~6 s inside Snapshot.current
   on this exact write). */
internal class TimeRef(var v: Long)
