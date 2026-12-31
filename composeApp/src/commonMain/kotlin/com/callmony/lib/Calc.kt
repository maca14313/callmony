package com.callmony.lib

import com.callmony.i18n.t
import com.callmony.model.CalcList
import com.callmony.model.EntryItem
import com.callmony.model.LedgerEntry
import com.callmony.model.ListItem
import com.callmony.model.Payment
import com.callmony.model.Repeat
import kotlin.math.abs
import kotlin.math.roundToLong

/* callmony — money math. Exact port of src/lib/calc.ts. */

/** Round to 2 decimals — used on every money computation. */
fun r2(n: Double): Double {
    val scaled = (n * 100).roundToLong() / 100.0
    return if (scaled == 0.0) 0.0 else scaled // normalize -0.0
}

fun sumPayments(pays: List<Payment>?): Double = r2(pays.orEmpty().sumOf { it.amount })

/* ---------------- Ledger ---------------- */

/** Before 1.7 the General tab saved income and expense with type and kind
 *  swapped (type "income", kind "credit"), so income counted as money out and
 *  neither showed in the totals. Entries are put right as they are read. */
fun repairEntryType(e: LedgerEntry): LedgerEntry = when (e.type) {
    "income" -> e.copy(type = "credit", kind = "income")
    "expense" -> e.copy(type = "debit", kind = "expense")
    else -> e
}

/** remaining on an entry; negative = overpaid → direction flips */
fun entryRemaining(e: LedgerEntry): Double = r2(e.amount - sumPayments(e.payments))

/** signed remaining: credit positive (they owe you), debit negative */
fun entrySignedRemaining(e: LedgerEntry): Double = r2((if (e.type == "credit") 1 else -1) * entryRemaining(e))

/** Balance for an owner (contact or 'general'). */
fun ownerBalance(entries: List<LedgerEntry>, ownerId: String): Double =
    r2(entries.filter { it.ownerId == ownerId && it.deletedAt == null }.sumOf { entrySignedRemaining(it) })

/** Pending from calculating lists that count in the owner's balance. */
fun openListsPending(lists: List<CalcList>, ownerId: String): Double =
    r2(lists.filter { it.ownerId == ownerId && it.deletedAt == null && it.postToLedger && !it.isTemplate }
        .sumOf { listTotals(it).pending })

/** Full balance incl. open lists. */
fun ownerFullBalance(entries: List<LedgerEntry>, lists: List<CalcList>, ownerId: String): Double =
    r2(ownerBalance(entries, ownerId) + openListsPending(lists, ownerId))

/** v1.6.16 — every owner's full balance in ONE pass (entries + open lists).
 *  For lists of rows that each show a balance (keypad live matches, search
 *  hits) this turns O(rows × entries) per keystroke into a single O(n + m)
 *  build + O(1) lookups — the per-row full scan was a big slice of the
 *  keypad's typing lag on real books. */
fun ownerBalances(entries: List<LedgerEntry>, lists: List<CalcList>): Map<String, Double> {
    val out = HashMap<String, Double>()
    for (e in entries) {
        if (e.deletedAt != null) continue
        val k = e.ownerId
        out[k] = r2((out[k] ?: 0.0) + entrySignedRemaining(e))
    }
    for (l in lists) {
        if (l.deletedAt != null || !l.postToLedger || l.isTemplate) continue
        val k = l.ownerId
        out[k] = r2((out[k] ?: 0.0) + listTotals(l).pending)
    }
    return out
}

data class OwnerTotals(val credit: Double, val debit: Double, val net: Double)

fun totalsForOwner(entries: List<LedgerEntry>, ownerId: String): OwnerTotals {
    val mine = entries.filter { it.ownerId == ownerId && it.deletedAt == null }
    val credit = r2(mine.filter { it.type == "credit" }.sumOf { entrySignedRemaining(it) })
    val debit = r2(mine.filter { it.type == "debit" }.sumOf { -entrySignedRemaining(it) })
    return OwnerTotals(credit, debit, r2(credit - debit))
}

data class GroupTotals(val count: Int, val net: Double, val remaining: Double, val paid: Double)

fun groupTotals(entries: List<LedgerEntry>, groupId: String): GroupTotals {
    val members = entries.filter { it.groupId == groupId && it.deletedAt == null }
    val net = r2(members.sumOf { (if (it.type == "credit") 1 else -1) * it.amount })
    val remaining = r2(members.sumOf { entrySignedRemaining(it) })
    val paid = r2(members.sumOf { sumPayments(it.payments) })
    return GroupTotals(members.size, net, remaining, paid)
}

/** Σ line totals of an entry's item lines (qty × unit price). */
fun itemsTotal(items: List<EntryItem>?): Double =
    r2(items.orEmpty().sumOf { it.qty * it.price })

/** Σ quantities — "8 items" when the lines are 3 + 4 + 1. */
fun itemsCount(items: List<EntryItem>?): Double = items.orEmpty().sumOf { it.qty }

/* ---------------- Calculating lists ---------------- */

/** line total = qty × price − row discount + row tax */
fun lineTotal(i: ListItem): Double {
    val base = r2(i.qty * i.unitPrice)
    var t = base
    i.discount?.let { d ->
        t = r2(t - (if (d.type == "pct") r2(base * d.value / 100) else d.value))
    }
    i.taxPct?.let { pct -> t = r2(t + r2(t * pct / 100)) }
    return maxOf(t, 0.0)
}

fun itemPaid(i: ListItem): Double = sumPayments(i.payments)

fun itemRemaining(i: ListItem): Double = r2(lineTotal(i) - itemPaid(i))

data class ListTotals(
    val subtotal: Double,
    val listDiscount: Double,
    val listTax: Double,
    val extra: Double,
    val grand: Double,
    val paid: Double,
    val pending: Double,
    val count: Int,
    val paidCount: Int,
)

