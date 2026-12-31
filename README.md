# callmony — Kotlin Multiplatform edition

**callmony** — *Talk. Track. Settle up.* — a contacts-first money ledger
Android app (and now iOS too), rebuilt as a **100% Kotlin Multiplatform
(KMP) + Compose Multiplatform** application from the React Native edition.

This repository contains:

| Path | What it is |
|---|---|
| `composeApp/` | **The KMP app (the product).** One shared Compose UI for Android + iOS |
| `react-native/` | The original React Native edition (reference — features & docs parity) |
| `iosApp/` | The iOS Xcode project (SwiftUI shell + shared framework) |

---

## What is callmony?

A phone-first ledger for people who do business by phone call:

- **Calls & Recents** — the real system call log, instant `ACTION_CALL` dialing,
  call cards with balance pills, favorites, direction filters
- **Keypad** — 12-key dialer half-modal with T9 live matches, exact-match pill,
  smart paste, speed dial (long-press 2–9)
- **Contacts** — full address book with 12 quick-action tiles, per-contact
  ledger/lists/notes/reminders/banks, socials, in-app create & edit
- **Money ledger** — credit/debit/income/expense entries, line items with math,
  payments, settle-up, groups, categories, due dates with auto-reminders
- **Calculating lists** — tick-to-pay rows, per-row discounts/tax, whole-list
  charges, post-to-ledger, templates, repeats, bill sharing
- **Notes / Reminders / Bank accounts** — pinned notes with colors, reminder
  notifications with exact alarms + snooze, masked bank accounts
- **Calculator** — full expression evaluator with memory + use-value flow
- **Search** — everything-search across contacts, entries, lists, notes,
  reminders and banks with weighted ranking (T9, initials, multi-token)
- **5 languages** — English · አማርኛ · Afaan Oromoo · العربية (RTL) · ትግርኛ
- **PIN lock** — 4-digit PIN, autolock, salted SHA-256 storage
- **Data safety** — mirrored writes, JSON backup/restore (merge or replace),
  vCard/CSV/statements exports
- **Offline-first** — no network dependency anywhere

See `react-native/docs/` for the complete feature inventory
(FEATURES.md), UI reference (UI_REFERENCE.md), internals (ARCHITECTURE.md)
and user guide (USER_GUIDE.md). The KMP edition implements the same
feature set.

## Building

### Android APK

Requirements: JDK 17+, Android SDK (platform 34 + build-tools 34).

```bash
./gradlew :composeApp:assembleRelease
# → composeApp/build/outputs/apk/release/composeApp-release.apk
```

The release APK is signed with the committed sideloading keystore
(`composeApp/callmony-release.keystore` — same as the RN edition).

### iOS (requires a Mac with Xcode 15+)

```bash
cd iosApp && open iosApp.xcodeproj
# The Xcode build phase runs:
#   ./gradlew :composeApp:embedAndSignAppleFrameworkForXcode
```

## Architecture (KMP edition)

```
composeApp/src/
  commonMain/kotlin/com/callmony/
    lib/       Store (zustand-port using Compose snapshot state), Db (mirrored
               JSON persistence), Calc (money math), Utils (dates/phones/T9
               search), Exporters (vCard/CSV/statements), Calls (dialing)
    model/     Types — the exact RN data model (all @Serializable)
    i18n/      en/am/om/ar/ti — 976 keys each (same as the RN edition)
    platform/  Platform service interfaces (calls, call log, contacts, notify,
               share, kv-store, ui) — implemented per platform
    theme/     The exact RN palette (light/dark tokens)
    ui/        The whole Compose UI:
      CallmonyApp.kt    shell (header, bottom nav, more sheet, overlays)
      kit/              Btn/Chip/Pill/Card/Money/Avatar/toast/confirm…
      components/       Sheet/BottomSheet, SwipeRow, Keypad, Calculator,
                        ContactPicker, LanguageSheet
      screens/          Recents, General, Reminders, Trash
      sections/         Ledger, Lists, Notes, Reminders, Banks (shared)
      overlays/         ContactDetail/Editor, EntryEdit, ListOverlays,
                        Editors, Settings+Lock, Onboarding, Search, SpeedDial,
                        Merge, About, AlarmDialog
  androidMain/          Android actuals + services (CallLog provider,
                        ACTION_CALL, ContactsContract batch editing,
                        AlarmManager notifications, clipboard/share)
  iosMain/              iOS actuals + services (tel: handoff, UIPasteboard,
                        NSUserDefaults/files persistence)
iosApp/                 Xcode project (SwiftUI shell)
```

Every screen, sheet, gesture and business rule mirrors the React Native
edition 1:1 — the i18n catalogs, theme tokens, money math (r2/epsilon),
search scoring, phone normalization and data model are exact ports of the
RN source in `react-native/src/`.

## Versioning

**1.7.2 (versionCode 69)** — see `react-native/docs/CHANGELOG.md` for the
feature history.

- **1.7.2 (vc69)** — black, white and grey look, favorites that fold away on
  scroll, calls in one block per day, new contact page and General screen.
- **1.7.1 (vc68)** — borderless cards, buttons and fields (a soft fill instead
  of an outline), a new keypad and calculator with round keys, and Figtree as
  the one app font.
- **1.7.0 (vc67)** — every feature checked end to end, and the UI redrawn.
  Fixes: repeating reminders no longer end or skip when ticked, restore from
  file works (the picker used to lose the file), merging contacts carries the
  money, lists, notes and reminders across, "mark all paid" respects discount
  and tax, thousands separators in typed amounts, calculator percent and minus
  signs, PIN change flow, phone matching across number formats, balances that
  agree on every screen. UI: white canvas, neutral greys, one accent, labelled
  navigation, one filter row on Recents, new General, contact, list, settings,
  notes, bank and speed-dial screens; Arabic mirrors right to left.
- **1.6.51 ROLLBACK (vc66)** — the user asked to go back to v1.6.51
  ("forget about the ui shit, just go back v1.6.51"), so that is what
  shipped: the app source tree is byte-identical to the original v1.6.51
  release (commit 9cfd972) except ONE build line, versionCode 62 -> 66,
  because Android refuses to install an APK with a lower build number
  over the installed v1.6.54 (65) and the only alternative,
  uninstall-first, would delete user data. versionName stays 1.6.51.
  The Light Glass redesign tree (v1.6.52 re-skin + the v1.6.53 spec
  corrections + the v1.6.54 Round 2 list) is abandoned wholesale. Data
  written by v1.6.52-54 loads cleanly under v1.6.51 (git diff over
  model/, Db.kt, Persist.kt, Store.kt, AutoBackup.kt between the two is
  EMPTY — the UI rounds never touched the data layer; same JSON schema,
  same storage keys, same loader) — verified before rolling back. Signed
  with the same release key as every prior release, so it installs as a
  direct update with data intact. v1.6.52-54 are NOT deleted: they remain
  in git history and on the Releases page.
