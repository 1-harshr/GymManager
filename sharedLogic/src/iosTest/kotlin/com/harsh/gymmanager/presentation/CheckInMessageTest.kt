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
import com.harsh.gymmanager.domain.model.MemberSummary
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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Checking in from the member page and the attendance search. No membership, or one that has ended,
 * asks first and records nothing until staff check in anyway; everyone else goes straight in. The
 * message after carries what's needed to warn staff.
 */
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

    private suspend fun monthlyPlan() = plans.getPlan(plans.addPlan("Monthly", 1, DurationUnit.MONTHS, 1500).getOrThrow())!!

    /** A paid-up membership that ended last month. */
    private suspend fun sellEndedMembership(memberId: String) {
        memberships.sellMembership(
            memberId, monthlyPlan(),
            startDate = LocalDate(2026, 10, 1), endDate = LocalDate(2026, 10, 31), firstPaymentAmount = 1500,
        ).getOrThrow()
    }

    private suspend fun nobodyIn() = assertTrue(attendance.observeToday().first().isEmpty(), "nothing recorded yet")

    private suspend fun checkedIn(memberId: String) =
        assertEquals(memberId, attendance.observeToday().first().single().member.memberId, "checked in")

    @Test
    fun onlyNoMembershipOrEndedAsksFirst() {
        assertTrue(asksBeforeCheckIn(MembershipStatus.NONE, paused = false))
        assertTrue(asksBeforeCheckIn(MembershipStatus.EXPIRED, paused = false))
        assertFalse(asksBeforeCheckIn(MembershipStatus.ACTIVE, paused = false))
        assertFalse(asksBeforeCheckIn(MembershipStatus.EXPIRING_SOON, paused = false))
        assertFalse(asksBeforeCheckIn(MembershipStatus.ACTIVE, paused = true))
    }

    @Test
    fun memberPageAsksFirstWithNoMembershipThenChecksInAnyway() = runTest {
        val memberId = members.addMember("Hamid").getOrThrow()
        val vm = detailVm(memberId)
        vm.state.first { it.detail != null }

        vm.checkIn()

        assertEquals(CheckInPrompt(memberId, "Hamid", MembershipStatus.NONE), vm.state.first { it.checkInPrompt != null }.checkInPrompt)
        nobodyIn()

        vm.confirmCheckIn()

        assertNull(vm.state.first { it.checkInPrompt == null }.checkInPrompt)
        assertEquals(MemberDetailEvent.ShowMessage(UiMessage.CheckedIn("Hamid", MembershipStatus.NONE, 0)), vm.events.first())
        checkedIn(memberId)
    }

    @Test
    fun memberPageAsksFirstWhenTheMembershipHasEndedAndDismissingDoesNothing() = runTest {
        val memberId = members.addMember("Asha").getOrThrow()
        sellEndedMembership(memberId)
        val vm = detailVm(memberId)
        vm.state.first { it.detail?.memberships?.isNotEmpty() == true }

        vm.checkIn()
        assertEquals(MembershipStatus.EXPIRED, vm.state.first { it.checkInPrompt != null }.checkInPrompt!!.status)

        vm.dismissCheckInPrompt()
        assertNull(vm.state.first { it.checkInPrompt == null }.checkInPrompt)
        nobodyIn()

        // With nothing asked, "check in anyway" has nothing to confirm.
        vm.confirmCheckIn()
        nobodyIn()
    }

    @Test
    fun memberPageChecksInARunningMembershipStraightAway() = runTest {
        val memberId = members.addMember("Ravi").getOrThrow()
        memberships.sellMembership(memberId, monthlyPlan(), firstPaymentAmount = 1500).getOrThrow()
        val vm = detailVm(memberId)
        vm.state.first { it.detail?.memberships?.isNotEmpty() == true }

        vm.checkIn()

        assertEquals(MemberDetailEvent.ShowMessage(UiMessage.CheckedIn("Ravi", MembershipStatus.ACTIVE, 0)), vm.events.first())
        assertNull(vm.state.value.checkInPrompt)
        checkedIn(memberId)
    }

    @Test
    fun memberPageChecksInSomeoneOwingStraightAway() = runTest {
        val memberId = members.addMember("Ravi").getOrThrow()
        memberships.sellMembership(memberId, monthlyPlan()).getOrThrow()
        val vm = detailVm(memberId)
        vm.state.first { it.detail?.memberships?.isNotEmpty() == true }

        vm.checkIn()

        assertEquals(MemberDetailEvent.ShowMessage(UiMessage.CheckedIn("Ravi", MembershipStatus.ACTIVE, 1500)), vm.events.first())
        assertNull(vm.state.value.checkInPrompt)
        checkedIn(memberId)
    }

    @Test
    fun searchAsksFirstWithNoMembershipThenChecksInAnyway() = runTest {
        val memberId = members.addMember("Hamid").getOrThrow()
        val vm = AttendanceViewModel(attendance, members)
        vm.onQueryChange("Ham")
        val match = vm.state.first { it.matches.isNotEmpty() }.matches.single()

        vm.checkIn(match)

        assertEquals(CheckInPrompt(memberId, "Hamid", MembershipStatus.NONE), vm.state.first { it.checkInPrompt != null }.checkInPrompt)
        nobodyIn()

        vm.confirmCheckIn()

        assertEquals(UiMessage.CheckedIn("Hamid", MembershipStatus.NONE, 0), vm.messages.first())
        assertNull(vm.state.first { it.checkInPrompt == null }.checkInPrompt)
        checkedIn(memberId)
    }

    @Test
    fun searchAsksFirstWhenTheMembershipHasEnded() = runTest {
        val memberId = members.addMember("Asha").getOrThrow()
        sellEndedMembership(memberId)
        val vm = AttendanceViewModel(attendance, members)
        vm.onQueryChange("Asha")
        val match = vm.state.first { it.matches.isNotEmpty() }.matches.single()

        vm.checkIn(match)

        assertEquals(CheckInPrompt(memberId, "Asha", MembershipStatus.EXPIRED), vm.state.first { it.checkInPrompt != null }.checkInPrompt)
        nobodyIn()

        vm.dismissCheckInPrompt()
        assertNull(vm.state.first { it.checkInPrompt == null }.checkInPrompt)
        nobodyIn()
    }

    @Test
    fun searchChecksInActiveOwingAndPausedStraightAway() = runTest {
        val plan = monthlyPlan()
        val paidUp = members.addMember("Ravi").getOrThrow()
        memberships.sellMembership(paidUp, plan, firstPaymentAmount = 1500).getOrThrow()
        val owing = members.addMember("Sunil").getOrThrow()
        memberships.sellMembership(owing, plan).getOrThrow()
        val vm = AttendanceViewModel(attendance, members)

        vm.onQueryChange("Ravi")
        vm.checkIn(vm.state.first { it.matches.singleOrNull()?.name == "Ravi" }.matches.single())
        assertEquals(UiMessage.CheckedIn("Ravi", MembershipStatus.ACTIVE, 0), vm.messages.first())

        vm.onQueryChange("Sunil")
        vm.checkIn(vm.state.first { it.matches.singleOrNull()?.name == "Sunil" }.matches.single())
        assertEquals(UiMessage.CheckedIn("Sunil", MembershipStatus.ACTIVE, 1500), vm.messages.first())

        // Pausing needs the gym online, so the paused member comes as the online search would show them.
        val pausedId = members.addMember("Meera").getOrThrow()
        val paused = MemberSummary(pausedId, "Meera", null, null, false, LocalDate(2026, 12, 20), 0, MembershipStatus.ACTIVE, pausedUntil = LocalDate(2026, 11, 25))
        vm.checkIn(paused)
        assertEquals(UiMessage.CheckedIn("Meera", MembershipStatus.ACTIVE, 0, paused = true), vm.messages.first())

        assertNull(vm.state.value.checkInPrompt)
        assertEquals(setOf(paidUp, owing, pausedId), attendance.observeToday().first().mapTo(mutableSetOf()) { it.member.memberId })
    }
}