fun listTotals(l: CalcList): ListTotals {
    val subtotal = r2(l.items.sumOf { lineTotal(it) })
    var listDiscount = 0.0
    l.discount?.let { d ->
        listDiscount = if (d.type == "pct") r2(subtotal * d.value / 100) else d.value
    }
    val afterDiscount = r2(subtotal - listDiscount)
    val listTax = l.taxPct?.let { r2(afterDiscount * it / 100) } ?: 0.0
    val extra = l.extraCharge ?: 0.0
    val grand = r2(afterDiscount + listTax + extra)
    val paid = r2(l.items.sumOf { itemPaid(it) })
    val pending = r2(grand - paid)
    val count = l.items.size
    val paidCount = l.items.count { it.checked || (itemRemaining(it) <= 0.005 && lineTotal(it) > 0) }
    return ListTotals(subtotal, listDiscount, listTax, extra, grand, paid, pending, count, paidCount)
}

/** group rows with same name+unit for display (raw rows stay intact) */
fun groupItems(items: List<ListItem>): List<List<ListItem>> {
    val map = LinkedHashMap<String, MutableList<ListItem>>()
    for (i in items) {
        val key = "${i.name.trim().lowercase()}|${(i.unit ?: "").trim().lowercase()}"
        map.getOrPut(key) { mutableListOf() }.add(i)
    }
    return map.values.toList()
}

/* ---------------- Reminder recurrence ---------------- */

private fun sameDay(a: KmpDate, b: KmpDate): Boolean =
    a.year == b.year && a.month0 == b.month0 && a.day == b.day

/* KmpDate auto-normalizes out-of-range fields (month 13 → Jan next year,
   day 0 → last day of previous month), so "day 0 of next month" gives the
   number of days in a month, exactly like new Date(y, m+1, 0) in JS. */
private fun daysInMonth(year: Int, month0: Int): Int =
    KmpDate(year, month0 + 1, 0).day

/** Next occurrence strictly after `from` for a repeating reminder.
 *  v1.6.18: understands custom intervals ("custom:<n><unit>", unit ∈
 *  m minutes | h hours | d days | w weeks | mo months) on top of the
 *  five fixed repeats — "a repeat reminder that works in ANY interval". */
fun nextOccurrence(dueAt: Long, repeat: Repeat, from: Long = now()): Long {
    if (repeat == "none") return dueAt
    val custom = parseCustomRepeat(repeat)
    if (custom != null && (custom.second == "m" || custom.second == "h")) {
        // sub-day intervals are pure epoch arithmetic
        val stepMs = if (custom.second == "m") custom.first * 60_000L else custom.first * 3_600_000L
        var t = dueAt
        if (t <= from) t += ((from - t) / stepMs + 1) * stepMs
        return t
    }
    var next = dateOf(dueAt)
    val f = dateOf(from)
    var guard = 0
    while (next.time() <= from && guard < 20_000) {
        guard++
        next = when {
            repeat == "daily" -> next.addDays(1)
            repeat == "weekly" -> next.addDays(7)
            repeat == "monthly" -> {
                val day = next.day
                val firstOfNext = KmpDate(next.year, next.month0 + 1, 1)
                val dim = KmpDate(firstOfNext.year, firstOfNext.month0 + 1, 0).day
                KmpDate(firstOfNext.year, firstOfNext.month0, minOf(day, dim), next.hour, next.minute, next.second)
            }
            repeat == "yearly" -> {
                val day = next.day
                val month = next.month0
                val n = KmpDate(next.year + 1, month, 1)
                val dim = KmpDate(n.year, n.month0 + 1, 0).day
                KmpDate(n.year, n.month0, minOf(day, dim), next.hour, next.minute, next.second)
            }
            custom != null -> when (custom.second) {
                // every N days / N weeks
                "d" -> next.addDays(custom.first)
                "w" -> next.addDays(custom.first * 7)
                // every N months (day clamped, like the fixed monthly branch)
                else -> {
                    val total = next.month0 + custom.first
                    val y = next.year + total / 12
                    val m = total % 12
                    val dim = daysInMonth(y, m)
                    KmpDate(y, m, minOf(next.day, dim), next.hour, next.minute, next.second)
                }
            }
            else -> return next.time()
        }
    }
    if (repeat == "daily" && sameDay(next, f) && next.time() <= from) {
        next = next.addDays(1)
    }
    return next.time()
}

/** v1.6.18 — parse "custom:<n><unit>" (m|h|d|w|mo). Null when not custom
 *  or malformed. n must be a positive integer. */
fun parseCustomRepeat(repeat: String): Pair<Int, String>? {
    if (!repeat.startsWith("custom:")) return null
    val body = repeat.removePrefix("custom:")
    val unit: String = when {
        body.endsWith("mo") -> "mo"
        body.length >= 2 && (body.endsWith("m") || body.endsWith("h") || body.endsWith("d") || body.endsWith("w")) ->
            body.takeLast(1)
        else -> return null
    }
    val digits = body.dropLast(if (unit == "mo") 2 else 1)
    val n = digits.toIntOrNull() ?: return null
    if (n <= 0) return null
    return n to unit
}

/** v1.6.18 — human label for any repeat value, used on reminder cards and
 *  the editor summary ("Every 2 weeks", "Every 90 minutes"). */
fun repeatLabelOf(repeat: String): String {
    return when (repeat) {
        "none" -> ""
        "daily" -> t("rm.repeatDaily")
        "weekly" -> t("rm.repeatWeekly")
        "monthly" -> t("rm.repeatMonthly")
        "yearly" -> t("rm.repeatYearly")
        else -> {
            val c = parseCustomRepeat(repeat) ?: return ""
            val unit = when (c.second) {
                "m" -> if (c.first == 1) t("rm.unitMinute") else t("rm.unitMinutes")
                "h" -> if (c.first == 1) t("rm.unitHour") else t("rm.unitHours")
                "d" -> if (c.first == 1) t("rm.unitDay") else t("rm.unitDays")
                "w" -> if (c.first == 1) t("rm.unitWeek") else t("rm.unitWeeks")
                else -> if (c.first == 1) t("rm.unitMonth") else t("rm.unitMonths")
            }
            "${t("rm.everyN")} ${c.first} $unit"
        }
    }
}

