package com.harsh.gymmanager.domain.usecase

import com.harsh.gymmanager.domain.EXPIRING_SOON_DAYS
import com.harsh.gymmanager.domain.membershipStatus
import com.harsh.gymmanager.domain.model.MemberSummary
import com.harsh.gymmanager.domain.model.Membership
import com.harsh.gymmanager.domain.model.MembershipPause
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Edit plan screen's "N active members", and the list it opens. */
class PlanMembersTest {
    private val today = LocalDate(2026, 12, 1)
    private val plan = "monthly"

    private fun day(offset: Int) = today.plus(offset, DateTimeUnit.DAY)

    private fun member(id: String, name: String = id, archived: Boolean = false) =
        MemberSummary(id, name, null, null, archived, null, 0, membershipStatus(null, today, EXPIRING_SOON_DAYS))

    private fun membership(
        memberId: String,
        start: Int,
        end: Int,
        planId: String? = plan,
        pauses: List<MembershipPause> = emptyList(),
    ) = Membership(
        memberId = memberId, planId = planId, planName = "Monthly",
        startDate = day(start), endDate = day(end), price = 1000, pauses = pauses,
    )

    private fun names(result: List<PlanMember>) = result.map { it.member.name }

    @Test
    fun countsRunningExpiringPausedAndQueuedMemberships() {
        val members = listOf(member("Running"), member("Expiring"), member("Paused"), member("Queued"), member("EndsToday"))
        val memberships = listOf(
            membership("Running", -10, 20),
            membership("Expiring", -27, 3),
            // Paused for 10 days, so its end moved out past today.
            membership("Paused", -35, 5, pauses = listOf(MembershipPause(day(-5), day(5)))),
            membership("Queued", 10, 40),
            membership("EndsToday", -30, 0),
        )

        assertEquals(
            listOf("EndsToday", "Expiring", "Paused", "Queued", "Running"),
            names(activeMembersOnPlan(plan, members, memberships, today)),
        )
    }

    @Test
    fun leavesOutEndedOtherPlansArchivedAndUnknownMembers() {
        val members = listOf(member("Ended"), member("Other"), member("Gone", archived = true), member("Custom"))
        val memberships = listOf(
            membership("Ended", -31, -1),
            membership("Other", -5, 25, planId = "quarterly"),
            membership("Gone", -5, 25),
            membership("Custom", -5, 25, planId = null),
            // Its member isn't listed, as an archived member's isn't in the active list.
            membership("Missing", -5, 25),
        )

        assertTrue(activeMembersOnPlan(plan, members, memberships, today).isEmpty())
    }

    @Test
    fun aMemberWithARunningAndAQueuedMembershipCountsOnceWithTheLaterEnd() {
        val members = listOf(member("Ravi"))
        val memberships = listOf(
            membership("Ravi", -20, 10),
            membership("Ravi", 11, 41),
            membership("Ravi", -60, -21),
        )

        val result = activeMembersOnPlan(plan, members, memberships, today)

        assertEquals(1, result.size)
        assertEquals(day(41), result.single().endsOn)
    }

    @Test
    fun sortsByNameIgnoringCase() {
        val members = listOf(member("1", "neha"), member("2", "Aman"), member("3", "Zoya"), member("4", "bhavna"))
        val memberships = members.map { membership(it.memberId, 0, 30) }

        assertEquals(listOf("Aman", "bhavna", "neha", "Zoya"), names(activeMembersOnPlan(plan, members, memberships, today)))
    }
}
