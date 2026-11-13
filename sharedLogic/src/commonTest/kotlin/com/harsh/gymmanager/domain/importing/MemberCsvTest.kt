package com.harsh.gymmanager.domain.importing

import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.domain.model.Gender
import com.harsh.gymmanager.domain.model.Plan
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MemberCsvTest {
    private val today = LocalDate(2026, 11, 5)

    @Test
    fun readsAllColumnsWithAliasesAndIndianDates() {
        val csv = "﻿Full Name,Mobile No,Sex,DOB,Date of Joining,Remarks\r\n" +
            "Ravi Kumar,+91 98765 43210,M,15/08/1998,05-11-2026,\"Knee injury, go easy\"\r\n" +
            "Asha Singh,09123456780,female,1999-01-02,3 Nov 2026,\r\n"
        val preview = parseMembersCsv(csv, today, existingPhones = emptyList())

        assertEquals(2, preview.rowCount)
        assertTrue(preview.issues.isEmpty(), preview.issues.toString())
        val (ravi, asha) = preview.members.map { it.member }
        assertEquals("Ravi Kumar", ravi.name)
        assertEquals("9876543210", ravi.phone)
        assertEquals(Gender.MALE, ravi.gender)
        assertEquals(LocalDate(1998, 8, 15), ravi.dateOfBirth)
        assertEquals(today, ravi.joinedOn)
        assertEquals("Knee injury, go easy", ravi.notes)
        assertEquals("9123456780", asha.phone)
        assertEquals(LocalDate(2026, 11, 3), asha.joinedOn)
    }

    @Test
    fun skipsMissingNamesAndDuplicatePhones() {
        val csv = "name,phone\n,9000000001\nRavi,9876543210\nRavi again,98765-43210\nAsha,9123456780\n\n"
        val preview = parseMembersCsv(csv, today, existingPhones = listOf("91234 56780"))

        assertEquals(listOf("Ravi"), preview.members.map { it.member.name })
        assertEquals(3, preview.skippedCount)
        assertEquals(listOf(2, 4, 5), preview.issues.map { it.line })
        assertEquals(4, preview.rowCount)
    }

    @Test
    fun keepsRowsWithUnreadableFieldsAsWarnings() {
        val csv = "Name;Phone;Gender;Joined\nRavi;12345;xyz;31/02/2026\n"
        val preview = parseMembersCsv(csv, today, emptyList())

        val ravi = preview.members.single().member
        assertNull(ravi.phone)
        assertNull(ravi.gender)
        assertEquals(today, ravi.joinedOn)
        assertEquals(3, preview.warningCount)
        assertEquals(0, preview.skippedCount)
    }

    @Test
    fun twoDigitYearsStayInThePast() {
        assertEquals(LocalDate(1998, 8, 15), parseDate("15/8/98", today))
        assertEquals(LocalDate(2026, 1, 5), parseDate("5.1.26", today))
        assertEquals(LocalDate(2026, 11, 5), parseDate("5-Nov-2026", today))
    }

    @Test
    fun phoneNumbersSavedAsNumbersBySpreadsheets() {
        assertEquals("9876543210", normalizeIndianPhone("9876543210.0"))
        assertEquals("9876543210", normalizeIndianPhone("919876543210"))
        assertNull(normalizeIndianPhone("98765"))
    }

    @Test
    fun rejectsFilesWithoutANameColumn() {
        assertFailsWith<ImportFileException> { parseMembersCsv("phone\n9876543210\n", today, emptyList()) }
        assertFailsWith<ImportFileException> { parseMembersCsv("", today, emptyList()) }
    }

    @Test
    fun templateHasEveryColumnAndNoRows() {
        val preview = parseMembersCsv(membersCsvTemplate(), today, emptyList())
        assertEquals(0, preview.rowCount)

        // Filled in the way Excel saves it, the template imports every column.
        val filled = membersCsvTemplate() + "$MEMBERS_CSV_EXAMPLE\r\n"
        val preview2 = parseMembersCsv(filled, today, emptyList(), listOf(monthly))
        assertTrue(preview2.issues.isEmpty(), preview2.issues.toString())
        val imported = preview2.members.single()
        val member = imported.member
        assertEquals("Ravi Kumar", member.name)
        assertEquals("9876543210", member.phone)
        assertEquals(LocalDate(1998, 8, 15), member.dateOfBirth)
        assertEquals("Knee injury", member.notes)
        assertEquals(LocalDate(2026, 11, 30), imported.membership?.endDate)
        assertEquals(500, imported.amountDue)
    }

    private val monthly = Plan(id = "p1", name = "Monthly", durationValue = 1, durationUnit = DurationUnit.MONTHS, defaultPrice = 1000)
    private val quarterly = Plan(id = "p3", name = "Quarter Pass", durationValue = 3, durationUnit = DurationUnit.MONTHS, defaultPrice = 2700)
    private val plans = listOf(monthly, quarterly)

    private fun one(csv: String) = parseMembersCsv(csv, today, emptyList(), plans, defaultPlanName = "Membership")

    @Test
    fun matchesPlansByNameThenByHowLongTheyRun() {
        val preview = one("Name,Plan,End date\nA,monthly,30/11/2026\nB,3 months,31/12/2026\nC,Quarterly,31/12/2026\nD,Gold,31/12/2026\nE,Gold,31/12/2026\n")
        val (a, b, c, d) = preview.members.map { it.membership!! }
        assertEquals("p1", a.planId)
        assertEquals("p3", b.planId)
        assertEquals("Quarter Pass", b.planName)
        assertEquals("p3", c.planId)
        assertNull(d.planId)
        assertEquals("Gold", d.planName)
        assertEquals(listOf("Gold"), preview.unmatchedPlans)
        assertTrue(preview.issues.isEmpty())
    }

    @Test
    fun worksOutTheMissingDateFromThePlan() {
        val preview = one("Name,Plan,Start,End\nA,Monthly,,30/11/2026\nB,Monthly,15/10/2026,\nC,6 months,,30/04/2027\n")
        val (a, b, c) = preview.members.map { it.membership!! }
        assertEquals(LocalDate(2026, 11, 1), a.startDate)
        assertEquals(LocalDate(2026, 11, 14), b.endDate)
        // No plan runs 6 months, but the name still says how long.
        assertEquals(LocalDate(2026, 11, 1), c.startDate)
        assertNull(c.planId)
    }

    @Test
    fun countsThePlanAsPaidUnlessTheFileSaysOtherwise() {
        val preview = one(
            "Name,Plan,End,Fee,Paid,Due\n" +
                "A,Monthly,30/11/2026,,,\n" +
                "B,Monthly,30/11/2026,,,₹ 400\n" +
                "C,Monthly,30/11/2026,1200,700,\n" +
                "D,Gold,30/11/2026,,300,500\n" +
                "E,Monthly,30/11/2026,,\"1,500\",\n",
        )
        val (a, b, c, d, e) = preview.members
        assertEquals(1000, a.membership!!.price)
        assertEquals(1000, a.payment!!.amount)
        assertEquals(0, a.amountDue)
        assertEquals(400, b.amountDue)
        assertEquals(600, b.payment!!.amount)
        assertEquals(1200, c.membership!!.price)
        assertEquals(500, c.amountDue)
        assertEquals(800, d.membership!!.price)
        assertEquals(500, d.amountDue)
        // Paid more than the plan's price: the price is raised rather than showing a credit.
        assertEquals(1500, e.membership!!.price)
        assertEquals(0, e.amountDue)
    }

    @Test
    fun paymentIsDatedFromTheStartButNeverInTheFuture() {
        val preview = one("Name,Plan,Start\nA,Monthly,01/10/2026\nB,Monthly,01/12/2026\n")
        val (a, b) = preview.members
        assertEquals(LocalDate(2026, 10, 1), a.payment!!.paidOn)
        assertEquals(today, b.payment!!.paidOn)
    }

    @Test
    fun nothingOwedAndNothingPaidMakesNoPayment() {
        val preview = one("Name,Plan,End,Due\nA,Gold,30/11/2026,\n")
        val a = preview.members.single()
        assertEquals(0, a.membership!!.price)
        assertNull(a.payment)
    }

    @Test
    fun addsMembersWithoutAPlanWhenItCantBeWorkedOut() {
        val preview = one("Name,Plan,Start,End,Due\nA,Gold,,,200\nB,Monthly,30/11/2026,01/11/2026,\nC,,,,\nD,Monthly,,31/31/2026,\nE,Monthly,,30/11/2026,lots\n")
        assertEquals(5, preview.members.size)
        assertEquals(listOf(null, null, null, null), preview.members.take(4).map { it.membership })
        assertEquals(
            listOf(
                ImportIssueKind.NO_END_DATE,
                ImportIssueKind.END_BEFORE_START,
                ImportIssueKind.BAD_END_DATE,
                ImportIssueKind.NO_END_DATE,
                ImportIssueKind.BAD_AMOUNT,
            ),
            preview.issues.map { it.kind },
        )
        assertEquals(0, preview.skippedCount)
        // An unreadable amount is ignored, so the plan counts as paid.
        assertEquals(0, preview.members[4].amountDue)
    }

    @Test
    fun withoutAPlanOrLengthTheJoinDateStartsIt() {
        val preview = one("Name,Joined,End\nA,01/09/2026,30/11/2026\nB,,30/11/2026\n")
        val (a, b) = preview.members.map { it.membership!! }
        assertEquals(LocalDate(2026, 9, 1), a.startDate)
        assertEquals("Membership", a.planName)
        assertEquals(LocalDate(2026, 11, 30), b.startDate)
    }

    @Test
    fun readsAmountsTheWayTheyreWritten() {
        assertEquals(1500, parseAmount("Rs. 1,500"))
        assertEquals(1500, parseAmount("₹1500"))
        assertEquals(1501, parseAmount("1500.50"))
        assertEquals(1500, parseAmount("INR 1500"))
        assertNull(parseAmount("-200"))
        assertNull(parseAmount("abc"))
    }
}