/** Due status for display */
fun dueStatus(dueAt: Long, done: Boolean = false): String {
    if (done) return "upcoming"
    val nowD = dateOf(now())
    val d = dateOf(dueAt)
    if (d.time() <= nowD.time()) return "overdue"
    if (sameDay(d, nowD)) return "today"
    return "upcoming"
}

/* ---------------- Annotated expressions (v1.6.35) ---------------- */

/** v1.6.35 — what parseExprNote found in a free-form annotated
 *  calculation. `expr` is the canonical extraction ("100 × 2 + 300"),
 *  `value` the live total. Pure + deterministic: same text, same result,
 *  harness-testable with zero Compose. */
data class ExprNoteResult(
    val terms: Int,      // how many numbers participate
    val expr: String,    // canonical extraction; "" when nothing found
    val value: Double?,  // the live total; null when nothing computable
) {
    val ok: Boolean get() = value != null && terms > 0 && value.isFinite()
}

/** v1.6.35 — the EXPRESSION-NOTE parser (the "annotated calculator"):
 *  the user writes math in plain sentences, labels before or after every
 *  number — "ball 100 x 2 price + 300 transport = total 500" — and this
 *  picks out just the arithmetic, live, while they type.
 *
 *  Rules (forgiving by design, deterministic, pure):
 *   - everything after the first '=' is the user's own written result and
 *     is NEVER parsed (so "= total 500" cannot double the total)
 *   - Arabic-Indic (٠-٩) and Eastern (۰-۹) digits are normalized to Latin
 *     first, so Arabic-keyboard users type numbers natively
 *   - GLUED operators split only BETWEEN digits ("2x2", "100+300", "10/2",
 *     "100−50"); lookarounds keep the digits, so chains like "5-3-1" work
 *     and words like "taxi" or "no-cost" never match
 *   - a standalone token of + − - × x X * ÷ / is an operator only when it
 *     sits BETWEEN two numbers; anything else is label text, skipped
 *   - any other token that parses as a number participates — comma counts
 *     as the decimal separator, exactly like every amount field in the app
 *   - two numbers with no operator between them fold as an implicit "+"
 *     (the extracted expression SHOWS it — nothing is ever a surprise)
 *   - precedence: × ÷ bind tighter than + −, folded left to right
 *   - dangling operators while typing ("100 +") are simply ignored — the
 *     total is always the best complete parse of what's there
 *   - ÷ by 0 drops the operator instead of exploding (100 ÷ 0 → 100 + 0) */
fun parseExprNote(raw: String): ExprNoteResult {
    if (raw.isBlank()) return ExprNoteResult(0, "", null)

    // 1 — the user's own stated total (after the first '=') is not math
    val body = raw.substringBefore('=')

    // 2 — Arabic-Indic / Eastern digits → Latin (AR keyboards)
    val latin = StringBuilder(body.length)
    for (ch in body) {
        val c = ch.code
        latin.append(
            when (c) {
                in 0x0660..0x0669 -> ('0' + (c - 0x0660))
                in 0x06F0..0x06F9 -> ('0' + (c - 0x06F0))
                else -> ch
            }
        )
    }

    // 3 — split glued operators, but only between digits (lookarounds
    //     keep the digits so "5-3-1" becomes "5 - 3 - 1", not "5 - 3-1")
    val spaced = latin.toString()
        .replace(Regex("(?<=\\d)\\s*[xX×*]\\s*(?=\\d)"), " × ")
        .replace(Regex("(?<=\\d)\\s*[÷/]\\s*(?=\\d)"), " ÷ ")
        .replace(Regex("(?<=\\d)\\s*[-−]\\s*(?=\\d)"), " - ")
        .replace(Regex("(?<=\\d)\\s*\\+\\s*(?=\\d)"), " + ")

    // 4 — tokenize: numbers and standalone operators participate, every
    //     other token is a label and is skipped
    val seq = ArrayList<Any>(16)
    for (tok in spaced.split(Regex("\\s+"))) {
        if (tok.isEmpty()) continue
        when (tok) {
            "+" -> seq.add('+')
            "-", "−" -> seq.add('-')
            "×", "*", "x", "X" -> seq.add('×')
            "÷", "/" -> seq.add('÷')
            else -> {
                val n = plainNumber(tok).toDoubleOrNull()
                if (n != null && n.isFinite()) seq.add(n)
            }
        }
    }

    // 5 — an operator only counts BETWEEN two numbers (a dangling "+" —
    //     mid-typing — or a leading one is just text)
    val cleaned = ArrayList<Any>(seq.size)
    for (i in seq.indices) {
        val el = seq[i]
        if (el is Double) { cleaned.add(el); continue }
        val prevOk = i > 0 && seq[i - 1] is Double
        val nextOk = i + 1 < seq.size && seq[i + 1] is Double
        if (prevOk && nextOk) cleaned.add(el)
    }
    if (cleaned.isEmpty()) return ExprNoteResult(0, "", null)

    // 6 — fold × ÷ first (left to right); ÷0 drops the op, never explodes
    val folded = ArrayList<Any>(cleaned.size)
    var i = 0
    while (i < cleaned.size) {
        val el = cleaned[i]
        if (el is Char && (el == '×' || el == '÷') &&
            folded.isNotEmpty() && folded.last() is Double &&
            i + 1 < cleaned.size && cleaned[i + 1] is Double
        ) {
            val a = folded.removeAt(folded.size - 1) as Double
            val b = cleaned[i + 1] as Double
            if (el == '÷' && b == 0.0) {
                folded.add(a); folded.add(b) // ÷0 → the op is dropped
            } else {
                folded.add(r2(if (el == '×') a * b else a / b))
            }
            i += 2
        } else { folded.add(el); i += 1 }
    }

    // 7 — fold + − left to right; adjacent numbers fold as an implicit +
    var acc: Double? = null
    var op: Char? = null
    for (el in folded) {
        if (el is Double) {
            val cur = acc
            acc = when {
                cur == null -> el
                op == '-' -> r2(cur - el)
                else -> r2(cur + el) // '+' or implicit + between numbers
            }
            op = null
        } else if (el is Char && acc != null) {
            op = el
        }
    }

    // 8 — the display extraction keeps the user's own terms and glyphs
    //     ("100 × 2 + 300"), synthesizing the "+" of an implicit fold;
    //     terms are counted from the VALIDATED sequence, so "100 × 2" is
    //     still two user terms even though the fold collapsed them
    val terms = cleaned.count { it is Double }
    val parts = ArrayList<String>(cleaned.size)
    var prevNum = false
    for (el in cleaned) {
        when (el) {
            is Double -> {
                if (prevNum) parts.add("+")
                parts.add(fmtTerm(el))
                prevNum = true
            }
            else -> {
                parts.add(if (el == '-') "−" else el.toString())
                prevNum = false
            }
        }
    }

    val total = acc
    return ExprNoteResult(terms, parts.joinToString(" "), total)
}