- **1.6.54** — THE ROUND 2 CORRECTION LIST (the user's exact 10-point fix
  list, sent with v1.6.53 screenshots, applied through SHARED COMPONENTS):
  sheets/menus/dialogs are 100% OPAQUE white over an Ink@40% scrim (the
  @96% glass let the page behind read through Add entry / Keypad / More);
  the bottom nav derives ONE selected item from the current ROUTE
  (Calculator overlay -> Calculator, Settings/Trash/More-open -> More —
  NavSlot takes an explicit `selected` now) with the "Calc" label that
  fits at 360dp while the screen title keeps the full "Calculator"; ZERO
  TRUNCATION — button/chip/pill/tile/sheet/ledger labels wrap to two
  lines and every Money value autosizes (new AutoFitText
  measure-and-shrink) between 14sp and 44sp on one line, and the
  Calculator header's four actions collapse into one History pill + a
  three-dot overflow menu (Sigma/Paste/Copy) so the title renders whole;
  chip rows get REAL edge fades (graphicsLayer Offscreen + drawWithContent
  + BlendMode.DstIn, 24dp bands, 16dp content padding — the old fade
  PAINTED color over the chips) and Segmented tabs ride ScrollRow; every
  avatar is the BrandLight->BrandDark gradient with white 600-weight
  initials (the per-contact pastel palette is unreferenced); the keypad
  shows the typed number ABOVE the keys (ExtraLight 48sp Brand) with up
  to 2 suggested contacts under it and the gradient call button whenever
  a number is typed; the background is PURE WHITE everywhere (the blue/
  peach gradient and both glows deleted — "the bg should be only white";
  brand blue lives only in components) so the transparent app bar is
  IDENTICAL on every screen and the area behind the gesture bar has no
  seam; the calculator's numTints checkerboard is gone — digits/⌫/± all
  white, operators Brand50, "=" the Brand gradient, AC Danger. Tests
  285 (NEW Round2V1654Test x7 at w360dp: route selection, label pins,
  money autosize bounds, hero edge-clearance at 360dp, keypad contract,
  calculator compose; the LightGlass canvas pin updated to
  pure-white/zero-glows/Ink@40%); the 3 full-battery timeouts are the
  documented sandbox Robolectric flakiness (ContactDetailV1636 A/B-proven
  flaky on the pristine v1.6.53 baseline; RecentsV1615 passed on rerun;
  the Round2 keypad test was corrected to the observable contract and
  passes). APK 1.6.54 vc65 (9.24MB), same release key as always; both
  iOS targets compile; the 360dp audit table (all 10 points PASS) is in
  `sandbox/chat-logs/2026-11-22-b-v1.6.54-round2-corrections.md`.
- **1.6.53** — THE LIGHT GLASS SPEC-CORRECTION ROUND ("what you did is not
  correct"): the v1.6.52 re-skin was audited against the user's 12-point
  design language and every deviation fixed. THE CANVAS is now exactly the
  spec's three stops (#EAF3FF → #FFFFFF → #FFF3EE — the extra #F3F8FF
  fourth stop is gone) with EXACTLY TWO radial glows — brand top-left at
  ≤12% alpha and warm peach BOTTOM-RIGHT at ≤10% (the v1.6.52 teal third
  glow and ~55% center alphas are gone; the constants are exposed as
  GlassTokensSpec and pinned by LightGlassV1653Test). THE BOTTOM NAV
  carries its 10sp labels under every slot, ALWAYS visible (white active,
  white @80% inactive), the selected item sits on a fully-round white@20%
  PILL, and the dialer FAB breathes a gentle one-shot PULSE RING — three
  ~1.6s cycles then off (bounded: the zero-infinite-animations rule from
  the v1.6.51 RenderThread ANR lesson stands), suppressed entirely when
  the OS requests reduced motion (new Platform.ui.reduceMotion hook;
  Android reads the global animator-scale-0 setting). The nav's total
  height stays exactly 71dp — the labels live INSIDE the existing 64dp
  bar, so the v1.6.46/47 keypad-band pin (264−71=193dp) holds. HERO
  NUMERALS: the General net balance renders through the new HeroNumeral
  component — 48sp Lexend Light in Brand (Danger red when negative),
  auto-shrinking down a 48→20sp ladder until the money string fits ONE
  line (measured, never ellipsized or clipped). CHIPS: unselected chips
  are WHITE with Muted text (the grey chip tone is gone); selected stay
  Brand50 + Brand. PRESS FEEDBACK: the app-wide press veil is
  brand-tinted in light mode (the spec's pressed = Brand50 grammar; dark
  keeps the black veil). STATUS PILLS: semantic tones (green/red/amber)
  always carry a sign — the caller's icon or a 4dp dot — never color
  alone. THE KEYPAD dialer sheet gets its overlay treatment: 36dp top
  corners, ≥96% opaque surface, brand-tinted shadow, white key tiles with
  the brand@10% hairline, and the call button is the BrandLight→BrandDark
  gradient with a tinted shadow. ONE BRAND COLOR: the swipe-action
  rainbow (teal/green/blue/amber/grey), the calculator's five-hue digit
  palette, the amber favourite stars and every off-palette hex in
  screens/sections/overlays are re-pointed onto Brand/BrandDark/Success/
  Danger tokens — the whole app reads one confident blue. SECTION TITLES
  drop to 14sp Medium and sheet titles to 20sp SemiBold (the ExtraBold
  shout is gone — Light Glass is calm); ScrollRow chip strips carry a
  soft 16dp edge fade hinting at hidden content; the trash/restore dialog
  uses the 28dp overlay radius; all four tab screens cap their content
  column at 480dp centered (spec 5: landscape/desktop width). Tests
  278/278 (273 + 5 new LightGlassV1653 pins: the canvas stops/glows, the
  always-visible nav labels, the 71dp nav geometry, the hero numeral
  single-line contract, the bounded pulse + reduced-motion hook). APK
  1.6.53 vc64, same release key as always; both iOS targets compile; the
  .tar build artifact ships beside the APK in releases/ and on the GitHub
  Release.
- **1.6.52** — THE LIGHT GLASS REDESIGN: the whole app re-skinned to the
  Light Glass spec — AppColors/AppShapes design tokens (brand blue
  #1F7AEC, 24dp cards, 36dp sheets, swap-the-file to rebrand), a
  re-themed Material3 wrapper (never default purple) with the **Lexend**
  typeface bundled at six weights (200/300 hero numerals, 400 body, 500
  labels, 600 titles) flowing to every Text through a family-only ambient
  style (metrics stay pixel-pinned — the canvas ladder and prefix-slot
  geometry are untouched), the entire icon surface (51 glyphs) rebuilt as
  **Lucide-style 1.8dp round-cap strokes**, every full-screen surface over
  the #EAF3FF→#FFF3EE gradient with soft radial glows (drawBehind, no
  blur — identical on every platform), glass cards (white
  @78% + brand hairline + brand-tinted shadows), gradient pill buttons
  with press-scale motion, underline text fields, gradient-initials
  avatars, the floating solid-Brand bottom bar (28dp radius, 12dp insets)
  with a 68dp gradient dialer FAB. The nav band stays exactly 71dp so the
  v1.6.46/47 keypad-band pin (193dp) holds; no new infinite animations.
  All 273
  tests green; APK 1.6.52 vc63 same release key as always; the .tar build
  artifact ships beside the APK in releases/ and on the GitHub Release.
