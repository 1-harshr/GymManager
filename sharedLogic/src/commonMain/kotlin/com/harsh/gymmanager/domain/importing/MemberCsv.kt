package com.harsh.gymmanager.domain.importing

import com.harsh.gymmanager.domain.membershipEndDate
import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.domain.model.Gender
import com.harsh.gymmanager.domain.model.Member
import com.harsh.gymmanager.domain.model.Membership
import com.harsh.gymmanager.domain.model.Payment
import com.harsh.gymmanager.domain.model.PaymentMode
import com.harsh.gymmanager.domain.model.Plan
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.math.roundToLong

enum class ImportIssueKind(val skipsRow: Boolean) {
    NO_NAME(true),
    DUPLICATE_PHONE(true),
    BAD_PHONE(false),
    BAD_GENDER(false),
    BAD_BIRTH_DATE(false),
    BAD_JOIN_DATE(false),
    BAD_START_DATE(false),
    BAD_END_DATE(false),
    BAD_AMOUNT(false),
    /** The row says something about a plan, but not enough to tell when it ends; the member comes in without one. */
    NO_END_DATE(false),
    /** The member comes in without the membership. */
    END_BEFORE_START(false),
}

/** A problem with one row of an import file: which member, and the value that couldn't be used. */
data class ImportIssue(val line: Int, val kind: ImportIssueKind, val name: String? = null, val value: String? = null) {
    /** Skipped rows are not added at all; the others are added with that field left empty. */
    val skipped: Boolean get() = kind.skipsRow
}

/**
 * A member to add with the membership they already have, if the file said, and what's been paid
 * towards it. Ids are left empty until they're saved.
 */
data class ImportedMember(val member: Member, val membership: Membership? = null, val payment: Payment? = null) {
    val amountDue: Long get() = membership?.let { it.amountCharged - (payment?.amount ?: 0) } ?: 0
}

data class ImportPreview(
    /** Members ready to add, in file order. */
    val members: List<ImportedMember>,
    val issues: List<ImportIssue>,
    /** Data rows in the file, header excluded. */
    val rowCount: Int,
    /** Plan names in the file that aren't the gym's plans, in file order; those members keep the name as written. */
    val unmatchedPlans: List<String> = emptyList(),
) {
    val skippedCount: Int get() = issues.count { it.skipped }
    val warningCount: Int get() = issues.count { !it.skipped }
    val withPlanCount: Int get() = members.count { it.membership != null }
}

enum class ImportFileProblem { EMPTY, NO_NAME_COLUMN }

class ImportFileException(val problem: ImportFileProblem) : IllegalArgumentException(problem.name)

private enum class Column { NAME, PHONE, GENDER, DATE_OF_BIRTH, JOINED_ON, NOTES, PLAN, START, END, FEE, PAID, DUE }

private val ColumnAliases = mapOf(
    Column.NAME to setOf("name", "full name", "member", "member name", "naam"),
    Column.PHONE to setOf("phone", "mobile", "phone number", "mobile number", "mobile no", "phone no", "contact", "contact number", "number"),
    Column.GENDER to setOf("gender", "sex"),
    Column.DATE_OF_BIRTH to setOf("date of birth", "dob", "birthday", "birth date", "birthdate"),
    Column.JOINED_ON to setOf("joined", "joined on", "join date", "joining date", "date of joining", "doj", "admission date"),
    Column.NOTES to setOf("notes", "note", "remarks", "remark", "comments"),
    Column.PLAN to setOf("plan", "plan name", "membership", "package"),
    Column.START to setOf("start", "start date", "starts on", "from", "valid from", "membership start"),
    Column.END to setOf(
        "end", "end date", "ends on", "expiry", "expiry date", "expires", "expires on",
        "valid till", "valid until", "valid upto", "renewal date",
    ),
    Column.FEE to setOf("fee", "fees", "price", "amount", "plan fee", "total"),
    Column.PAID to setOf("paid", "amount paid", "paid amount", "received"),
    Column.DUE to setOf("due", "dues", "balance", "pending", "amount due", "outstanding"),
)

const val MEMBERS_TEMPLATE_FILE_NAME = "members-template.csv"

/**
 * An empty sheet for the owner to fill in: just the column names this importer understands. The
 * byte-order mark makes Excel read Hindi names correctly.
 */
fun membersCsvTemplate(): String = "\uFEFF$MEMBERS_CSV_COLUMNS\r\n"

