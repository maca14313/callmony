package com.callmony.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.key
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.State
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.callmony.i18n.t
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.ui.kit.C
import com.callmony.ui.kit.IconBtn
import com.callmony.ui.kit.Toasts
import com.callmony.ui.kit.vibrate

/* Sheet & BottomSheet — the overlay containers used by every modal in the
   app (port of src/components/kit.tsx Sheet + BottomSheet). */

/* v1.6.36 — POSITION-AWARE IME LIFT (user report on the v1.6.35 fix: "now
   the save button and its container goes up higher, that it covers the
   input and other components"). Every sheet renders INSIDE the app's
   content area, which already ends one BOTTOM-NAV above the window
   bottom — a plain imePadding() lifts by the FULL keyboard height, so the
   footer band floated a whole nav higher than the keyboard top, squeezing
   the form under it (and some Samsung/OneUI builds double-apply the inset,
   floating it even higher). This modifier measures the real distance from
   the composable's bottom edge to the WINDOW bottom (the nav, exactly),
   consumes that much of the IME inset, and only then applies imePadding —
   the footer comes to rest EXACTLY on the keyboard's top edge, giving the
   form back the nav-height of dead space. Keyboard closed → IME inset is
   0 → no padding at all, byte-identical to before. */
fun Modifier.imeLiftPadding(): Modifier =
    composed {
        var belowPx by remember { mutableIntStateOf(0) }
        val density = LocalDensity.current
        this
            .onGloballyPositioned { c ->
                val root = c.findRootCoordinates()
                val bottom =
                    (root.size.height - (c.positionInWindow().y + c.size.height)).toInt().coerceAtLeast(0)
                if (belowPx != bottom) belowPx = bottom
            }
            .consumeWindowInsets(
                androidx.compose.foundation.layout.PaddingValues(
                    bottom = with(density) { belowPx.toDp() },
                )
            )
            .imePadding()
    }

/** Full-screen sheet — cheap fade animation (v1.6.10 perf fix). */
@Composable
fun Sheet(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    onLongPressSubtitle: (() -> Unit)? = null,
    /** v1.6.18 — tapping the subtitle (e.g. the phone number in the contact
     *  navbar) performs this action (place the call); long-press still copies
     *  (onLongPressSubtitle). A small call icon rides beside the text.
     *  v1.6.36 — the icon can carry its OWN action (onSubtitleIconTap):
     *  the contact navbar's number text now opens the phone-number options
     *  (user report) while the little icon keeps dialing — old features
     *  intact, one tap apart. */
    onSubtitleTap: (() -> Unit)? = null,
    onSubtitleIconTap: (() -> Unit)? = null,
    avatar: (@Composable () -> Unit)? = null,
    headerRight: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    scrollable: Boolean = true,
    content: @Composable () -> Unit,
) {
    val C = C()
    // v1.6.15: the native back button closes the sheet itself (inner
    // handlers take precedence over the shell's root back handler)
    com.callmony.ui.kit.AppBackHandler(enabled = true) { onBack() }
    // v1.6.26 — sheets render INSIDE the shell's content area (between the
    // app header and the always-visible bottom nav), so they no longer pad
    // the system bars themselves — the shell already did it above, and the
    // nav below owns the gesture-bar inset. (Previously each sheet was a
    // full-screen surface and had to handle both insets itself.)
    // v1.6.35 — IME LIFT (user report: "when keyboard is open then if
    // some modal opens up, the keyboard is covering it"): typing inside a
    // modal lifts it above the keyboard so the footer and the bottom
    // fields are never covered.
    // v1.6.36 — the lift is POSITION-AWARE (imeLiftPadding above): the
    // footer now rests exactly on the keyboard top — never a nav-band
    // higher (which squeezed the form under the save bar).
    Column(
        Modifier
            .fillMaxSize()
            .background(C.canvas)
            .imeLiftPadding()
    ) {
        // header: back chevron · avatar · title (auto-shrink) · actions
        // v1.6.25 — compact (redesign spec): 48dp header band, 2dp band
        // padding — every control preserved, just less air.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconBtn("arrow-left", onBack, size = 44, color = C.ink)
            if (avatar != null) {
                Box(Modifier.padding(start = 2.dp)) { avatar() }
            }
            Column(Modifier.weight(1f).padding(start = if (avatar != null) 6.dp else 4.dp)) {
                Text(
                    title,
                    fontSize = F.h2.sp,
                    fontWeight = FontWeight.Bold,
                    color = C.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LongPressText(
                            text = subtitle,
                            onLong = onLongPressSubtitle,
                            onTap = onSubtitleTap,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        // v1.6.18 — the call icon: its OWN action when set
                        // (v1.6.36 — the contact navbar: the icon dials while
                        // the number text beside it opens the options);
                        // long-press on the text copies it (as before).
                        if (onSubtitleTap != null) {
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(C.brandSoft)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { (onSubtitleIconTap ?: onSubtitleTap)() },
                                contentAlignment = Alignment.Center,
                            ) {
                                com.callmony.ui.kit.MdiIcon("phone", 15, C.brand)
                            }
                        }
                    }
                }
            }
            if (headerRight != null) {
                Row(verticalAlignment = Alignment.CenterVertically) { headerRight() }
            }
        }
        // body
        // v1.6.14: footer-less sheets (ContactDetail, Calculator…) used to
        // let their content run down to the screen edge — under the phone's
        // gesture/navigation bar. v1.6.26: the always-visible app nav now
        // terminates the content area above the system bar, so the old
        // navigationBarsPadding here would just add dead air above it.
        Box(
            Modifier
                .weight(1f)
        ) {
            if (scrollable) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp)
                        .padding(top = 6.dp, bottom = 24.dp),
                ) { content() }
            } else {
                Column(Modifier.fillMaxSize()) { content() }
            }
        }
        if (footer != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(C.canvas)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) { footer() }
        }
    }
}

