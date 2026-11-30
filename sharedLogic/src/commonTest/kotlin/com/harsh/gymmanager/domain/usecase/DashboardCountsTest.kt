package com.harsh.gymmanager.domain.usecase

import com.harsh.gymmanager.domain.EXPIRING_SOON_DAYS
import com.harsh.gymmanager.domain.membershipStatus
import com.harsh.gymmanager.domain.model.MemberSummary
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals

/** Home's tiles each open a Members filter, so each must count what that filter lists. */
class DashboardCountsTest {
    private val today = LocalDate(2026, 11, 6)

    private fun member(name: String, endsIn: Int?, due: Long = 0, archived: Boolean = false): MemberSummary {
        val end = endsIn?.let { today.plus(it, DateTimeUnit.DAY) }
        return MemberSummary(name, name, null, null, archived, end, due, membershipStatus(end, today, EXPIRING_SOON_DAYS))
    }

    /** The demo gym's latest end dates, as days from today (see DemoData). */
    private val demo = listOf(
        member("Rohan", 21), member("Priya", 3), member("Aman", 1), member("Neha", 0),
        member("Vikash", -3), member("Sunita", -10), member("Deepak", -20), member("Sneha", -1),
        member("Arjun", 10, due = 500), member("Rahul", 22, due = 600), member("Nisha", 5, due = 1000),
        member("Kavya", 46), member("Pooja", 15), member("Anjali", 18), member("Manish", 86),
        member("Suraj", 27), member("Ritu", 26), member("Ravi", null),
    )

    @Test
    fun homeCountsMatchTheMembersFilters() {
        val board = dashboardOf(demo, revenueThisMonth = 0)
        fun listed(filter: MemberFilter) = demo.filter { it.matches(filter) }

        // Used to be 13: Home also counted the 4 expiring members as active.
        assertEquals(9, board.activeCount)
        assertEquals(listed(MemberFilter.ACTIVE).size, board.activeCount)
        assertEquals(listed(MemberFilter.EXPIRING_SOON).map { it.name }.toSet(), board.expiringSoon.map { it.name }.toSet())
        assertEquals(listed(MemberFilter.EXPIRED).size, board.expiredCount)
        assertEquals(listed(MemberFilter.WITH_DUES).size, board.membersWithDuesCount)
    }

    @Test
    fun archivedMembersOnlyMatchTheArchivedFilter() {
        val gone = member("Gone", 30, due = 100, archived = true)
        assertEquals(listOf(MemberFilter.ARCHIVED), MemberFilter.entries.filter { gone.matches(it) })
    }
}