const val MEMBERS_CSV_COLUMNS = "Name,Phone,Plan,End date,Due,Gender,Date of birth,Joined on,Notes"
const val MEMBERS_CSV_EXAMPLE = "Ravi Kumar,98765 43210,Monthly,30/11/2026,500,M,15/08/1998,05/11/2026,Knee injury"

/**
 * Reads members from CSV text, as saved by Excel or Google Sheets.
 *
 * The first row must name the columns; only Name is required. Rows without a name, and
 * rows whose phone is already used by a member or an earlier row, are skipped. A phone,
 * gender or date that can't be read is left empty with a warning instead of losing the row.
 * Dates are read day first (5/11/2026 is 5 November), as written in India.
 *
 * A row can also give the member's current plan: its name (matched to one of [plans], by name or by
 * how long it runs), when it starts and ends, its fee, and what's paid or still due. Whatever is
 * missing is worked out from the rest; with nothing about money, the plan counts as paid. A plan
 * that isn't one of [plans] keeps the name as written, and no plan name at all uses [defaultPlanName].
 */
fun parseMembersCsv(
    text: String,
    today: LocalDate,
    existingPhones: Collection<String>,
    plans: List<Plan> = emptyList(),
    defaultPlanName: String = "Membership",
): ImportPreview {
    val rows = readCsv(text.removePrefix("﻿"))
    val header = rows.firstOrNull() ?: throw ImportFileException(ImportFileProblem.EMPTY)
    val columns = header.mapIndexedNotNull { index, title ->
        val key = title.trim().lowercase().replace(Regex("[_.]"), " ").replace(Regex("\\s+"), " ")
        ColumnAliases.entries.firstOrNull { key in it.value }?.let { it.key to index }
    }.toMap()
    if (Column.NAME !in columns) {
        throw ImportFileException(ImportFileProblem.NO_NAME_COLUMN)
    }

    val seenPhones = existingPhones.mapNotNull(::normalizeIndianPhone).toMutableSet()
    val members = mutableListOf<ImportedMember>()
    val issues = mutableListOf<ImportIssue>()
    val unmatchedPlans = linkedSetOf<String>()
    val dataRows = rows.drop(1).withIndex().filterNot { (_, cells) -> cells.all { it.isBlank() } }

    for ((index, cells) in dataRows) {
        val line = index + 2
        fun cell(column: Column) = columns[column]?.let { cells.getOrNull(it)?.trim() }.orEmpty()

        val name = cell(Column.NAME).replace(Regex("\\s+"), " ")
        if (name.isEmpty()) {
            issues += ImportIssue(line, ImportIssueKind.NO_NAME)
            continue
        }

        val rawPhone = cell(Column.PHONE)
        var phone: String? = null
        if (rawPhone.isNotEmpty()) {
            val normalized = normalizeIndianPhone(rawPhone)
            when {
                normalized == null -> issues += ImportIssue(line, ImportIssueKind.BAD_PHONE, name, rawPhone)
                normalized in seenPhones -> {
                    issues += ImportIssue(line, ImportIssueKind.DUPLICATE_PHONE, name, normalized)
                    continue
                }
                else -> phone = normalized
            }
        }

        val rawGender = cell(Column.GENDER)
        val gender = parseGender(rawGender)
        if (rawGender.isNotEmpty() && gender == null) {
            issues += ImportIssue(line, ImportIssueKind.BAD_GENDER, name, rawGender)
        }

        val rawBirth = cell(Column.DATE_OF_BIRTH)
        val dateOfBirth = parseDate(rawBirth, today)
        if (rawBirth.isNotEmpty() && dateOfBirth == null) {
            issues += ImportIssue(line, ImportIssueKind.BAD_BIRTH_DATE, name, rawBirth)
        }

        val rawJoined = cell(Column.JOINED_ON)
        val joined = parseDate(rawJoined, today)
        if (rawJoined.isNotEmpty() && joined == null) {
            issues += ImportIssue(line, ImportIssueKind.BAD_JOIN_DATE, name, rawJoined)
        }

        phone?.let { seenPhones += it }
        val member = Member(
            name = name,
            phone = phone,
            gender = gender,
            dateOfBirth = dateOfBirth,
            notes = cell(Column.NOTES).ifEmpty { null },
            joinedOn = joined ?: today,
        )

        fun date(column: Column, bad: ImportIssueKind): LocalDate? {
            val raw = cell(column)
            return parseDate(raw, today).also { if (raw.isNotEmpty() && it == null) issues += ImportIssue(line, bad, name, raw) }
        }
        fun amount(column: Column): Long? {
            val raw = cell(column)
            return parseAmount(raw).also { if (raw.isNotEmpty() && it == null) issues += ImportIssue(line, ImportIssueKind.BAD_AMOUNT, name, raw) }
        }
        val planText = cell(Column.PLAN).replace(Regex("\\s+"), " ")
        val rawPlanCells = listOf(Column.PLAN, Column.START, Column.END, Column.FEE, Column.PAID, Column.DUE).map(::cell)
        val row = PlanCells(
            planText = planText,
            start = date(Column.START, ImportIssueKind.BAD_START_DATE),
            end = date(Column.END, ImportIssueKind.BAD_END_DATE),
            fee = amount(Column.FEE),
            paid = amount(Column.PAID),
            due = amount(Column.DUE),
            joined = joined,
        )
        val plan = matchPlan(planText, plans)
        if (planText.isNotEmpty() && plan == null) unmatchedPlans += planText

        val result = if (rawPlanCells.all(String::isEmpty)) null else row.toMembership(plan, today, defaultPlanName)
        when (result) {
            null -> members += ImportedMember(member)
            is PlanResult.Problem -> {
                issues += ImportIssue(line, result.kind, name)
                members += ImportedMember(member)
            }
            is PlanResult.Found -> members += ImportedMember(member, result.membership, result.payment)
        }
    }
    return ImportPreview(members, issues, rowCount = dataRows.size, unmatchedPlans = unmatchedPlans.toList())
}

