package com.harsh.gymmanager.presentation

import androidx.room.Room
import com.harsh.gymmanager.data.local.GymDatabase
import com.harsh.gymmanager.data.local.buildGymDatabase
import com.harsh.gymmanager.data.repository.AttendanceRepositoryImpl
import com.harsh.gymmanager.data.repository.MemberRepositoryImpl
import com.harsh.gymmanager.data.repository.MembershipRepositoryImpl
import com.harsh.gymmanager.data.repository.MessageLogRepositoryImpl
import com.harsh.gymmanager.data.repository.PaymentRepositoryImpl
import com.harsh.gymmanager.data.repository.PlanRepositoryImpl
import com.harsh.gymmanager.domain.MembershipStatus
import com.harsh.gymmanager.domain.model.AppLanguage
import com.harsh.gymmanager.domain.model.AppSettings
import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.domain.model.GymProfile
import com.harsh.gymmanager.domain.model.HomeFeatures
import com.harsh.gymmanager.domain.model.MorningUpdate
import com.harsh.gymmanager.domain.model.ThemeMode
import com.harsh.gymmanager.domain.repository.SettingsRepository
import com.harsh.gymmanager.domain.usecase.AttendanceUseCases
import com.harsh.gymmanager.domain.usecase.MemberUseCases
import com.harsh.gymmanager.domain.usecase.MembershipUseCases
import com.harsh.gymmanager.domain.usecase.ObserveMemberDetailUseCase
import com.harsh.gymmanager.domain.usecase.PaymentUseCases
import com.harsh.gymmanager.domain.usecase.PlanUseCases
import com.harsh.gymmanager.presentation.attendance.AttendanceViewModel
import com.harsh.gymmanager.presentation.memberdetail.MemberDetailEvent
import com.harsh.gymmanager.presentation.memberdetail.MemberDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant

/** Checking in someone with no membership goes ahead, and the message carries what's needed to warn staff. */
@OptIn(ExperimentalCoroutinesApi::class)
class CheckInMessageTest {
    private val clock = object : Clock {
        override fun now() = Instant.parse("2026-11-20T10:00:00Z")
    }
    private val tz = TimeZone.UTC

    private class FakeSettings : SettingsRepository {
        val state = MutableStateFlow(AppSettings(gym = GymProfile("Iron House")))
        override fun observe() = state
        override suspend fun setGym(profile: GymProfile) { state.value = state.value.copy(gym = profile) }
        override suspend fun setTheme(theme: ThemeMode) {}
        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setMorningUpdate(update: MorningUpdate) {}
        override suspend fun setHomeFeatures(features: HomeFeatures) {}
        override suspend fun setMembersAsGrid(grid: Boolean) {}
    }

    private lateinit var db: GymDatabase
    private lateinit var members: MemberUseCases
    private lateinit var plans: PlanUseCases
    private lateinit var memberships: MembershipUseCases
    private lateinit var payments: PaymentUseCases
    private lateinit var memberDetail: ObserveMemberDetailUseCase
    private lateinit var attendance: AttendanceUseCases

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = buildGymDatabase(Room.inMemoryDatabaseBuilder<GymDatabase>())
        val memberRepo = MemberRepositoryImpl(db.memberDao(), clock, tz)
        val membershipRepo = MembershipRepositoryImpl(db.membershipDao(), clock)
        members = MemberUseCases(memberRepo, clock, tz)
        plans = PlanUseCases(PlanRepositoryImpl(db.planDao(), clock))
        memberships = MembershipUseCases(membershipRepo, clock, tz)
        payments = PaymentUseCases(PaymentRepositoryImpl(db.paymentDao(), clock), clock, tz)
        memberDetail = ObserveMemberDetailUseCase(memberRepo, membershipRepo, clock, tz)
        attendance = AttendanceUseCases(
            AttendanceRepositoryImpl(db.checkInDao(), clock, tz),
            memberRepo,
            FakeSettings(),
            MessageLogRepositoryImpl(db.messageLogDao(), clock),
            clock,
            tz,
        )
    }

    @AfterTest
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun detailVm(memberId: String) =
        MemberDetailViewModel(memberId, memberDetail, members, memberships, payments, clock, tz, attendance)

    @Test
    fun memberPageCheckInWithNoMembershipSaysSo() = runTest {
        val memberId = members.addMember("Hamid").getOrThrow()
        val vm = detailVm(memberId)
        vm.state.first { it.detail != null }

        vm.checkIn()

        assertEquals(MemberDetailEvent.ShowMessage(UiMessage.CheckedIn("Hamid", MembershipStatus.NONE, 0)), vm.events.first())
        assertEquals(memberId, attendance.observeToday().first().single().member.memberId, "still checked in")
    }

    @Test
    fun memberPageCheckInWithARunningMembershipHasNoWarning() = runTest {
        val planId = plans.addPlan("Monthly", 1, DurationUnit.MONTHS, 1500).getOrThrow()
        val memberId = members.addMember("Ravi").getOrThrow()
        memberships.sellMembership(memberId, plans.getPlan(planId)!!, firstPaymentAmount = 1500).getOrThrow()
        val vm = detailVm(memberId)
        vm.state.first { it.detail?.memberships?.isNotEmpty() == true }

        vm.checkIn()

        assertEquals(MemberDetailEvent.ShowMessage(UiMessage.CheckedIn("Ravi", MembershipStatus.ACTIVE, 0)), vm.events.first())
    }

    @Test
    fun searchCheckInWithNoMembershipSaysSo() = runTest {
        val memberId = members.addMember("Hamid").getOrThrow()
        val vm = AttendanceViewModel(attendance, members)
        vm.onQueryChange("Ham")
        val match = vm.state.first { it.matches.isNotEmpty() }.matches.single()

        vm.checkIn(match)

        assertEquals(UiMessage.CheckedIn("Hamid", MembershipStatus.NONE, 0), vm.messages.first())
        assertEquals(memberId, attendance.observeToday().first().single().member.memberId, "still checked in")
    }
}