/** Small text that copies itself on long-press (400 ms, like RN edition).
 *  v1.6.18: optional onTap — when set, a plain tap performs that action
 *  (the contact navbar number: tap = call, long-press = copy). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LongPressText(
    text: String,
    onLong: (() -> Unit)? = null,
    onTap: (() -> Unit)? = null,
    color: Color? = null,
    fontSize: Int = 13,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
) {
    val C = C()
    // v1.6.25 — default indication (visible tap feedback) when tappable
    val tappable = onTap != null || onLong != null
    Box(
        modifier.combinedClickable(
            enabled = tappable,
            onClick = { if (onTap != null) onTap() },
            onLongClick = {
                vibrate(longArrayOf(20))
                if (onLong != null) onLong()
                else {
                    Platform.share.copyText(text)
                    Toasts.toast(t("act.copied"))
                }
            },
        ),
    ) {
        Text(
            text,
            fontSize = fontSize.sp,
            color = color ?: C.sub,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Partial bottom sheet — grabber, whole header tappable, four close paths.
 *  v1.6.17: the sheet now carries its OWN full-size scrim and pins itself to
 *  the BOTTOM-CENTER of the host. Previously every BottomSheet rendered as a
 *  bare Column — inside OverlayHost's plain Box that meant TOP-START, so the
 *  PIN keypad, restore sheet and all long-press menus appeared stuck to the
 *  top-left corner. Wrapping every call site was error-prone; the container
 *  now guarantees correct placement for all ~25 usages. */
@Composable
fun BottomSheet(
    title: String? = null,
    onClose: () -> Unit,
    maxHeightPct: Float = 0.86f,
    noScroll: Boolean = false,
    headerRight: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val body: @Composable () -> Unit = {
        BottomSheetBody(title, onClose, maxHeightPct, noScroll, headerRight, content)
    }
    if (SheetPortal.hosts == 0 || LocalInSheetHost.current) {
        body()
        return
    }
    val latest = rememberUpdatedState(body)
    DisposableEffect(Unit) {
        val entry = SheetPortal.Entry(latest)
        SheetPortal.stack.add(entry)
        onDispose { SheetPortal.stack.remove(entry) }
    }
}