/** Term formatter for the extracted expression — whole numbers without a
 *  trailing ".0" ("100", not "100.0"), decimals as typed. */
private fun fmtTerm(d: Double): String =
    if (d == d.toLong().toDouble() && abs(d) < 1e15) d.toLong().toString() else d.toString()

/* ---------------- Annotated calculator v2 (v1.6.36) ---------------- */

/** v1.6.36 — ONE annotated number of the interlocking chip row, exactly as
 *  the user's updated spec draws it: a label slot BEFORE the number, the
 *  editable number itself, a label slot AFTER it, and the operator that
 *  follows this number (null on the chain's last number).
 *  v1.6.38 — pct: this number was typed with the % key ("10%").
 *  v1.6.49 — lineBreak: the ENTER key landed a newline BETWEEN the previous
 *  number and THIS one inside the same individual calculation (report #5:
 *  "when it got locked, the line disappeared, it just one line why") — the
 *  flag rides the saved grammar as the ⏎ marker and displayCalcNote turns
 *  it back into the visual line break the user typed. */
data class CalcToken(
    val before: String = "",  // "ball"
    val number: String,       // "100" (editable text; comma normalized to dot)
    val after: String = "",   // "price in birr"
    val op: String? = null,   // "+", "-", "×", "÷" — the op AFTER this number
    val pct: Boolean = false, // v1.6.38 — "10%": % of the running total (±) or /100 (×÷)
    val lineBreak: Boolean = false, // v1.6.49 — a ⏎ sat before this number in the saved text
)

/** v1.6.36 — the whole annotated calculation as structured data: the number
 *  chain + the label slots around the RESULT chip. This is the editor's
 *  source of truth; it serializes back to the SAME free-text grammar the
 *  v1.6.35 parser already speaks, so old notes open as chips and new chips
 *  stay plain readable text on the saved entry.
 *  v1.6.40 — text: a line with NO calculable numbers is a pure annotation
 *  (every number on it was written in TEXT mode, or none at all); its raw
 *  text rides here so it round-trips through the ledger untouched.
 *  v1.6.42 — date: the day the line was COMMITTED ("it should show the date
 *  for each entry"), riding a trailing " @YYYY-MM-DD" marker through the
 *  save; old notes without one open with date="" and simply show nothing.
 *  v1.6.49 — currency: the line's OWN display currency (report #1: "the
 *  ability to change the individual currency by clicking the currency
 *  that is there bisede the total"), riding a trailing " ~USD" marker; null
 *  = the entry's sum currency / the live setting. */
data class CalcNote(
    val tokens: List<CalcToken> = emptyList(),
    val resultBefore: String = "",  // label before the total ("total")
    val resultAfter: String = "",   // label after the total ("birr")
    val text: String = "",          // v1.6.40 — pure-annotation line (no math)
    val date: String = "",          // v1.6.42 — commit date (YYYY-MM-DD)
    val currency: String? = null,   // v1.6.49 — the line's own display currency
)

/** v1.6.49 — THE INTRA-LINE BREAK MARKER (report #5: "when i click the inter
 *  btn in the number keypad and go to the next line in the individual, then
 *  when it got locked, the line disappeared, it just one line why"): the
 *  enter key is a newline INSIDE one individual calculation, and the commit
 *  must keep it — but the SAVED ledger grammar is one calculation per '\n',
 *  so a raw newline in a line's text would split it in two on reload. The
 *  break therefore rides the save as this single marker character (⏎,
 *  U+23CE — nothing a QWERTY or the keypad can type), is treated as plain
 *  WHITESPACE by every grammar rule, and displayCalcNote turns it back into
 *  the visual line break. Old rows never contain it. */
const val CALC_BREAK: Char = '\u23CE'

/** v1.6.49 — the grammar's whitespace: real whitespace PLUS the intra-line
 *  break marker (it separates tokens exactly like a space does). */
fun isCalcWs(c: Char): Boolean = c.isWhitespace() || c == CALC_BREAK

/** v1.6.49 — the editor funnel's newline fold: real newlines in the active
 *  line's text become the save-safe marker (1:1, index-aligned — the QWERTY
 *  marks stay valid through it). */
fun calcBreakFold(s: String): String =
    if (s.contains('\n')) s.replace('\n', CALC_BREAK) else s

/** v1.6.36 — one live intermediate result for the step-by-step card
 *  ("100 × 2" → 200, then "200 + 300" → 500). */
data class CalcStep(val expr: String, val value: Double)

internal fun latinizeDigits(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) {
        val c = ch.code
        sb.append(
            when (c) {
                in 0x0660..0x0669 -> ('0' + (c - 0x0660))
                in 0x06F0..0x06F9 -> ('0' + (c - 0x06F0))
                else -> ch
            }
        )
    }
    return sb.toString()
}