- **1.6.51** — THE ANR-REPORT ROUND: the two MAIN THREAD BLOCKED field
  reports (both parked inside HardwareRenderer natives that WAIT ON THE
  RENDERTHREAD — `nSyncAndDrawFrame` 101s / `nSetStopped` 34.8s on a
  Galaxy A12) are answered three ways: the watchdog's ANR dump now carries
  the RENDERTHREAD's own live stack (the missing evidence — the next
  pasted report shows exactly where the stall lives), a proven blockage
  (or a crash) force-flushes the whole store to the Downloads/Callmony
  auto-backup file SYNCHRONOUSLY before the report is written (a dying
  process cannot wait for the async queue), and the app's ONLY infinite
  animation (the alarm bell's pulse) is bounded to ~14s — zero infinite
  animations remain. NO DATA LOSS THROUGH THE KILL PATHS: the autosave is
  a MAX-WAIT loop now (the old debounce restarted per keystroke —
  continuous typing never persisted, and a payable draft had no autosave
  at all, so a hard kill dropped it wholesale); a draft becomes a real row
  within 600ms of the first payable keystroke and a live row keeps
  updating mid-typing, so any kill can only ever cost the last
  half-second of typing. AND the prefix slot FOLLOWS THE FONT ("the dot
  bised number is showing up in the second row"): the width is computed
  from the canvas's own px choice and the widest line number — "1." never
  wraps again, bullet/number/none still start at the same x. Tests
  273/273.
- **1.6.50** — THE THIRTEEN-REPORT REFINEMENT ROUND: (1) the copy beside
  the Pay button exports ALL things on the canvas — title, every
  committed line with its total + date, its payments, the ACTIVE line
  with its live total (new `activeExportNote()`), items, TOTAL and
  Paid · Remaining; (2) the commit+persist button is called **SAVE** now
  (same action, all five languages); (3) the currency beside every total
  is PLAIN TEXT again — only the HEADER's chip is tappable (writes the
  live setting; the scoped per-line picker is deleted, the ` ~USD` data
  still renders); (4) **ONE font size for edited and locked alike** —
  `CalcFontSizes` collapsed to a single number feeding the active field
  (Compose + native), locked lines, totals, prefix and steps — plus the
  prefix slot ALWAYS RESERVED (centered 14dp): bullet / number / none all
  align at the same x; (5) the show-your-work steps ride their own soft
  container, aligned with the line above by the prefix column; (6) the
  font-size picker is an ELEVEN-STOP PIXEL LADDER (12…22 px, riding the
  entry as `calcFontSize`; legacy s/m/l decode); (7) the keypad is
  INSTANT (every key fires on touch-DOWN — `clickable`'s release-fire
  was the lag) and REPEATING under a held finger (⌫ 350ms + 55ms, space
  420ms + 90ms; a held space types real spaces via the `␣!` spelling;
  the schedule pinned pure); (8) the bundled **IBM Plex Sans** typeface
  (SIL OFL, four static weights instanced from the official variable
  font) renders everything that goes with a calculation — both input
  modes, locked lines, totals, steps, title, keypad glyphs, card
  previews; (9) the title's underline hugs the title (~2dp, was ~8dp);
  (10) the entry card is a THREE-ZONE design — hero row (ring, title +
  meta, 17sp amount), the calculation in its own hairline container, and
  a status strip with pencil + chevron at the foot; (11) the contact
  page's "Single entries" heading row (+ and ✕) is GONE — entries list
  directly, the ＋ FAB remains the add, General keeps its heading;
  (13) the backup round trip is PINNED to carry every canvas field
  (exprNote with ⏎/@date/~currency markers, calcTitle, calcPrefix,
  calcCurrency, calcFontSize, payments) — legacy backups still load.
  Report #12 arrived cut off ("in the contact detail page", no body) —
  nothing implemented for it.
- **1.6.49** — THE TEN-REPORT ROUND: (1) THE CURRENCY BESIDE EVERY TOTAL
  IS TAPPABLE — a tiny chip prints the currency each total renders in
  (the line's own → the entry's sum currency → the live setting) and its
  tap opens the scoped picker: the sum's chip writes the entry's
  `calcCurrency`, a committed line's chip rewrites that line (riding the
  save as a ` ~USD` marker), the active line's chip rides its commit;
  (2) the COPY and ✕ buttons moved ONTO the individual total's own row
  (the total, currency chip, paid hint, date, lock, copy and delete all
  share one row); (3) the individual total renders at the line TEXT's
  own size in every state, the live total aligns under the field (the
  pushed-left fix), the date renders 11sp Normal, and the ledger's left
  rail tightened (~32dp from the edge, was ~64dp); (4) the sum total row
  is COMPACT (ring 40→30dp, one tight line) and the circle counts what
  is PAID — 0% with nothing paid (it counted what was left, so a fresh
  entry read "100"), green at 100%, matching the entry cards; (5) THE
  BREAK SURVIVES THE LOCK — the enter key's newline rides the grammar as
  the ⏎ marker (U+23CE) and the display puts the visual break back: a
  multi-line calculation STAYS multi-line when locked, saved, reopened;
  (6) the TITLE INPUT sits UNDER the header and the new Aa font-size
  icon ON the header opens the S/M/L picker (riding the entry as
  `calcFontSize`); (7) THE EDIT-ENTRY PAGE IS DELETED — the canvas IS
  the editor (every old form field seeds once and rides along; items
  data intact); (8) the contact detail's ＋ Credit/＋ Debit pills are
  GONE — the ledger FAB's (and the header row's) ＋ opens a compact kind
  chooser (root-level host sheet, ownerId explicit — round two fixed a
  cross-wired RootFab slot and a below-viewport sheet); (9) the entry
  cards preview the WHOLE calculation (up to four lines, ⏎ folded);
  (10) PAYMENTS UPDATE — tapping a recorded payment in the modal reopens
  the sheet as an UPDATE form, rewriting it in place
  (`AppStore.updatePayment`). Tests 253/253.