/* A sheet asked for from inside a scrolling page (the ledger, lists or
   reminders sections) has no screen edge to pin to: it used to be laid out
   inline, at the end of the page. Every BottomSheet therefore renders in the
   shell's root slot, wherever it was declared. Without a shell (previews,
   component tests) it falls back to rendering in place. */
object SheetPortal {
    class Entry(val content: State<@Composable () -> Unit>)

    val stack = mutableStateListOf<Entry>()
    var hosts by mutableIntStateOf(0)
}

internal val LocalInSheetHost = compositionLocalOf { false }

@Composable
fun SheetPortalHost() {
    DisposableEffect(Unit) {
        SheetPortal.hosts++
        onDispose { SheetPortal.hosts-- }
    }
    CompositionLocalProvider(LocalInSheetHost provides true) {
        for (e in SheetPortal.stack.toList()) key(e) { e.content.value() }
        com.callmony.ui.kit.HostSheetsHost()
    }
}

@Composable
private fun BottomSheetBody(
    title: String?,
    onClose: () -> Unit,
    maxHeightPct: Float,
    noScroll: Boolean,
    headerRight: (@Composable () -> Unit)?,
    content: @Composable () -> Unit,
) {
    val C = C()
    // v1.6.15: the native back button closes the bottom sheet first
    com.callmony.ui.kit.AppBackHandler(enabled = true) { onClose() }
    Box(
        Modifier
            .fillMaxSize()
            .background(C.scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClose() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // absorb taps so touching the sheet itself never dismisses
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                // v1.6.25 — flat spec: a modest 6dp lift (was 10dp) — the
                // sheet floats over the scrim without a heavy shadow.
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(C.card)
                // v1.6.35 — IME LIFT: a bottom sheet carrying a text input
                // (custom category, quick add…) rises above the keyboard
                // instead of being covered by it.
                // v1.6.36 — POSITION-AWARE (see imeLiftPadding): it rests
                // exactly on the keyboard top, never a nav-band higher.
                .imeLiftPadding(),
                // v1.6.26: no navigationBarsPadding — BottomSheets anchor on
                // top of the always-visible app nav inside the content area;
                // the nav owns the system gesture-bar inset.
        ) {
            // grabber row — tapping it closes the sheet
            Box(
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onClose() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .width(44.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(C.line),
                )
            }
            if (title != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        fontSize = F.h2.sp,
                        fontWeight = FontWeight.Bold,
                        color = C.ink,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (headerRight != null) headerRight() else IconBtn("close", onClose, size = 40)
                }
            }
            Box(Modifier.weight(1f, fill = false).heightIn(max = (maxHeightPct * 760).dp)) {
                if (noScroll) {
                    Column(Modifier.fillMaxWidth()) { content() }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 18.dp),
                    ) { content() }
                }
            }
            // NOTE: no Toaster here — the single shell-level Toaster in
            // CallmonyApp renders after this sheet in z-order, so toasts show on
            // top of every sheet. A second instance here duplicated every toast.
        }
    }
}

/** Scrim wrapper for half-modals (KeypadSheet, pickers…) — tap dismisses. */
@Composable
fun SheetScrim(onDismiss: () -> Unit, fill: Boolean = false, content: @Composable () -> Unit) {
    val C = C()
    Box(
        Modifier
            .fillMaxSize()
            .background(C.scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
    ) {
        Box(
            Modifier
                .align(if (fill) Alignment.Center else Alignment.BottomCenter)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {},
        ) { content() }
    }
}

/** Generic long-pressable row wrapper (650 ms like the RN cards).
 *  v1.6.25 — default indication: rows now visibly react to taps (user
 *  report: every input needs a clicked indication) — the explicit
 *  indication=null is gone; the bounded press veil comes from the app
 *  root's LocalIndication. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PressableRow(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier.combinedClickable(
            onClick = onClick,
            onLongClick = {
                vibrate(longArrayOf(30))
                onLongClick?.invoke()
            },
        ),
    ) { content() }
}