/** v1.6.36 — parse a free-text annotated note (v1.6.35 grammar) into the
 *  structured chip model. Labels before/after every number stick to their
 *  number; glued operators split between digits; everything after the
 *  first '=' is the result zone — its words become the result labels
 *  around the written total (never part of the math). Deterministic and
 *  pure: the same text always yields the same chips.
 *  v1.6.40 — QUOTED numbers are TEXT, never math ("\"200\""): numbers
 *  written while the calculator was in TEXT mode are annotations — the
 *  marker persists through the save, so a reopened note keeps the split
 *  between what calculates and what is just words. A line whose every
 *  number is quoted (or that has none) is a PURE ANNOTATION — its text
 *  rides CalcNote.text and never enters any total.
 *  v1.6.49 — the ⏎ marker separates tokens exactly like a space (it IS the
 *  enter key's newline, save-safe) and STAMPS the token after it with
 *  lineBreak so the display can put the visual break back; a trailing
 *  " ~USD" marker rides CalcNote.currency (the line's own display money). */
fun parseCalcNote(raw: String): CalcNote {
    if (raw.isBlank()) return CalcNote()

    // v1.6.49 — strip a trailing " ~USD" per-line currency marker FIRST
    // (it is bookkeeping, never part of the calculation or its labels)
    val curMarker = Regex("\\s*~\\s*([A-Za-z]{3})\\s*$")
    val currency = curMarker.find(raw)?.groupValues?.get(1)?.uppercase()
    val rawNoCur = if (currency != null) raw.replace(curMarker, "") else raw

    // v1.6.42 — strip a trailing " @YYYY-MM-DD" commit-date marker first:
    // it is bookkeeping, never part of the calculation or its labels
    val dateMarker = Regex("\\s*@\\s*(\\d{4}-\\d{2}-\\d{2})\\s*$")
    val date = dateMarker.find(rawNoCur)?.groupValues?.get(1) ?: ""
    val rawBody = if (date.isNotEmpty()) rawNoCur.replace(dateMarker, "") else rawNoCur

    val body = rawBody.substringBefore('=')
    val tail = if (rawBody.contains('=')) rawBody.substringAfter('=').trim() else ""

    // split glued operators between digits ("2x2", "100+300") after
    // normalizing Arabic-Indic / Eastern digits — same rules as parseExprNote
    val spaced = latinizeDigits(body)
        .replace(Regex("(?<=\\d)\\s*[xX×*]\\s*(?=\\d)"), " × ")
        .replace(Regex("(?<=\\d)\\s*[÷/]\\s*(?=\\d)"), " ÷ ")
        .replace(Regex("(?<=\\d)\\s*[-−]\\s*(?=\\d)"), " - ")
        .replace(Regex("(?<=\\d)\\s*\\+\\s*(?=\\d)"), " + ")

    // v1.6.49 — the token walk keeps the ⏎ markers alive through the parse:
    // every separator run that CONTAINS one stamps the token after it with
    // lineBreak, so serialize/display can put the user's enter-key break
    // back where it was typed (report #5 — the locked line kept "just one
    // line" because the old fold melted newlines into plain spaces)
    val toksWithBreaks = mutableListOf<Pair<String, Boolean>>()
    run {
        var sepHadBreak = false
        var idx = 0
        for (m in Regex("[\\s\\u23CE]+").findAll(spaced)) {
            val t = spaced.substring(idx, m.range.first)
            if (t.isNotEmpty()) toksWithBreaks.add(t to sepHadBreak)
            sepHadBreak = CALC_BREAK in m.value
            idx = m.range.last + 1
        }
        val tailTok = spaced.substring(idx)
        if (tailTok.isNotEmpty()) toksWithBreaks.add(tailTok to sepHadBreak)
    }

    val tokens = mutableListOf<CalcToken>()
    var before = mutableListOf<String>()  // words waiting for their number
    var after = mutableListOf<String>()   // words collected after a number
    var curNum: String? = null            // the number being annotated
    var curOp: String? = null             // op already set for it
    var curPct = false                    // v1.6.38 — the number carries %
    var curBrk = false                    // v1.6.49 — a ⏎ sat before this number

    fun flush() {
        val n = curNum ?: return
        tokens.add(
            CalcToken(
                before = before.joinToString(" "),
                number = n,
                after = after.joinToString(" "),
                op = curOp,
                pct = curPct,
                lineBreak = curBrk,
            )
        )
        before = mutableListOf()
        after = mutableListOf()
        curNum = null
        curOp = null
        curPct = false
        curBrk = false
    }

    for ((tok, brk) in toksWithBreaks) {
        if (tok.isEmpty()) continue
        // v1.6.49 — labels carry their break INLINE ("label⏎label2" keeps
        // the marker inside the joined label string); numbers carry the
        // lineBreak FLAG; a break that arrives ON an operator rides the
        // NEXT number (the op itself belongs to the previous token)
        val markedTok = if (brk) "$CALC_BREAK$tok" else tok
        when (tok) {
            "+", "-", "−", "×", "*", "x", "X", "÷", "/" -> {
                val op = when (tok) {
                    "+", "-" -> tok
                    "−" -> "-"
                    "×", "*", "x", "X" -> "×"
                    else -> "÷"
                }
                if (curNum != null) {
                    // an operator BETWEEN two numbers terminates the token
                    curOp = op
                    flush()
                }
                if (brk) curBrk = true
                // a dangling/leading operator is ignored (old rule)
            }
            // v1.6.38 — a standalone "%" glues onto the number before it
            // ("10 %" == "10%"), same as the glued form below
            "%" -> if (curNum != null && curOp == null) curPct = true
            else -> {
                // v1.6.40 — a QUOTED number is TEXT, never math: numbers
                // written in TEXT mode carry the marker through the save
                val quoted = tok.length >= 2 && tok.startsWith("\"") && tok.endsWith("\"")
                if (quoted) {
                    if (curNum != null) after.add(markedTok) else before.add(markedTok)
                } else {
                // v1.6.38 — "10%" (glued): strip ONE trailing % and parse
                // the rest as the number; the marker rides the token
                val isPct = tok.endsWith("%")
                val body = if (isPct) tok.dropLast(1) else tok
                val n = plainNumber(latinizeDigits(body)).toDoubleOrNull()
                if (n != null && n.isFinite()) {
                    if (curNum != null) {
                        // adjacent numbers: the fold shows an explicit "+"
                        curOp = "+"
                        flush()
                    }
                    if (brk) curBrk = true
                    curNum = plainNumber(latinizeDigits(body))
                    curPct = isPct
                } else if (curNum != null) {
                    after.add(markedTok)
                } else {
                    before.add(markedTok)
                }
                }
            }
        }
    }
    flush()

    // v1.6.40 — a line with NO calculable number is a PURE ANNOTATION: the
    // body text rides CalcNote.text (quotes and all) so the ledger keeps
    // the line without ever totalling it. v1.6.49 — its ⏎ markers ride
    // along (displayCalcNote turns them back into the visual breaks) and
    // so does the line's own currency.
    if (tokens.isEmpty()) return CalcNote(text = body.trim(), date = date, currency = currency)

    // the result zone: "= total 500 birr" → before="total", after="birr".
    // No number in the tail → all the words become the trailing label.
    // v1.6.49 — breaks never render inside the result labels (they fold
    // to one space there).
    var resBefore = ""
    var resAfter = ""
    if (tail.isNotEmpty()) {
        val words = tail.replace(CALC_BREAK, ' ').split(Regex("\\s+")).filter { it.isNotEmpty() }
        var seenNumber = false
        val pre = mutableListOf<String>()
        val post = mutableListOf<String>()
        for (w in words) {
            val n = plainNumber(latinizeDigits(w)).toDoubleOrNull()
            if (!seenNumber && n != null && n.isFinite()) seenNumber = true
            else if (!seenNumber) pre.add(w) else post.add(w)
        }
        resBefore = pre.joinToString(" ")
        resAfter = post.joinToString(" ")
    }

    return CalcNote(tokens, resBefore, resAfter, date = date, currency = currency)
}