- **1.6.48** — THE SEVEN-REPORT CALCULATOR ROUND: (1) THE CURRENCY
  ACTUALLY CHANGES — `money()`/`compactMoney()` default to the LIVE
  setting instead of hard-coded ETB (Settings always had the picker; the
  calculator kept printing "Br" whatever the user chose), and a new
  currency chip on the canvas header opens a compact picker so it changes
  right where the calculating happens; (2) the sum total's number sits
  BESIDE the "TOTAL" label on one row, not under it; (3) the individual
  line's date sits beside ITS OWN total (moved down from the text row);
  (4) WHAT CALCULATES IS DECIDED BY THE MODE IT WAS WRITTEN IN — new pure
  `applyModeSplit()` splits glued tokens at every text-keyboard /
  number-keyboard boundary, so "555555555dsssssss" (keypad number +
  QWERTY word, no space) still calculates 555555555, while text-keyboard
  numbers stay quoted annotations; round-trip stable through the save;
  (5) ONE font size for every line total (locked or not — 16sp SemiBold
  both) on a tighter vertical rhythm; (6) THE ENTER KEY IS THE LITERAL
  NEWLINE INSIDE the same individual calculation (round three: the user
  explained the why — v1.6.47's enter committed the line) — the line
  keeps calculating across the break, ⌫ over a trailing newline removes
  just it, and the newlines fold to spaces at commit so the saved grammar
  stays one-line-per-calculation; Next remains the one commit + save key;
  (7) THE LOCK ICON RETURNS at text height — a plain inert 14dp glyph at
  the head of every committed line (open lock beside the active field).
  Bonus fix: `saveEntry`'s merge path dropped `calcTitle`/`calcPrefix`
  (edits of existing rows never persisted either). Tests 238/238.

- **1.6.47** — THE SIX-REPORT ROUND: (1) the keypad's bottom row is the
  native keyboard's — a WIDE blank SPACE bar with a normal-width ENTER key
  on the right, and the enter is THE NEWLINE, not the Next button (it
  commits the line and nothing else; Next owns the commit + save);
  (2) the "sometimes the native keyboard opens in number mode" leak is
  dead at the WINDOW level — `UiPlatform.setImeSuppressed` pins
  SOFT_INPUT_STATE_ALWAYS_HIDDEN while the calc keypad is up (the payment
  sheet's fields leaving the IME on screen with no served editor was the
  path the field-level hide could never reach); (3) every line leads with
  a changeable PREFIX — • by default, 1. 2. 3., or none — cycled by the
  chip beside the canvas title and persisted as `LedgerEntry.calcPrefix`;
  (4) THE PAYMENTS FREEZE is killed: the old unlock-time payment snapshot
  froze the list (payments recorded later never showed, and the next save
  WIPED them from the store) — the remap is now keyed by payment ID and
  the live store list flows through it; (5) the vestigial LOCK PILL is
  gone (its tap flipped a state that stopped meaning anything when
  per-line pay moved to the sum total) — a plain tap on a line does
  nothing, a deliberate long-press edits; (6) the LEDGER grows the
  circular ＋ FAB (bottom-right, opens a NEW CANVAS in one tap) and CANVAS
  CARDS — the payment-percentage ring, the status (✓ Paid / Paid 200 /
  500 / Pending), the canvas title and the calculation's first line on
  every card. Tests 228/228.

- **1.6.46** — THE FIVE-REPORT ROUND: (1) the keypad's wide ENTER bar —
  full-width in its own action row UNDER the − key ("just like in the
  native keyboard"), running the same commit + save as Next; (2) the sum
  total is ONE row: the PAY RING (fills as you pay, PERCENTAGE left in its
  centre — 100% → 0%, green when done, no "N left" counting anywhere) with
  the TOTAL text and the Pay chip beside it; (3) NEXT does what Save did,
  so the Save button AND the footer are GONE — the save lands one
  recomposition later through the save pulse (post-commit state),
  backing out CREATES a never-saved draft with something payable, and the
  autosave key now carries item names (renames were invisible to it);
  (4) the canvas header's label became a bottom-border-only TITLE input —
  persisted as `LedgerEntry.calcTitle`, headlining the collapsed band and
  the whole-ledger export; (5) the calculation fonts de-bulked — the
  active line renders 18sp Medium (the native field drops its hard Bold),
  the totals go SemiBold, the keypad glyphs lighten. Tests 220/220.

- **1.6.45** — THE SIX-REPORT ROUND: (1) the system keyboard can never- **1.6.45** — THE SIX-REPORT ROUND: (1) the system keyboard can never
  attach to the number field — NoImeEditText force-hides the IME on every
  focus / window-focus gain (the QWERTY's IME lingering after the Aa → 123
  toggle, the app-resume re-show, OEM focus churn — all dead at the view
  level); (2) payments live ONLY on the sum total: its always-armed Pay
  button opens the payments modal (the full-note history list + Pay +
  Copy) and the LEFT CIRCLE beside it counts still-unpaid lines, settling
  them FIFO as payments land (ring fills with the paid fraction, green
  when done); (3) the text/number colour separation survives save AND
  edit — textModeRanges (quoted numbers + any word: letters only ever
  come from the text keyboard) drives both the locked line's colours and
  the marks rebuilt on unlock; (4) the record-payment sheet is compact —
  four tight rows, the fill action inside the amount field, date + note
  side by side, method chips, one small save; (5) dates on every line and
  every payment everywhere; (6) the copy buttons include the totals — a
  line copies with its own total, and the sum total's copy button exports
  the WHOLE ledger (lines + dates + totals + payments with notes + paid ·
  remaining). Tests 217/217.


- **1.6.44** — THE FIREWALL'S FIRST CAPTURE DECODED, THE NUMBER-MODE CRASH
  KILLED AT THE ROOT: the user pasted back the v1.6.43 crash report and its
  60-frame trace finally named the killer — `et.setText()` inside the
  AndroidView update block (which runs mid applyChanges) fired
  `InputMethodManager.restartInput → TextView.onCreateInputConnection →
  focusSearch(FOCUS_DOWN)`, which walked the Compose tree BEYOND a
  LazyList's bounds and forced a synchronous remeasure/subcompose WHILE THE
  PARENT COMPOSITION WAS STILL BEING APPLIED → ComposeRuntimeError "pending
  composition has not been applied" → the app closes; the same
  beyond-bounds traversal on every keystroke is the reported LAG — one root
  cause, both symptoms. Fix, two independent layers: (1) `NoImeEditText`
  offers NO InputConnection (this field never talks to an IME — the 12-key
  grid is the input method — so TextView's focusSearch never runs at all;
  the native Copy/Cut/Paste/Select-all menu is untouched); (2) text writes
  LEAVE the composition apply phase — the update block posts ONE
  single-flight runnable that applies the programmatic setText + caret
  right after the composition has fully applied. Re-entrancy is now
  structurally impossible. Tests 205/205 (NEW NoImeFieldV1644Test ×3,
  including the SideEffect structural proof that the apply phase no longer
  writes the view).


- **1.6.43** — THE CRASH FIREWALL (user order: "if it continues to crash
  make it to log the error and automatically copy it to clipboard"):
  uncaught exceptions on ANY thread land the full report (kind, version,
  device, thread, boot phase, stack) in LOGCAT + `files/crash-last.txt`
  + `files/crash-history.log` AND THE CLIPBOARD — automatically, at crash
  time — and a main-thread WATCHDOG captures the lag→close signature
  ("it starts to lag, and finally the app closes" — an ANR, which no
  exception handler can see) by dumping the LIVE main-thread stack to the
  same channels BEFORE the system ANR flow runs; the next launch re-copies
  any un-handed-over report and says so with a toast, so the trace can
  always be pasted back to the developer. THE KEYPAD NEVER SITS UNDER THE
  PHONE'S NAVIGATION BAR ("not under the phone netiv navigation… just on
  top of the apps bottom navigation not the mobile, the keypad should
  have some bottom padding"): navigationBarsPadding inside the root keypad
  host lifts the keys above the gesture-bar zone (the canvas colour still
  fills the band — no see-through hole), the grid gains real bottom
  padding, and the canvas now reserves the EXACT covered band by direct
  measurement (the keypad reports its top edge in window px; the covered
  band = canvas bottom − keypad top — inset-independent by construction).
  The num-mode field's recomposition no-op path touches the native view
  ZERO times (synced text/highlight/cosmetics fast-exit + guarded
  setSelection). Tests 202/202 (NEW CrashFirewallTest ×5 + the
  EntryEditCalcV1643Test ×4 keypad/reservation battery).

- **1.6.42** — THE v1.6.41 REPORT LIST, all ten items: (1) the number-mode
  typing lag/close fixed at its only device-side suspects — the native
  field's focus requests are now guarded (only when the view really lacks
  focus — no more IMM restart churn), its per-recompositon textSize/textColor
  writes (each a requestLayout) are cached, and the per-keystroke autosave
  key is only computed for a saved entry; (2) the PLACEHOLDER IS GONE — the
  empty active line now shows the blinking caret (the old decorationBox
  REPLACED the field with example text whenever the line was empty — that
  is why the caret "was not showing" after Next line); (3) the + key is
  BACK on the 1 2 3 row (− takes the bottom-right slot); (4) the clear-✕
  beside the Aa/123 toggle is removed (AC/⌫ own clearing); (5) RTL text
  typed FIRST renders right-to-left (textDirection = Content on the QWERTY
  field); (6) the sum total is a pure read-out — no pay chip, no history
  rows, just Paid · Remaining; (8) the PAY chip beside an individual entry
  is ENABLED ONLY AFTER THE LOCK PILL IS TAPPED (locked = greyed + inert),
  the entry's payment history shows ABOVE its total with the FULL note,
  and locked/unlocked entries render in different colours with clear
  separation; (9) the button says just "Next"; (10) every entry carries
  its COMMIT DATE (persisted as a trailing " @YYYY-MM-DD" marker, old
  notes open clean) and payments keep theirs. Tests 193/193.

- **1.6.41** — THE CARET IS ALWAYS THERE: a focus token re-focuses the
  active field on canvas open/raise, every Aa/123 toggle, Next line and
  unlock — the number field drives REAL view focus (caret blinks, IME
  still suppressed). The = key is GONE and ⌫ took ÷'s top-right place
  (÷ down a row, % wide on the first row). TEXT-MODE writing renders in
  its own blue — live in the active line, persisted on the locked lines.
  The NUMBER KEYPAD renders at the shell ROOT and COVERS THE BOTTOM NAV
  exactly like the system IME, the canvas reserving precisely the strip
  it covers. A locked line's own total sits BELOW its calculation with
  a PAY chip beside it (the sum total too), and the PAYMENT HISTORY
  shows on the canvas for every entry and the sum — notes included,
  each row showing the new amount it left. Payments are CAPPED at the
  remaining total; the delete-entry button is gone; the compact 38dp
  header carries UNDO/REDO (a snapshot before every calculator edit);
  and the canvas + keypad + modal are RTL-aware for Arabic. Tests
  181/181.


- **1.6.40** — TEXT-MODE NUMBERS NEVER CALCULATE: numbers typed on the
  system QWERTY are annotations (a quote marker rides them through the
  save — a note reads `"2" rooms 500`, the 500 is math, the quoted 2 is
  text), keypad numbers are the math, and old notes still calculate
  exactly as before; a line of only text is a pure annotation that
  rides the ledger without totalling. The TOTAL sits AFTER the last
  calculation entry on the paper itself (no different background) and
  opens THE SHARED PAYMENTS MODAL — the same one every individual line
  total opens: the original amount, every recorded payment with the NEW
  amount after it (the new-amount history), and Make payment / Copy.
  MAKE PAYMENT VISIBLY REDUCES: the total and paid lines show
  Paid · Remaining live, with quick Make-payment / Payments buttons
  after the totals; per-line payments are attributed to their line.
  Locked lines show their FULL calculation (no clamp); the ✕ remove and
  a VISIBLE clear ✕ beside the Aa/123 toggle ask through the custom
  confirmation modal; the lock is a noticeable brand pill long-press
  unlocks; the caret sits at the right place (the end) after a toggle
  or Next line, and the toggle matches the Save / Next-line height.
  SAVE KEEPS THE EDITOR OPEN and the autosave takes over after the
  first save. Tests 171/171.

- **1.6.39** — THE CANVAS CALCULATOR GOES FULL SCREEN over the whole
  editor, and the active line is ONE unified native-editable field in
  both modes — the "i type ball then click the number btn, the ball
  text disappeared" bug died with the split model (typed text carries
  over untouched; the keypad appends with an auto-space after a word,
  so "ball" + 2 0 0 → "ball 200"). The icons on the numbers are GONE
  (tag badges, clickable chips, the label popover — documented in
  `removed/`); labels are typed. The SMALL Aa / 123 / Next line / Save
  buttons live ON the canvas, on the line under the active one. The
  keypad is smaller and compact (178–224dp) and the NATIVE BACK BUTTON
  closes it — then collapses the canvas, then closes the editor.
  Long-pressing a locked line UNLOCKS it for editing; every line has a
  copy icon locked or unlocked; each line's own total long-presses into
  the same menu as the last total (make a payment of it / copy it).
  The main call keypad's container is compact with BIGGER keys
  (56–74dp tiles, 27sp digits). Tests 157/157.

- **1.6.38** — CREATE/EDIT CONTACTS FIXED (the pair-order bug: every
  created contact literally carried the phone number "mobile" and the
  email "home", every edit inserted a bogus "mobile" row — the editor
  passed (label, number) where the platform reads (number, label); the
  edit is now a TRUE replace — deleted rows really delete, changed
  numbers replace their row, the company field finally persists) · THE
  CANVAS CALCULATOR (near-full-screen paper canvas; TEXT is the default
  input at line start on the system QWERTY with native selection and
  copy/cut/paste, Aa/123 switches input, long-press the flow for a
  copy/cut/paste menu; the ⌫ FIX — a trailing operator deletes before
  the digits to its left, "200 × 100" no longer skips the ×); the % and
  ± keys + Σ advanced panel (M+ M− MR); text on RESULTS ("= total 200"
  / "= 200 total" via the result's own tag badge); NEXT LINE is a small
  ⏎ key on the pad and the committed line LOCKS (long-press copies, ✕
  deletes); AUTO-SAVE on existing entries (debounced + on close); the
  TOTAL bar taps into a MAKE-PAYMENT menu; the compact label popover
  with very small buttons; keypad digits 24sp in the same capped band;
  the footer Save/Delete are small; JUST AMOUNT / ITEMS · QTY × PRICE /
  QUICK ITEM are REMOVED (documented in removed/) and the calculator is
  THE amount input (items + Recent still add in; legacy amounts reopen
  as the first locked line).

- **1.6.37** — THE ANNOTATED CALCULATOR AS INK ON PAPER per the UX
  blueprint ("look, feel, and flow naturally like handwritten math on
  paper"): the equation is ONE inline flow — labels, numbers and operators
  share size/weight/baseline, no pills, no label-trigger icons on
  + − × ÷ = — every number carries a single tiny tag badge at the top-left
  corner of its first digit whose popover is anchored AT the number (text
  field + Before/After position toggle on the system QWERTY, styled Done —
  the old button literally rendered the missing key "ee.calcDone"); a NEXT
  LINE key on the keypad commits the expression into a STACKED LEDGER
  above (per-line ✕, tap to pull back for re-editing) finished by a
  running TOTAL bar (committed + active, so it never jumps); multi-line
  notes persist "
"-separated in the same free-text grammar. THE SUM
  REBUILT: the amount field is the BASE and the saved entry amount = base
  + every item + the calculator's ledger — the user's exact flow (type
  100, add ball 1 pc × 200 → 100 + 200 = 300) now works for every input
  mode (Items / Quick item / Recent / Calculator), with a live TOTAL row
  ("100 + 200") and the derived base (100) preserved on reopen.
- **1.6.36** — THE ANNOTATED CALCULATOR, REBUILT AS CHIPS per the updated
  spec: every number is an interactive chip with a [＋ Text] toggle before
  and after it, operators sit between the numbers (tap to cycle
  + − × ÷), the result carries its own text toggles, a custom NUMERIC
  KEYPAD is pinned at the bottom of the editor, tapping a text slot swaps
  it for a standard field on the system QWERTY keyboard, and the LIVE
  STEP-BY-STEP card shows every intermediate fold ("Step 1: 100 × 2 =
  200 Br · Step 2: 200 + 300 = 500 Br · TOTAL: 500 Br"); the chips
  serialize to the same free-text grammar, so saved notes reopen as chips
  and the round trip is lossless; the single-entry amount now SUMS
  everything (calculator + Items + Quick item + Recent reuse — the
  user's "why is it not adding" report) until the user types their own.
  THE KEYBOARD LIFT IS POSITION-AWARE (the v1.6.35 imePadding floated the
  Save bar a whole nav higher than the keyboard, squeezing the form under
  it — the footer now rests exactly on the keyboard's top edge).
  Recents: consecutive calls from ONE number collapse into one card
  whatever the direction mix (the missed-only rule), with the "(n)" badge;
  the add-contact icon beside the date is a real chip like its right-side
  neighbours; the favourites strip gets its x-padding and tight 8dp
  circles. Contact detail: tapping the number under the name opens the
  phone-number options (same sheet as the Call button; the little call
  icon still dials, long-press still copies); the balance row drops the
  "Settled up" label and centers the amount pill.

**1.6.35 (versionCode 46)** — see `react-native/docs/CHANGELOG.md` for the
feature history.

- **1.6.35** — THE ANNOTATED CALCULATOR: a Calculator / Expression-note tab
  at the FAR LEFT of the entry editor's add-mode strip — write math as a
  sentence with labels before or after every number ("ball 100 x 2 price +
  300 transport = 500"), the arithmetic is extracted and totaled LIVE, and
  the raw note round-trips on the entry (reopen = editable again); the
  AMOUNT is its own (a new entry mirrors the items total into the plain
  amount field until the user types their own — items never override it);
  the kind chips + add tabs are PINNED at the top of the editor and
  compact, so they never scroll away with the form; THE KEYBOARD NO LONGER
  COVERS MODALS (any overlay/host-sheet opening clears focus + hides the
  IME, sheets imePad above the keyboard, and Search keeps its auto-raise);
  and the toast pill no longer EATS TAPS over the Save button (the empty
  click-swallow is gone — a real "tap save, nothing happens" bug within the
  3s toast window).

**1.6.34 (versionCode 45)** — see `react-native/docs/CHANGELOG.md` for the
feature history.

- **1.6.34** — the "lighter cards" read as TRANSPARENT so they're solid
  again (opaque surface + hairline + 14dp corners, light metrics kept); the
  owe tabs open the filter axis they were always meant to have — Date
  (incl. a custom range) / Amount / Name sheets instead of call-direction
  rows; the calculator display is a real editable field (the NATIVE
  long-press copy/paste/cut menu + selection handles); the quick item
  moves into ADD ITEM as a horizontal tab strip (Just amount / Items ·
  qty × price / Quick item / Recent one-tap reuse); the PIN sheet drops
  the forgot link and the 4th dot now paints before submit (the v1.6.25
  fix only covered the lock screen); a UI-layer perf pass (the recents +
  general headline sums and slices are remember-keyed); and THE
  NO-DATA-LOSS LAYER — an auto-backup of the full store to
  Downloads/Callmony on every app close + boot safety net, with a
  one-tap restore offer on any fresh install (the storage audit was
  clean: update-installs never lost data; the killer is the
  uninstall/reinstall path, which the public backup now survives). 16 + 9
  + 5 new i18n keys ×5 languages; 96/96 tests (19 new); both iOS targets
  compile.

**1.6.33 (versionCode 44)** — see `react-native/docs/CHANGELOG.md` for the
feature history.

- **1.6.33** — the v1.6.30 feature set re-applied on the stable v1.6.32 base,
  one audited port at a time, with the SPLASH KEPT (the launch safety
  buffer): (1) **THE POST-CALL REFRESH, LAUNCH-SAFE** — a ContentObserver on
  the system call log fires while the user is still on the in-call screen
  and a debounced 1.2s incremental refresh has the ended call at the top of
  Recents before they return; unlike v1.6.30 it registers on the FIRST
  onResume (never inside the onCreate/setContent launch window) and rides a
  dedicated background HandlerThread so provider notification bursts never
  touch the main thread; (2) **THE RECENTS TABS** — picking an owe tab
  reveals the All/Missed/Incoming/Outgoing/Favorites filter row beneath it
  (both filters compose, like search), and tapping the Recents nav button
  resets the whole view to the nothing-clicked state; (3) **THE CALCULATOR
  COPIES AND PASTES** — long-press the display to copy, a PASTE chip beside
  the copy chip pastes (sanitized: operator runs collapsed, dangling
  operators trimmed, a copied phone number falls back to the first plain
  number); (4) **THE NUMBERS STRIP SHOWS THE FULL NUMBER** — the long-press
  sheet's tiles grow to the whole pretty-printed number instead of the
  196dp ellipsis; (5) **A CONTACT-DETAIL ICON sits right after the name** at
  the top of the long-press sheet and opens the detail page; (6) **THE
  LIGHTER CALL CARDS** ride the ported Recents screen (flat canvas rows,
  inset hairline, softer pills). The ledger quick item (label + price inside
  the credit/debit/income/expense kind tabs of the new entry) already
  shipped in v1.6.29 and stayed through the rollback. New
  PostCallRefreshTest locks the launch-safety contract (boot completes →
  observer armed → a provider write flows the whole refresh chain); 78/78
  tests green.
- **1.6.32** — 100% back on the v1.6.29 code base, plus the two pure-UI
  asks: the user confirmed v1.6.31 STILL closes on open ("still the same it
  is not opening, go back 100% to v1.6.29 use it as a base continew from
  there and i think it is the splash screen thing is the problem"), so the
  entire v1.6.30/31 launch-path rework is REVERTED wholesale — the splash
  pane + exit fade are back exactly as v1.6.29 shipped them, the shell
  composes only after hydrate (the splash was the low-RAM launch safety
  buffer), and the call-log ContentObserver is gone from MainActivity.
  Purity proof: the app code differs from v1.6.29 in ONLY 8 UI files (the
  focus ring + the history-button anchor, ported from v1.6.31 — neither
  touches any launch path); MainActivity / Store / CallmonyApp /
  RecentsScreen / Calculator / i18n are byte-identical to v1.6.29, the last
  version that opened on the device. The v1.6.30 feature set (full-number
  strip, detail icon, calculator paste, owe-tab filters, post-call
  auto-refresh, flat-light cards) is reverted with it and can be re-added
  one-by-one on this stable base. Data-safe: v1.6.30/31 added no persisted
  fields, and versionCode 43 installs directly over the crashed v1.6.31
  (42) with data intact.
- **1.6.31** — the "closes when I open it" hardening + the active-input ring:
  (1) **THE LAUNCH-CRASH FIX** — both store coroutine scopes ran with NO
  exception handler, so any uncaught throwable in a background coroutine at
  open (an OutOfMemoryError during the big-book JSON decode on a 2 GB device,
  a cursor Error from the call-log provider — `catch (Exception)` does not
  catch `Error`) killed the process; now a CoroutineExceptionHandler logs and
  degrades, hydrate catches `Throwable` and still publishes (a dead hydrate
  used to mean a blank app), the call-log sync path catches `Throwable`
  end-to-end, the ContentObserver's debounced refresh is fully guarded, and
  the observer registers AFTER `setContent` so the externally-triggered
  refresh can never collide with the first-frame composition + hydrate decode
  window where heap use peaks on low-RAM phones; (2) **A RING COLOUR ON
  ACTIVE INPUTS** — every input box (Field, the entry-editor hero amount, all
  three search boxes, the ledger quick item, the keypad number display) gains
  a brand-coloured 2dp ring while it holds focus, fading in/out — a pure
  observer that never requests or steals focus; (3) **THE CONTACT-DETAIL
  HISTORY BUTTON** sits at the START of the left side of the balance row with
  a fixed 8dp gap to the balance pill beside it (was centered and flush
  against its neighbour).
- **1.6.30** — no splash + the lighter recents: (1) **THE SPLASH IS GONE**
  ("if you can't make it not show the splash screen slower, just remove
  it") — the app composes the real shell from frame one; the pre-setContent
  appearance seed keeps theme + language correct on frame 1 (no flash), the
  content area stays a plain canvas until the batched hydrate hop publishes
  (no "no calls yet" flash), and the onboarding wizard is gated on hydrate
  so returning users never see it blink; (2) **THE NUMBERS STRIP SHOWS THE
  FULL NUMBER** — the long-press sheet's number tiles grow to the width of
  the whole pretty-printed number instead of ellipsizing at a fixed 196dp;
  (3) **A CONTACT-DETAIL ICON sits right after the name** at the top of the
  long-press sheet (saved contacts only) and opens the detail page; (4)
  **CALCULATOR COPY + PASTE** — long-press the display copies the value, and
  a paste chip beside the copy chip reads the clipboard, sanitizes it to a
  valid expression (ASCII `- * /` and `,` mapped, operator runs collapsed,
  non-evaluating text falls back to the first number) and lands it like a
  memory recall; (5) **THE RECENTS TWO TABS got their filter tabs** — the
  They-owe-you / You-owe-them chips no longer collide with the direction
  chips (they shared ONE state, so picking Missed silently dropped the owe
  view); an owe tab now reveals the All/Missed/Incoming/Outgoing/Favorites
  row beneath it, both compose, and tapping the Recents nav button snaps the
  whole view back to the nothing-clicked state (new `recentsResetTick`);
  (6) **A JUST-ENDED CALL REACHES THE TOP FASTER** — a debounced
  ContentObserver on the system call log refreshes Recents ~1.2 s after the
  provider writes the call, BEFORE the user returns to the app (no new
  permission — READ_CALL_LOG already held); (7) **THE CALL CARDS ARE
  LIGHTER** — the per-row card chrome (fill + border + 16dp corner) is
  replaced by flat canvas rows with an inset hairline, a 44dp avatar ring,
  lighter type (15sp SemiBold titles, 12sp meta) and a soft brand call
  disc. 76/76 tests green (new: V1630Test); both iOS targets compile.

**1.6.29 (versionCode 40)** — see `react-native/docs/CHANGELOG.md` for the
feature history.

- **1.6.29** — history icons + quick item + input feedback: (1) **THE
  HISTORY ICONS ARE REAL BUTTONS** — the calculator's history toggle is a
  labelled brand pill (icon + bold "History", solid brand while open) with
  the Σ and copy controls beside it as visible chips, and the contact-detail
  history button in the balance row is a 34dp brand-soft circular chip with
  a brand hairline; (2) **THE LEDGER QUICK ITEM moved INTO THE KIND TABS**
  — the `[Item label][Price][＋]` row now renders only on Credit/Debit
  (contact) or Income/Expense (general) tabs and books the entry as that
  kind; the outer ledger (All/Unpaid/Overdue) stays clean; (3) **EVERY
  INPUT REACTS TO THE TOUCH** — BasicTextField never consults
  LocalIndication, so text fields showed zero press feedback; the new
  `Modifier.pressVeil()` observes pointers over the input's own box
  (never consuming — caret/selection/paste/IME untouched) and paints the
  same 16% veil, applied to Field (items-ledger qty/unit/price and every
  editor), the hero amount, the quick item, all search boxes and the
  keypad display. 71/71 tests green (new: QuickItemKindTabsTest); both
  iOS targets compile.

**1.6.28 (versionCode 39)** — see `react-native/docs/CHANGELOG.md` for the
feature history.

- **1.6.28** — the no-flash boot + the numbers strip: (1) **THE OPEN FLASH
  FIXED** — the splash used to render from DEFAULT settings (theme "auto",
  language "en") until hydrate published, so a dark-theme user saw dark
  system splash → LIGHT Compose splash (the flash) → dark UI, and am/om/ar/ti
  users saw the tagline flash English-first; the platform entry points now
  seed the persisted theme + language + OS dark flag BEFORE the first frame
  (`AppStore.seedBootAppearance`, guarded so it can never clobber hydrated
  settings), and the splash→UI swap is a one-shot 220 ms fade instead of a
  hard cut; (2) **OPEN IS FASTER** — hydrate is kicked BEFORE `setContent`
  (idempotent single-shot latch), so the boot file reads overlap first-frame
  Compose init instead of starting after it, and on a fast warm boot the
  splash can be skipped entirely; (3) **THE LONG-PRESS CALL-CARD SHEET**
  carries the contact's numbers as ONE horizontally-scrolling row of tiles
  at the top — each tile has the label pill, the favourite star (set/UNSET,
  live), the copy icon and the call icon (same controls as the
  choose-a-number picker), tap calls, LONG-PRESS copies. 70/70 tests green
  (new: V1628Test, CallRowSheetStripTest); both iOS targets compile.

**1.6.27 (versionCode 38)** — see `react-native/docs/CHANGELOG.md` for the
feature history.

- **1.6.27** — the speed + picker + calculator round: (1) **BOOT IS FAST
  AGAIN** — v1.6.26's names-from-first-frame fix loaded the cached contact
  book AFTER the store and call log (the SUM of three big reads); all boot
  loads now run CONCURRENTLY (the MAX); (2) **THE KEYPAD STAYS ANCHORED** —
  the live-match list used to grow the panel past the content area, pushing
  the key grid under the always-visible nav; the list now takes only the
  space LEFT above the fixed keypad; (3) **CHOOSE-A-NUMBER PICKER** (long-
  press a recent card's call icon): every row gained a copy icon, long-press
  copy, and the FAVOURITE star (set/UNSET) directly before the call icon —
  and the favourite number now dials first EVERYWHERE (cards, keypad
  matches, speed dial, detail pickers); (4) **THE CALCULATOR** — keys can
  never overlap again (they fill the row height instead of a square
  aspect), M+/M−/MR moved into an ADVANCED panel behind a Σ toggle beside
  the history icon, the display is fully borderless and AUTOSIZES to show
  very long numbers (15-digit operands); (5) **PRESS FEEDBACK** — the veil
  is clearly visible now (16% alpha) and the pointer-based keys (dialer
  keys, calculator backspace) light up too; (6) **SEARCH KIND TABS** —
  clicking Credit/Debit/Income/Expense with no query showed NOTHING (the
  result sections only rendered in query mode); browse mode now lists the
  CONTACTS that have those entries; (7) **CONTACT DETAIL** — the history
  icon rides IN the total/settled-up row, before it; (8) **LEDGER QUICK
  ITEM** — a label + price row creates a priced entry in one tap (kind
  follows the active tab); single-item cards show the item's label as their
  title. 61 tests green (59 pure + the 2 boot harnesses); 4 new i18n keys x5 (1065/1065 parity); same
  signing key as always — installs over anything, data intact.

**1.6.26 (versionCode 37 — previous)** — see `react-native/docs/CHANGELOG.md` for the
feature history.

- **1.6.26** — the always-visible nav + data-safety round: (1) **RECENTS SHOWS
  NAMES FROM THE FIRST FRAME** — the cached call log published at boot but the
  cached CONTACT BOOK did not, so every saved contact's card flashed its raw
  phone number for the seconds the real fetch takes; the cached book now
  publishes in the same batched main hop; (2) **LONG-PRESS THE CALL ICON** on
  a recent card picks WHICH number to call when the contact has several (and
  the card dials the FAVOURITE number first everywhere); (3) **THE BOTTOM NAV
  IS ALWAYS VISIBLE** — every overlay (contact detail, search, settings,
  calculator, keypad, sheets, toasts) moved INSIDE the content area between
  the header and the nav, so the nav is present everywhere and nothing can
  render under it; (4) **THE CALCULATOR REBUILT 55/45** — keypad 55% of the
  body, display 45%, display borderless with a 40sp main line, and every key
  colourful (operators brand green, AC red, backspace amber, % blue, =
  solid ink, digits cycling a soft five-hue tint); (5) **SEARCH: the kind
  tabs now list CONTACTS too** (Credit shows exactly the people you
  credited, inside the active date window) and a **CUSTOM DATE RANGE**
  (from/to via the native calendar, open ends allowed); (6) **NO DATA LOSS
  ON REINSTALL** — Android Auto Backup rules pinned for both backup engines
  (cloud + device-transfer), Export backup now shares a REAL .json FILE
  (save it to Downloads/Drive — it survives an uninstall), and
  Restore-from-file picks that file back from anywhere on the phone;
  (7) **CONTACT DETAIL REBUILT** — the first icon row is a side-scrolling
  Call/SMS/WhatsApp/Telegram/Email strip with a FIXED More tile at the end,
  the 6x2 grid is gone, the tabs carry icons with the BANK tab in its own
  blue, and the More sheet is a GRID (quick actions + every saved social
  WITH ITS LABEL + per-number WhatsApp/Telegram + add-social + edit);
  socials get a LABEL field when created; the ledger's "+ Expense" row now
  matches its sibling buttons exactly; (8) **favourite-number star** in the
  choose-a-number picker. 62/62 tests green; APK 1.6.26 vc37, same release
  key as always (installs over anything, data intact).
- **1.6.25** — the v1.6.24 follow-up round, crash-first: (1) **THE MORE-SHEET
  CRASH FIXED** — tapping More (quick action) or the navbar three dots in a
  contact's page killed the app: the sheet wrapped its content in a
  `verticalScroll` while `BottomSheet` already scrolls, so the inner
  scrollable was measured with infinite height and Compose threw at measure
  time; the inner scroll is gone and the path is locked with 3 regression
  tests; (2) **every input shows it was clicked** — the app is bare Compose
  (no MaterialTheme), so nothing ever rendered a press indication; a new
  multiplatform bounded press veil is provided app-root through
  `LocalIndication`; (3) **the PIN's 4th dot now colors** — the submit ran in
  the same frame the 4th digit landed, so the unlock/shake recomposed before
  the dot painted; the submit now runs one beat later (160 ms); (4) **entry
  cards carry a visible pencil edit button** ("where is the icon to update
  the existing one"); (5) **Single-entries tabs** got a labeled kind-aware
  ＋ add chip and the filter strip its own padding (no more cards flush
  against the chips); (6) **attachments of lists/notes/reminders now ride on
  the collapsed entry card and open exactly like their own sections** when
  tapped; (7) **search filters BEFORE typing** — type tabs are always
  visible, plus a new kind row (Credit/Debit/Income/Expense) and date row
  (Today/7 days/30 days/Overdue); an empty query with a filter selected
  browses everything of that type; (8) **the compact/flat redesign** per the
  user's spec — Credit/Debit/Income in one fixed row, three summary cards in
  one row, 4dp/8dp spacing system, consistent 16/12/10dp radii, flat surfaces
  + subtle borders (the v1.6.24 shadows are gone), compact 48dp sheet
  headers, tighter quick-action grid and entry cards — all with the original
  palette only, every label/amount/control preserved; (9) the Recents test
  battery's notorious 5-round flakiness root-caused (a `@Before` reset of
  `state.hydrated` deadlocked the splash whenever boot finished first) —
  full suite 65/65 green for the first time. Same release key as every prior
  version — installs directly over anything, data intact.
- **1.6.24** — everything from the user's full report list is back, on the
  freeze-free foundation: the v1.6.17/18 feature work (working reminders
  with any-interval repeat + ALARM mode, live NOW clock with 12/24 h and
  post-save countdowns, a PIN that truly locks with a bottom-center keypad,
  compact no-overlap tabs and buttons, zero raw i18n keys, one-tap entry
  editing, Record payment, per-tab ＋ for single entries, attachments of
  lists/notes/reminders on any entry, settle-up removed, bottom-anchored
  host sheets, contact blocking, dominant search entry + advanced filter
  tabs, the rebuilt contact detail with More sheet / labeled social strip /
  action icons on numbers / section separation / navbar call icon, aligned
  side-by-side fields, no ugly wraps) — PLUS every freeze root-cause fix
  from v1.6.19–23 is baked in (gated boot spinner, single-writer IO
  persistence queue, single-batch state publishing, the fixed touch
  observer, single-flight contacts fetch), and the v1.6.20–23 diagnostics
  experiment (watchdog, freeze reports, diag screen/process) is REMOVED —
  it was never requested and only caused confusion. UI polish: cards,
  primary buttons, bottom sheets and the keypad now float with soft
  shadows. Same release key as every prior version — installs directly
  over anything, data intact.
- **1.6.16 rollback (versionCode 34)** — full rollback to v1.6.16 at the
  user's request: the app source tree is byte-identical to the original
  v1.6.16 release (commit `34076f2`) except ONE build line — `versionCode`
  26 → 34, because Android refuses to install an APK with a lower build
  number over an existing install (uninstalling first would delete user
  data). Data written by v1.6.17–1.6.23 is read cleanly by v1.6.16 (its
  JSON loader sets `ignoreUnknownKeys` + `coerceInputValues`, and the
  storage keys/files are unchanged), so the rollback keeps existing data.
  v1.6.17–1.6.23 remain on the Releases page and in git history.
- **1.6.16** — the six user reports: (1) **calling from Search made easy** —
  every contact hit now carries the primary number + a one-tap call button
  (no detour through the detail sheet); (2) **Get started is pinned** on the
  onboarding — the country list scrolls UNDER the always-visible button
  instead of the button living at the very end of the scroll; (3) **keypad
  opens instantly** — the live-match index now builds on a background
  dispatcher shared across opens (it used to rebuild synchronously on every
  open), per-keystroke balance scans became a one-shot map, and the Vibrator
  service is cached (a binder lookup used to run on EVERY keypress — the
  typing lag); (4) **splash matches the app theme** — the launch window +
  Android-12 system splash follow the persisted APP theme (dark users no
  longer see a white flash first); (5) **forgiving search** — cross-word
  prefixes ("abebeke" → Abebe Kebede) and fuzzy subsequences ("abk",
  "kbede") now match, with the per-contact index cached like the RN edition;
  (6) **beautiful system notifications** — the round logo as large icon,
  brand-teal accent, reminder-kind subtext, expanded BigText body, and the
  RN-parity **Done / Snooze 10 minutes quick actions** that resolve reminders
  straight from the shade (app open OR closed), plus a self-dismissing
  confirmation. The status-bar icon is the new monogram (white alpha mask).

- **1.6.15** — the fifteen user reports: (1) **keypad lag eliminated** — live
  contact matching re-normalized every phone of every contact on every
  keystroke; a precomputed index (name / T9 letters / raw·national·normalized
  digit strings) makes each keystroke plain `startsWith`/`contains` work;
  (2) **status-bar icons follow the app theme** — `enableEdgeToEdge()` picked
  the SYSTEM dark mode, so with the system dark + app light the clock/battery
  turned invisible; appearance now tracks the app canvas (and the OS dark
  flow finally feeds the app's "auto" theme); (3) **search opens the keyboard
  by itself** (auto-focused field); (4) **the native back button behaves** —
  back closes the top sheet / picker / alarm / keypad / More sheet and
  returns to Recents instead of killing the app (root + nested handlers);
  (5) **the keypad tile sits in the MIDDLE of the bottom navigation**
  (Recents · Calculator · Keypad · General · More); (6) **copy / cut / paste
  in the keypad number display** — a real native EditText with the software
  keyboard suppressed (RN `showSoftInputOnFocus` parity): long-press shows
  the full Copy · Cut · Paste · Select-all menu with selection handles;
  (7) **the day header (date · ＋ new-contact · filter chips) is STICKY**
  while the call cards scroll (RN `stickyHeaderIndices` parity);
  (8) **richer swipe actions** — left: Call · WhatsApp · SMS · Favourite,
  right: Copy number · Create contact / Info (was call + favourite only);
  (9) **data-safety hardening** — the SharedPreferences mirror key is now
  actually READ as a fallback (writes were mirrored but reads never fell
  back), writes commit synchronously in one atomic edit, and file writes are
  atomic (tmp → fsync → rename) with a rotated `.bak` + read fallback;
  (10) **no more "old logo"** — the logo decodes eagerly at process start
  (the splash/navbar can never flash the fallback tile), a second independent
  copy lives in `res/drawable-nodpi` as a fallback source, and every
  phone-in-talk fallback glyph is gone (splash, navbar, PIN screen, About);
  (11) **contact-detail ledger puts +Credit/+Debit before +Income/+Expense**
  (General keeps income-first); (12) **back-to-back missed calls from the
  same number collapse into ONE card with a "(N)" badge** (stock-dialer
  behavior); (13) **unsaved numbers show the PHONE NUMBER as the card
  title** (the carrier-cached name no longer takes the slot);
  (14) **save-button spinner fixed** (brand spinner on brand background was
  invisible — uses the button's foreground now) and About shows the live
  version; (15) **iOS actually compiles again** — the v1.6.13 alert-based
  date picker used UIKit symbols that don't exist in the Linux cross-compile
  klibs; the pickers were rewritten with the verified-binding subset
  (bottom-sheet UIDatePicker, tap-outside-to-confirm).
- **1.6.14** — the five user reports: (1) Recents finally scrolls over the
  call cards (SwipeRow consumed *vertical* drags before — now only horizontal
  swipes are claimed, vertical drags reach the list); (2) call cards re-match
  contacts the moment the contact book loads or changes (the rows memo was
  frozen on the call-log state — RN parity restored), so tapping a card opens
  the contact detail instead of the "unsaved number" sheet; (3) the bottom-nav
  General/Ledger tile actually navigates (nav tiles never called `setTab`), the
  calculator tile toggles like RN, segmented tab strips are compact; (4)
  created contacts get the **aggregate contact id** (createContact used to
  return the raw-contact id — nothing matched it afterwards), plus a
  TTL-guarded contact refresh every foreground so contacts created outside the
  app appear in search/Recents without a restart; (5) insets sweep —
  onboarding, lock screen, calculator keypad, footer-less sheets, search and
  picker lists all clear the status bar and the gesture/nav bar.
- **1.6.13** — keypad crash fix (`parseHexColor` NumberFormatException on
  every avatar), calculator precision (ASCII-operator `applyOp` bug — "2 × 2"
  returned the last operand — plus decimal-exact formatting), real amount
  input in the ledger entry editor, native Material date/time pickers for
  reminders & due dates, `ACTION_CALL`-first dialing with the `CALL_PHONE`
  runtime dialog (100% the RN ImmediateCall chain), `smsto:` messaging
  handoff, system call-log permission flow, `WRITE_CONTACTS` gate on contact
  saves/merges, registered `AlarmReceiver` + direct boot re-arm for
  reminders, re-cropped launcher icons (glyph safe in every mask), real logo
  in the header/splash/About, toasts pinned above the bottom nav (never under
  the camera cutout), bottom padding everywhere.
- **1.6.12** — instant-close crash fix (recursive `heightIn` extension), the
  new logo on every surface, first true iOS compile.
- **1.6.11** — the KMP edition: 100% replica of the RN app.