/** What a row says about the member's current plan, each read already. */
private class PlanCells(
    val planText: String,
    val start: LocalDate?,
    val end: LocalDate?,
    val fee: Long?,
    val paid: Long?,
    val due: Long?,
    /** From the Joined column only; the today it defaults to says nothing about the plan. */
    val joined: LocalDate?,
)

private sealed interface PlanResult {
    data class Found(val membership: Membership, val payment: Payment?) : PlanResult
    data class Problem(val kind: ImportIssueKind) : PlanResult
}

private data class Duration(val value: Int, val unit: DurationUnit) {
    fun period(): DatePeriod = when (unit) {
        DurationUnit.DAYS -> DatePeriod(days = value)
        DurationUnit.MONTHS -> DatePeriod(months = value)
    }
}

private fun PlanCells.toMembership(plan: Plan?, today: LocalDate, defaultPlanName: String): PlanResult {
    val duration = plan?.let { Duration(it.durationValue, it.durationUnit) } ?: durationIn(planText)
    val end = end
        ?: start?.let { s -> duration?.let { membershipEndDate(s, it.value, it.unit) } }
        ?: return PlanResult.Problem(ImportIssueKind.NO_END_DATE)
    val start = start
        ?: duration?.let { end.plus(1, DateTimeUnit.DAY).minus(it.period()) }
        ?: joined?.takeIf { it <= end }
        ?: end
    if (start > end) return PlanResult.Problem(ImportIssueKind.END_BEFORE_START)

    var price = fee ?: (if (paid != null && due != null) paid + due else null) ?: plan?.defaultPrice ?: due ?: paid ?: 0
    val paid = (paid ?: due?.let { price - it } ?: price).coerceAtLeast(0)
    if (paid > price) price = paid
    val membership = Membership(
        memberId = "",
        planId = plan?.id,
        planName = plan?.name ?: planText.ifEmpty { defaultPlanName },
        startDate = start,
        endDate = end,
        price = price,
    )
    val payment = if (paid > 0) Payment(membershipId = "", amount = paid, mode = PaymentMode.CASH, paidOn = minOf(start, today)) else null
    return PlanResult.Found(membership, payment)
}

private fun String.planKey(): String = trim().lowercase().replace(Regex("[\\s-]+"), " ")

/** The plan [text] names: one of [plans] by name, or else the first that runs as long as the text says. */
private fun matchPlan(text: String, plans: List<Plan>): Plan? {
    if (text.isEmpty()) return null
    val key = text.planKey()
    plans.firstOrNull { it.name.planKey() == key }?.let { return it }
    val duration = durationIn(text) ?: return null
    return plans.firstOrNull { it.durationValue == duration.value && it.durationUnit == duration.unit }
}