/** v1.6.36 — chips → the free-text grammar. Byte-stable round-trip for
 *  anything the chip editor can produce ("ball 100 × 2 price + 300
 *  transport = total 500 birr"); the result zone is only written when the
 *  user annotated the total (labels exist), never by default.
 *  v1.6.40 — a PURE ANNOTATION line serializes to its own text.
 *  v1.6.42 — a dated line re-appends its " @YYYY-MM-DD" commit marker.
 *  v1.6.49 — a line with its OWN currency re-appends its " ~USD" marker
 *  after the date. */
fun serializeCalcNote(n: CalcNote): String {
    var s = serializeCalcNoteBody(n)
    if (n.date.isNotEmpty()) s += " @${n.date}"
    if (!n.currency.isNullOrEmpty()) s += " ~${n.currency}"
    return s
}

/** v1.6.42 — the line as the USER sees and edits it: the same free-text
 *  serialization WITHOUT the trailing commit-date/currency markers, with
 *  the ⏎ markers turned back into the VISUAL line breaks the enter key
 *  typed (v1.6.49 — the field, the copy button and the locked-line text
 *  all render this, so a committed multi-line calculation stays
 *  multi-line instead of collapsing to "just one line"). */
fun displayCalcNote(n: CalcNote): String =
    serializeCalcNoteBody(n).replace(CALC_BREAK, '\n')

private fun serializeCalcNoteBody(n: CalcNote): String {
    if (n.tokens.isEmpty()) return n.text.trim()
    val sb = StringBuilder()
    n.tokens.forEachIndexed { i, tk ->
        // v1.6.49 — a token whose ⏎ flag is set writes the marker as its
        // separator (the enter key's break), not the plain space
        if (i > 0) sb.append(if (tk.lineBreak) CALC_BREAK else ' ')
        if (tk.before.isNotBlank()) sb.append(tk.before.trim()).append(' ')
        sb.append(tk.number)
        if (tk.pct) sb.append('%')
        if (tk.after.isNotBlank()) sb.append(' ').append(tk.after.trim())
        tk.op?.let { sb.append(' ').append(it) }
    }
    if (n.tokens.isNotEmpty() && (n.resultBefore.isNotBlank() || n.resultAfter.isNotBlank())) {
        val total = evalCalcTokens(n.tokens) ?: 0.0
        sb.append(" = ")
        if (n.resultBefore.isNotBlank()) sb.append(n.resultBefore.trim()).append(' ')
        sb.append(fmtTerm(total))
        if (n.resultAfter.isNotBlank()) sb.append(' ').append(n.resultAfter.trim())
    }
    return sb.toString().trim()
}

/** v1.6.45 — WHICH characters of a SAVED/RESTORED line were written in
 *  TEXT mode (report #3: "in the individual entrys the colour separation
 *  for what is written in both mode should be always there wether it is
 *  saved or edited"): a whitespace token is text-mode content when it is
 *  QUOTED (the persisted marker of a number typed on the QWERTY — those
 *  never calculate) OR contains a LETTER — letters can ONLY come from the
 *  text keyboard, the numeric keypad has none. Pure and shared by BOTH
 *  renderers — the locked line's coloured text (saved) and the QWERTY mark
 *  set rebuilt when a line is unlocked back into the active field (edited)
 *  — so the blue/ink separation is identical live, saved and re-edited. */
fun textModeRanges(raw: String): Set<Int> {
    if (raw.isBlank()) return emptySet()
    val out = mutableSetOf<Int>()
    var i = 0
    val n = raw.length
    while (i < n) {
        // v1.6.49 — the ⏎ break marker is whitespace to this walk too
        if (isCalcWs(raw[i])) { i++; continue }
        var j = i
        while (j < n && !isCalcWs(raw[j])) j++
        val tok = raw.substring(i, j)
        val quoted = tok.length >= 2 && tok.startsWith("\"") && tok.endsWith("\"")
        val hasLetter = tok.any { it.isLetter() }
        if (quoted || hasLetter) for (k in i until j) out.add(k)
        i = j
    }
    return out
}

