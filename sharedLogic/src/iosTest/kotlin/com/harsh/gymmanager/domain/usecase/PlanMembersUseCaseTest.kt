package com.harsh.gymmanager.domain.usecase

import androidx.room.Room
import com.harsh.gymmanager.data.local.GymDatabase
import com.harsh.gymmanager.data.local.buildGymDatabase
import com.harsh.gymmanager.data.repository.MemberRepositoryImpl
import com.harsh.gymmanager.data.repository.MembershipRepositoryImpl
import com.harsh.gymmanager.data.repository.PlanRepositoryImpl
import com.harsh.gymmanager.domain.model.DurationUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant

/** The plan's active members on the phone's own data, as demo mode reads them. */
class PlanMembersUseCaseTest {
    private val today = LocalDate(2026, 12, 1)
    private val clock = object : Clock {
        override fun now() = Instant.parse("2026-12-01T10:00:00Z")
    }
    private val tz = TimeZone.UTC

    private lateinit var db: GymDatabase
    private lateinit var members: MemberUseCases
    private lateinit var memberships: MembershipUseCases
    private lateinit var plans: PlanUseCases
    private lateinit var planMembers: ObservePlanMembersUseCase

    @BeforeTest
    fun setUp() {
        db = buildGymDatabase(Room.inMemoryDatabaseBuilder<GymDatabase>())
        val memberRepo = MemberRepositoryImpl(db.memberDao(), clock, tz)
        val membershipRepo = MembershipRepositoryImpl(db.membershipDao(), clock)
        members = MemberUseCases(memberRepo, clock, tz)
        memberships = MembershipUseCases(membershipRepo, clock, tz)
        plans = PlanUseCases(PlanRepositoryImpl(db.planDao(), clock))
        planMembers = ObservePlanMembersUseCase(memberRepo, membershipRepo, clock, tz)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun listsRunningExpiringAndQueuedButNotEndedOrArchived() = runTest {
        val monthly = plans.getPlan(plans.addPlan("Monthly", 1, DurationUnit.MONTHS, 1000).getOrThrow())!!
        val yearly = plans.getPlan(plans.addPlan("Yearly", 12, DurationUnit.MONTHS, 9000).getOrThrow())!!

        val running = members.addMember("Running").getOrThrow()
        memberships.sellMembership(running, monthly, startDate = today.minus(5, DateTimeUnit.DAY)).getOrThrow()

        // Pausing needs the gym online; here it's the last day of the month.
        val expiring = members.addMember("Expiring").getOrThrow()
        memberships.sellMembership(expiring, monthly, startDate = today.minus(30, DateTimeUnit.DAY), endDate = today).getOrThrow()

        // Still on yearly today; the monthly renewal waits until it ends.
        val queued = members.addMember("Queued").getOrThrow()
        memberships.sellMembership(queued, yearly, startDate = today.minus(30, DateTimeUnit.DAY)).getOrThrow()
        memberships.sellMembership(queued, monthly).getOrThrow()

        val ended = members.addMember("Ended").getOrThrow()
        memberships.sellMembership(ended, monthly, startDate = today.minus(60, DateTimeUnit.DAY)).getOrThrow()

        val archived = members.addMember("Archived").getOrThrow()
        memberships.sellMembership(archived, monthly, startDate = today).getOrThrow()
        members.archiveMember(archived).getOrThrow()

        val onMonthly = planMembers(monthly.id).first()
        assertEquals(listOf("Expiring", "Queued", "Running"), onMonthly.map { it.member.name })
        assertEquals(memberships.quoteMembership(queued, monthly).startDate.minus(1, DateTimeUnit.DAY), onMonthly[1].endsOn)
        assertEquals(listOf("Queued"), planMembers(yearly.id).first().map { it.member.name })
    }
}