/** How long a plan written like "Monthly", "3 months", "1 yr" or "15 days" runs; null if it doesn't say. */
private fun durationIn(text: String): Duration? {
    val key = text.planKey()
    when (key) {
        "monthly" -> return Duration(1, DurationUnit.MONTHS)
        "quarterly" -> return Duration(3, DurationUnit.MONTHS)
        "half yearly" -> return Duration(6, DurationUnit.MONTHS)
        "yearly", "annual", "annually" -> return Duration(12, DurationUnit.MONTHS)
    }
    val match = Regex("""(\d+)\s*([a-z]+)""").matchEntire(key) ?: return null
    val count = match.groupValues[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
    return when (match.groupValues[2]) {
        "m", "mo", "mon", "month", "months", "mnth", "mths" -> Duration(count, DurationUnit.MONTHS)
        "y", "yr", "yrs", "year", "years" -> Duration(count * 12, DurationUnit.MONTHS)
        "d", "day", "days" -> Duration(count, DurationUnit.DAYS)
        else -> null
    }
}

/** Whole rupees from "1,500", "₹ 1500", "Rs. 1500.50" or "INR 1500"; null if it isn't an amount. */
internal fun parseAmount(raw: String): Long? {
    val text = raw.trim().lowercase()
        .replace("₹", "").replace("inr", "").replace("rs.", "").replace("rs", "")
        .replace(",", "").replace(Regex("\\s+"), "")
    if (!Regex("""\d+(\.\d+)?""").matches(text)) return null
    return text.toDouble().roundToLong()
}

/** A 10-digit Indian mobile number, dropping spaces, dashes and a +91 or 0 prefix; null if it isn't one. */
fun normalizeIndianPhone(raw: String): String? {
    // Spreadsheets often turn phone numbers into floats like 9876543210.0
    val digits = raw.trim().removeSuffix(".0").filter(Char::isDigit)
    val local = when {
        digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
        digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
        else -> digits
    }
    return local.takeIf { it.length == 10 }
}

private fun parseGender(raw: String): Gender? = when (raw.trim().lowercase()) {
    "m", "male", "man", "boy", "purush" -> Gender.MALE
    "f", "female", "woman", "girl", "mahila" -> Gender.FEMALE
    "o", "other", "others" -> Gender.OTHER
    else -> null
}

private val MonthNames = Month.entries.associateBy { it.name.take(3).lowercase() }

/** Reads 2026-11-05, 5/11/2026, 05-11-26, 5.11.2026 and 5 Nov 2026 (or 5-Nov-2026). */
internal fun parseDate(raw: String, today: LocalDate): LocalDate? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""").matchEntire(text)?.let { m ->
        val (y, mo, d) = m.destructured
        return dateOrNull(y.toInt(), mo.toInt(), d.toInt())
    }
    Regex("""(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{2}|\d{4})""").matchEntire(text)?.let { m ->
        val (d, mo, y) = m.destructured
        return dateOrNull(fullYear(y, today), mo.toInt(), d.toInt())
    }
    Regex("""(\d{1,2})[\s\-]+([A-Za-z]{3,9})[\s\-,]+(\d{2}|\d{4})""").matchEntire(text)?.let { m ->
        val (d, monthName, y) = m.destructured
        val month = MonthNames[monthName.take(3).lowercase()] ?: return null
        return dateOrNull(fullYear(y, today), month.ordinal + 1, d.toInt())
    }
    return null
}

/** Two-digit years mean this century unless that would be in the future. */
private fun fullYear(y: String, today: LocalDate): Int {
    if (y.length == 4) return y.toInt()
    val century = today.year / 100 * 100
    val candidate = century + y.toInt()
    return if (candidate > today.year) candidate - 100 else candidate
}

private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? =
    runCatching { LocalDate(year, month, day) }.getOrNull()

/** Splits CSV into rows of cells: quoted fields, doubled quotes, CRLF, and `;` files from some Excel locales. */
internal fun readCsv(text: String): List<List<String>> {
    val firstLine = text.lineSequence().firstOrNull().orEmpty()
    val delimiter = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
            c == '"' && (quoted || cell.isEmpty()) -> quoted = !quoted
            !quoted && c == delimiter -> { row += cell.toString(); cell.clear() }
            !quoted && (c == '\n' || c == '\r') -> {
                if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                row += cell.toString(); cell.clear()
                rows += row; row = mutableListOf()
            }
            else -> cell.append(c)
        }
        i++
    }
    if (cell.isNotEmpty() || row.isNotEmpty()) { row += cell.toString(); rows += row }
    return rows
}