/** v1.6.40 — QUOTE the numbers that were written in TEXT mode, so the
 *  parser treats them as annotations instead of math (the user's report:
 *  "if it is in text mode it shouldn't calculate the number that was
 *  written when it was in text mode"). `qwerty` holds the indices in
 *  `raw` of every character typed on the system keyboard; a whitespace
 *  token that parses as a number (the grammar's own rule: optional
 *  trailing %, comma decimal) and carries ANY text-keyboard character
 *  gets wrapped in double quotes — the marker the parser understands and
 *  the save persists. Keypad-written numbers pass through untouched, and
 *  already-quoted tokens are left alone (the marker is self-preserving
 *  through unlock / edit / recommit). Pure, so the harness pins it. */
fun quoteTextNumbers(raw: String, qwerty: Set<Int>): String {
    if (qwerty.isEmpty() || raw.isBlank()) return raw
    val sb = StringBuilder(raw.length + 8)
    var i = 0
    val n = raw.length
    while (i < n) {
        if (isCalcWs(raw[i])) { sb.append(raw[i]); i++; continue }
        var j = i
        while (j < n && !isCalcWs(raw[j])) j++
        val tok = raw.substring(i, j)
        val looksNumber = tok.let {
            val b = if (it.endsWith("%")) it.dropLast(1) else it
            plainNumber(b).toDoubleOrNull() != null
        }
        val fromQwerty = (i until j).any { it in qwerty }
        val alreadyQuoted = tok.length >= 2 && tok.startsWith("\"") && tok.endsWith("\"")
        if (looksNumber && fromQwerty && !alreadyQuoted) {
            sb.append('"').append(tok).append('"')
        } else sb.append(tok)
        i = j
    }
    return sb.toString()
}

/** v1.6.48 — THE MODE-SPLIT PRE-PARSE (report #4: "i wrote the 555555555
 *  in the number mode, and i wrote the dsssssss in text mode, so it
 *  should calculate the 555555555 even if there is no space between them,
 *  what will be considered is in what mode it was"): inside ONE
 *  whitespace token, characters typed on DIFFERENT keyboards are
 *  DIFFERENT things — the token is SPLIT at every text-keyboard /
 *  number-keyboard boundary, so the keypad-written number becomes its own
 *  token and calculates even when the user glued QWERTY letters straight
 *  onto it ("555555555dsssssss" → "555555555 dsssssss" → the number
 *  rides the ledger, the word rides its label slot). A text-keyboard run
 *  that parses as a number is QUOTED (the v1.6.40 marker — numbers
 *  written in TEXT mode never calculate), single-mode tokens keep
 *  quoteTextNumbers' own rule, and already-quoted tokens pass untouched.
 *  The split lands ONLY in the parse funnel — the field keeps rendering
 *  exactly what was typed — and it is round-trip stable: the split form
 *  is plain free-text grammar, so a reloaded line re-parses to the same
 *  tokens with the same text-mode ranges. Pure + index-aligned (a 1:1
 *  '\n'→' ' fold upstream of it keeps the qwerty indices valid). */
fun applyModeSplit(raw: String, qwerty: Set<Int>): String {
    if (raw.isBlank()) return raw
    val sb = StringBuilder(raw.length + 8)
    var i = 0
    val n = raw.length
    while (i < n) {
        if (isCalcWs(raw[i])) { sb.append(raw[i]); i++; continue }
        var j = i
        while (j < n && !isCalcWs(raw[j])) j++
        val tok = raw.substring(i, j)
        val alreadyQuoted = tok.length >= 2 && tok.startsWith("\"") && tok.endsWith("\"")
        val anyQwerty = (i until j).any { it in qwerty }
        val anyKeypad = (i until j).any { it !in qwerty }
        if (anyQwerty && anyKeypad && !alreadyQuoted) {
            // MIXED token: walk runs of consecutive same-keyboard chars,
            // separating each with one space; a QWERTY run that parses as
            // a number is quoted on its way out
            var k = i
            var first = true
            while (k < j) {
                val q = k in qwerty
                var m = k
                while (m < j && ((m in qwerty) == q)) m++
                val sub = raw.substring(k, m)
                if (!first) sb.append(' ')
                first = false
                val subIsNumber = sub.let {
                    val b = if (it.endsWith("%")) it.dropLast(1) else it
                    plainNumber(b).toDoubleOrNull() != null
                }
                if (q && subIsNumber) sb.append('"').append(sub).append('"')
                else sb.append(sub)
                k = m
            }
        } else {
            // single-mode token (or already marked): quoteTextNumbers'
            // own rule — a number that carries ANY text-keyboard character
            // is an annotation, never math
            val looksNumber = tok.let {
                val b = if (it.endsWith("%")) it.dropLast(1) else it
                plainNumber(b).toDoubleOrNull() != null
            }
            if (looksNumber && anyQwerty && !alreadyQuoted) {
                sb.append('"').append(tok).append('"')
            } else sb.append(tok)
        }
        i = j
    }
    return sb.toString()
}

/** v1.6.36 — the live total of the chip chain. Same semantics as
 *  parseExprNote: × ÷ bind tighter than + − (folded left to right), a
 *  dangling trailing op is ignored, ÷0 drops the operator, and a missing
 *  op between numbers folds as an explicit "+". Null when nothing
 *  computes. */
fun evalCalcTokens(tokens: List<CalcToken>): Double? {
    val nums = ArrayList<Double>()
    val ops = ArrayList<Char>()
    var lastValidIdx = -1
    tokens.forEachIndexed { i, tk ->
        val v = plainNumber(tk.number).toDoubleOrNull() ?: return@forEachIndexed
        if (lastValidIdx >= 0) {
            // the op that separated the previous valid number from this one
            val prevOp = tokens.getOrNull(lastValidIdx)?.op
            ops.add(prevOp?.get(0) ?: '+')
        }
        nums.add(v)
        lastValidIdx = i
    }
    return evalChain(resolvePctValues(nums, ops, tokens), ops)
}

