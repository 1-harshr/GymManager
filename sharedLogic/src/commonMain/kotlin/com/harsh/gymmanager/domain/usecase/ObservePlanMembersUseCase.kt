package com.harsh.gymmanager.domain.usecase

import com.harsh.gymmanager.domain.model.MemberSummary
import com.harsh.gymmanager.domain.model.Membership
import com.harsh.gymmanager.domain.repository.MemberRepository
import com.harsh.gymmanager.domain.repository.MembershipRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** A member active on a plan, and the last day their membership on it runs. */
data class PlanMember(val member: MemberSummary, val endsOn: LocalDate)

/**
 * The members active on plan [planId] on [today], sorted by name: each member, once, with a membership
 * on the plan that ends [today] or later. That covers running, expiring soon and paused memberships
 * (a pause moves the end out) and renewals queued to start later. Archived members are left out, as
 * are memberships whose member isn't in [members]. [PlanMember.endsOn] is the latest end among the
 * member's memberships on the plan.
 */
fun activeMembersOnPlan(
    planId: String,
    members: List<MemberSummary>,
    memberships: List<Membership>,
    today: LocalDate,
): List<PlanMember> {
    val byId = members.filterNot { it.isArchived }.associateBy { it.memberId }
    return memberships
        .filter { it.planId == planId && it.endDate >= today }
        .groupBy { it.memberId }
        .mapNotNull { (memberId, theirs) -> byId[memberId]?.let { PlanMember(it, theirs.maxOf { m -> m.endDate }) } }
        .sortedWith(compareBy({ it.member.name.lowercase() }, { it.member.memberId }))
}

/** Who is active on a plan right now; see [activeMembersOnPlan]. "Today" is read on each change. */
class ObservePlanMembersUseCase(
    private val memberRepository: MemberRepository,
    private val membershipRepository: MembershipRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    operator fun invoke(planId: String): Flow<List<PlanMember>> =
        combine(memberRepository.observeMembers(), membershipRepository.observeAllMemberships()) { members, memberships ->
            activeMembersOnPlan(planId, members, memberships, clock.todayIn(timeZone))
        }
}
