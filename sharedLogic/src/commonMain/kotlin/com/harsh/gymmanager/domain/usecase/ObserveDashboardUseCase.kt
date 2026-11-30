package com.harsh.gymmanager.domain.usecase

import com.harsh.gymmanager.domain.model.MemberSummary
import com.harsh.gymmanager.domain.repository.MemberRepository
import com.harsh.gymmanager.domain.repository.PaymentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

data class Dashboard(
    /** Each count is its Members filter's list ([matches]), so expiring-soon members aren't also active. */
    val activeCount: Int,
    /** Soonest expiry first. */
    val expiringSoon: List<MemberSummary>,
    val expiredCount: Int,
    val membersWithDuesCount: Int,
    /** Whole rupees owed across all members. */
    val totalDue: Long,
    /** Whole rupees collected since the 1st of this month. */
    val revenueThisMonth: Long,
)

class ObserveDashboardUseCase(
    private val memberRepository: MemberRepository,
    private val paymentRepository: PaymentRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    operator fun invoke(): Flow<Dashboard> {
        val today = clock.todayIn(timeZone)
        val monthStart = LocalDate(today.year, today.month, 1)
        val monthEnd = monthStart.plus(DatePeriod(months = 1)).minus(1, DateTimeUnit.DAY)
        return combine(
            memberRepository.observeMembers(),
            paymentRepository.observeRevenue(monthStart, monthEnd),
        ) { members, revenue -> dashboardOf(members, revenue) }
    }
}

internal fun dashboardOf(members: List<MemberSummary>, revenueThisMonth: Long): Dashboard {
    val withDues = members.filter { it.matches(MemberFilter.WITH_DUES) }
    return Dashboard(
        activeCount = members.count { it.matches(MemberFilter.ACTIVE) },
        expiringSoon = members
            .filter { it.matches(MemberFilter.EXPIRING_SOON) }
            .sortedBy { it.latestEndDate },
        expiredCount = members.count { it.matches(MemberFilter.EXPIRED) },
        membersWithDuesCount = withDues.size,
        totalDue = withDues.sumOf { it.amountDue },
        revenueThisMonth = revenueThisMonth,
    )
}