/* v1.6.38 — PERCENTAGE RESOLUTION (the % key, the user report: "the
   calculator should also have the persontage"). Phone-calculator
   semantics on the token chain, resolved BEFORE the standard folds:
   - a % number joined by + or −  is that percent OF THE RUNNING TOTAL
     so far ("200 + 10%" → 10% of 200 = 20 → 220; "100 + 50 + 10%" →
     10% of 150 = 15 → 165, the classic behaviour)
   - a % number joined by × or ÷ is the plain fraction ("200 × 10%" →
     200 × 0.1 = 20)
   - a leading % number (nothing before it) is the plain fraction too
   The running total is evaluated with the SAME ×/÷-before +/−
   precedence (evalChain on the prefix), so the resolved value is
   exactly what the folds will consume. */
private fun resolvePctValues(
    nums: List<Double>,
    ops: List<Char>,
    tokens: List<CalcToken>,
): List<Double> {
    // nothing % anywhere → the list as-is (the hot path, zero copies)
    val anyPct = tokens.any { it.pct }
    if (!anyPct) return nums
    val out = nums.toMutableList()
    var validIdx = -1
    tokens.forEachIndexed { i, tk ->
        if (plainNumber(tk.number).toDoubleOrNull() == null) return@forEachIndexed
        validIdx++
        if (!tk.pct) return@forEachIndexed
        val n = out[validIdx]
        val prevOp: Char? = if (validIdx == 0) null else ops[validIdx - 1]
        out[validIdx] = when (prevOp) {
            null, '×', '÷' -> r2(n / 100)
            else -> {
                // the running total of everything BEFORE this number
                val base = evalChain(out.subList(0, validIdx), ops.subList(0, validIdx - 1)) ?: 0.0
                r2(base * n / 100)
            }
        }
    }
    return out
}

private fun evalChain(nums: List<Double>, ops: List<Char>): Double? {
    if (nums.isEmpty()) return null
    val vs = nums.toMutableList()
    val os = ops.toMutableList()
    // fold × ÷ first (left to right); ÷0 drops the operator
    var i = 0
    while (i < os.size) {
        val op = os[i]
        if ((op == '×' || op == '÷') && i < vs.size - 1) {
            val a = vs[i]
            val b = vs[i + 1]
            if (op == '÷' && b == 0.0) {
                os.removeAt(i)
                continue
            }
            vs[i] = r2(if (op == '×') a * b else a / b)
            vs.removeAt(i + 1)
            os.removeAt(i)
        } else i++
    }
    // fold + − left to right (adjacent numbers fold as +)
    var acc = vs[0]
    for (j in os.indices) {
        val b = vs[j + 1]
        acc = if (os[j] == '-') r2(acc - b) else r2(acc + b)
    }
    return acc
}

/** v1.6.36 — the STEP-BY-STEP intermediate results the user's spec draws:
 *  every × ÷ fold is one step ("100 × 2" → 200), then every + − fold is
 *  one ("200 + 300" → 500) — the running display of the user's own
 *  example. Empty for a single bare number (nothing intermediate). */
fun calcSteps(tokens: List<CalcToken>): List<CalcStep> {
    val nums0 = ArrayList<Double>()
    val ops = ArrayList<Char>()
    var lastValidIdx = -1
    tokens.forEachIndexed { i, tk ->
        val v = plainNumber(tk.number).toDoubleOrNull() ?: return@forEachIndexed
        if (lastValidIdx >= 0) {
            val prevOp = tokens.getOrNull(lastValidIdx)?.op
            ops.add(prevOp?.get(0) ?: '+')
        }
        nums0.add(v)
        lastValidIdx = i
    }
    if (nums0.size <= 1) return emptyList()

    val steps = mutableListOf<CalcStep>()
    // v1.6.38 — the % numbers fold at their RESOLVED value ("10%" of 200
    // enters the fold as 20), same semantics as evalCalcTokens
    val vs = resolvePctValues(nums0, ops, tokens).toMutableList()
    val os = ops.toMutableList()
    // pass 1 — the × ÷ folds
    var i = 0
    while (i < os.size) {
        val op = os[i]
        if ((op == '×' || op == '÷') && i < vs.size - 1) {
            val a = vs[i]
            val b = vs[i + 1]
            if (op == '÷' && b == 0.0) {
                steps.add(CalcStep("${fmtTerm(a)} ÷ 0", a))
                os.removeAt(i)
                continue
            }
            val r = r2(if (op == '×') a * b else a / b)
            steps.add(CalcStep("${fmtTerm(a)} ${if (op == '×') "×" else "÷"} ${fmtTerm(b)}", r))
            vs[i] = r
            vs.removeAt(i + 1)
            os.removeAt(i)
        } else i++
    }
    // pass 2 — the + − folds on the running total
    if (vs.size > 1) {
        var acc = vs[0]
        for (j in os.indices) {
            val b = vs[j + 1]
            val r = if (os[j] == '-') r2(acc - b) else r2(acc + b)
            steps.add(CalcStep("${fmtTerm(acc)} ${if (os[j] == '-') "−" else "+"} ${fmtTerm(b)}", r))
            acc = r
        }
    }
    return steps
}

/* ---------------- Annotated calculator v3 — the stacked ledger (v1.6.37) ---------------- */

/** v1.6.37 — the paper-look rework's multi-line grammar: a saved note is
 * one CalcNote PER LINE, "\n"-separated. Each line is a completed
 * calculation of the stacked ledger (its full token list rides along,
 * labels included); old single-line notes parse as a one-line ledger. */
fun parseCalcLedger(raw: String): List<CalcNote> =
    raw.split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { parseCalcNote(it) }

/** v1.6.37 — the ledger back to the note: every line serialized in the
 * same free-text grammar, joined by "\n". Blank lines (an emptied
 * chain) drop out, so the round trip is stable. */
fun serializeCalcLedger(lines: List<CalcNote>): String =
    lines.map { serializeCalcNote(it) }
        .filter { it.isNotBlank() }
        .joinToString("\n")

/** v1.6.37 — the ledger's total: every line's live total summed. Null
 * when no line computes anything (the running-total bar's value). */
fun calcLedgerTotal(lines: List<CalcNote>): Double? {
    var sum = 0.0
    var any = false
    for (line in lines) {
        evalCalcTokens(line.tokens)?.let { sum += it; any = true }
    }
    return if (any) r2(sum) else null
}
