package com.harsh.gymmanager.presentation

import androidx.room.Room
import com.harsh.gymmanager.data.local.GymDatabase
import com.harsh.gymmanager.data.local.buildGymDatabase
import com.harsh.gymmanager.data.repository.MemberRepositoryImpl
import com.harsh.gymmanager.data.repository.MembershipRepositoryImpl
import com.harsh.gymmanager.data.repository.PaymentRepositoryImpl
import com.harsh.gymmanager.data.repository.PlanRepositoryImpl
import com.harsh.gymmanager.domain.MembershipStatus
import com.harsh.gymmanager.domain.ValidationError
import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.domain.model.PaymentMode
import com.harsh.gymmanager.domain.usecase.MemberFilter
import com.harsh.gymmanager.domain.usecase.MemberUseCases
import com.harsh.gymmanager.domain.usecase.MembershipUseCases
import com.harsh.gymmanager.domain.usecase.ObserveDashboardUseCase
import com.harsh.gymmanager.domain.usecase.ObserveMemberDetailUseCase
import com.harsh.gymmanager.domain.usecase.ObservePlanMembersUseCase
import com.harsh.gymmanager.domain.usecase.PaymentUseCases
import com.harsh.gymmanager.domain.usecase.PlanUseCases
import com.harsh.gymmanager.presentation.dashboard.DashboardViewModel
import com.harsh.gymmanager.presentation.memberdetail.MemberDetailEvent
import com.harsh.gymmanager.presentation.memberdetail.MemberDetailViewModel
import com.harsh.gymmanager.presentation.memberedit.MemberEditEvent
import com.harsh.gymmanager.presentation.memberedit.MemberEditViewModel
import com.harsh.gymmanager.presentation.members.MembersViewModel
import com.harsh.gymmanager.presentation.planedit.PlanEditEvent
import com.harsh.gymmanager.presentation.planedit.PlanEditViewModel
import com.harsh.gymmanager.presentation.planedit.PlanMembersViewModel
import com.harsh.gymmanager.presentation.sellmembership.SellMembershipEvent
import com.harsh.gymmanager.presentation.sellmembership.SellMembershipViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    private val today = LocalDate(2026, 11, 5)
    private val clock = object : Clock {
        override fun now() = Instant.parse("2026-11-05T10:00:00Z")
    }
    private val tz = TimeZone.UTC

    private lateinit var db: GymDatabase
    private lateinit var members: MemberUseCases
    private lateinit var plans: PlanUseCases
    private lateinit var memberships: MembershipUseCases
    private lateinit var payments: PaymentUseCases
    private lateinit var memberDetail: ObserveMemberDetailUseCase
    private lateinit var dashboard: ObserveDashboardUseCase
    private lateinit var planMembers: ObservePlanMembersUseCase

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = buildGymDatabase(Room.inMemoryDatabaseBuilder<GymDatabase>())
        val memberRepo = MemberRepositoryImpl(db.memberDao(), clock, tz)
        val membershipRepo = MembershipRepositoryImpl(db.membershipDao(), clock)
        val paymentRepo = PaymentRepositoryImpl(db.paymentDao(), clock)
        members = MemberUseCases(memberRepo, clock, tz)
        plans = PlanUseCases(PlanRepositoryImpl(db.planDao(), clock))
        memberships = MembershipUseCases(membershipRepo, clock, tz)
        payments = PaymentUseCases(paymentRepo, clock, tz)
        memberDetail = ObserveMemberDetailUseCase(memberRepo, membershipRepo, clock, tz)
        dashboard = ObserveDashboardUseCase(memberRepo, paymentRepo, clock, tz)
        planMembers = ObservePlanMembersUseCase(memberRepo, membershipRepo, clock, tz)
    }

    @AfterTest
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun monthlyPlanId() = plans.addPlan("Monthly", 1, DurationUnit.MONTHS, 1500).getOrThrow()

    @Test
    fun memberEditRequiresNameThenSaves() = runTest {
        val vm = MemberEditViewModel(null, members)
        vm.save()
        assertEquals(UiMessage.Invalid(ValidationError.NAME_REQUIRED), vm.state.value.nameError)

        vm.onNameChange("Ravi")
        assertNull(vm.state.value.nameError)
        vm.onPhoneChange("9876543210")
        vm.save()
        val saved = assertIs<MemberEditEvent.Saved>(vm.events.first())
        val member = members.observeMember(saved.memberId).first()!!
        assertEquals("9876543210", member.phone)
        assertEquals(today, member.joinedOn)
    }

    @Test
    fun memberEditLoadsAndUpdatesExisting() = runTest {
        val id = members.addMember("Ravi").getOrThrow()
        val vm = MemberEditViewModel(id, members)
        val loaded = vm.state.first { !it.isLoading }
        assertEquals("Ravi", loaded.form.name)

        vm.onNameChange("Ravi Kumar")
        vm.save()
        assertIs<MemberEditEvent.Saved>(vm.events.first())
        assertEquals("Ravi Kumar", members.observeMember(id).first()!!.name)
    }

    @Test
    fun planEditValidatesFields() = runTest {
        val vm = PlanEditViewModel(null, plans, planMembers)
        vm.onDurationChange("0")
        vm.onPriceChange("abc")
        vm.save()
        with(vm.state.value) {
            assertEquals(UiMessage.Invalid(ValidationError.PLAN_NAME_REQUIRED), nameError)
            assertEquals(UiMessage.EnterDuration, durationError)
            assertEquals(UiMessage.EnterPrice, priceError)
        }

        vm.onNameChange("Quarterly")
        vm.onDurationChange("3")
        vm.onPriceChange("₹4,000")
        vm.save()
        assertIs<PlanEditEvent.Saved>(vm.events.first())
        assertEquals(4000, plans.observePlans().first().single().defaultPrice)
    }

    @Test
    fun planEditCountsTheActiveMembersAndPlanMembersListsThem() = runTest {
        val planId = plans.addPlan("Monthly", 1, DurationUnit.MONTHS, 1000).getOrThrow()
        val plan = plans.getPlan(planId)!!
        val ravi = members.addMember("Ravi").getOrThrow()
        val asha = members.addMember("Asha").getOrThrow()
        memberships.sellMembership(ravi, plan).getOrThrow()
        memberships.sellMembership(asha, plan).getOrThrow()

        val vm = PlanEditViewModel(planId, plans, planMembers)
        assertEquals(2, vm.state.first { it.activeMembers != null }.activeMembers)
        assertNull(PlanEditViewModel(null, plans, planMembers).state.value.activeMembers)

        val list = PlanMembersViewModel(planId, plans, planMembers)
        val loaded = list.state.first { !it.isLoading }
        assertEquals("Monthly", loaded.planName)
        assertEquals(listOf("Asha", "Ravi"), loaded.items.map { it.member.name })
    }

    @Test
    fun sellMembershipPrefillsFromPlanAndValidatesAmounts() = runTest {
        monthlyPlanId()
        val memberId = members.addMember("Ravi").getOrThrow()
        val vm = SellMembershipViewModel(memberId, plans, memberships)
        val plan = vm.state.first { it.plans.isNotEmpty() }.plans.single()

        vm.onPlanSelect(plan)
        val prefilled = vm.state.first { it.selectedPlan != null }
        assertEquals(today, prefilled.startDate)
        assertEquals(LocalDate(2026, 12, 4), prefilled.endDate)
        assertEquals("1500", prefilled.priceText)

        vm.onStartDateChange(LocalDate(2026, 11, 10))
        assertEquals(LocalDate(2026, 12, 9), vm.state.value.endDate)

        vm.onDiscountChange("200")
        vm.onFirstPaymentChange("1400")
        vm.save()
        assertEquals(UiMessage.AmountPaidTooHigh(1300), vm.state.value.errorMessage)

        vm.onFirstPaymentChange("1000")
        vm.onPaymentModeChange(PaymentMode.UPI)
        assertEquals(300, vm.state.value.amountDueAfterPayment)
        vm.save()
        assertTrue(assertIs<SellMembershipEvent.Sold>(vm.events.first()).paidNow)

        val membership = memberships.observeMemberships(memberId).first().single()
        assertEquals(1300, membership.amountCharged)
        assertEquals(PaymentMode.UPI, membership.payments.single().mode)
    }

    @Test
    fun sellMembershipAdjustsDaysForThisSaleOnly() = runTest {
        monthlyPlanId()
        val memberId = members.addMember("Ravi").getOrThrow()
        val vm = SellMembershipViewModel(memberId, plans, memberships)
        vm.onPlanSelect(vm.state.first { it.plans.isNotEmpty() }.plans.single())
        val prefilled = vm.state.first { it.selectedPlan != null }
        assertEquals("30", prefilled.daysText)
        assertFalse(prefilled.isCustomised)

        vm.onDaysChange("45")
        assertEquals(LocalDate(2026, 12, 19), vm.state.value.endDate)
        assertTrue(vm.state.value.isCustomised)
        vm.onStartDateChange(LocalDate(2026, 11, 10))
        assertEquals(LocalDate(2026, 12, 24), vm.state.value.endDate, "a custom length survives moving the start")
        vm.onEndDateChange(LocalDate(2026, 11, 16))
        assertEquals("7", vm.state.value.daysText)

        vm.resetToPlan()
        assertEquals(LocalDate(2026, 12, 9), vm.state.value.endDate)
        assertFalse(vm.state.value.isCustomised)

        vm.onDaysChange("")
        vm.save()
        assertEquals(UiMessage.ChooseDates, vm.state.value.errorMessage)

        vm.onDaysChange("40")
        vm.onDiscountChange("300")
        vm.save()
        assertIs<SellMembershipEvent.Sold>(vm.events.first())
        val membership = memberships.observeMemberships(memberId).first().single()
        assertEquals("Monthly", membership.planName)
        assertEquals(LocalDate(2026, 12, 19), membership.endDate)
        assertEquals(1200, membership.amountCharged)
        assertEquals(1, plans.observePlans().first().size, "the plan itself is untouched")
    }

    @Test
    fun sellMembershipSelectsAPlanAddedMeanwhile() = runTest {
        monthlyPlanId()
        val memberId = members.addMember("Ravi").getOrThrow()
        val vm = SellMembershipViewModel(memberId, plans, memberships)
        vm.state.first { it.plans.isNotEmpty() }

        plans.addPlan("Festive 45 days", 45, DurationUnit.DAYS, 1800).getOrThrow()
        val selected = vm.state.first { it.selectedPlan != null }
        assertEquals("Festive 45 days", selected.selectedPlan?.name)
        assertEquals("45", selected.daysText)
    }

    @Test
    fun sellMembershipAssumesPaidInFullUntilTheOwnerSaysOtherwise() = runTest {
        monthlyPlanId()
        val memberId = members.addMember("Ravi").getOrThrow()
        val vm = SellMembershipViewModel(memberId, plans, memberships)
        assertFalse(vm.state.first { it.plans.isNotEmpty() }.hasChanges)

        vm.onPlanSelect(vm.state.value.plans.single())
        val prefilled = vm.state.first { it.selectedPlan != null }
        assertEquals("1500", prefilled.firstPaymentText)
        assertEquals(0, prefilled.amountDueAfterPayment)
        assertTrue(prefilled.hasChanges)

        vm.onDiscountChange("200")
        assertEquals("1300", vm.state.value.firstPaymentText, "follows the charge")

        vm.onFirstPaymentChange("")
        vm.onDiscountChange("300")
        assertEquals("", vm.state.value.firstPaymentText, "paying later stays paying later")
        assertEquals(1200, vm.state.value.amountDueAfterPayment)
    }

    @Test
    fun sellMembershipRejectsAnEndBeforeTheStart() = runTest {
        monthlyPlanId()
        val memberId = members.addMember("Ravi").getOrThrow()
        val vm = SellMembershipViewModel(memberId, plans, memberships)
        vm.onPlanSelect(vm.state.first { it.plans.isNotEmpty() }.plans.single())
        vm.state.first { it.selectedPlan != null }

        vm.onEndDateChange(LocalDate(2026, 10, 17))
        assertEquals("", vm.state.value.daysText, "never a negative length")
        vm.save()
        assertEquals(UiMessage.Invalid(ValidationError.END_BEFORE_START), vm.state.value.errorMessage)

        vm.onEndDateChange(LocalDate(2026, 11, 5))
        assertEquals("1", vm.state.value.daysText)
    }

    @Test
    fun sellMembershipSaysWhetherAnythingWasPaid() = runTest {
        monthlyPlanId()
        val memberId = members.addMember("Ravi").getOrThrow()
        val vm = SellMembershipViewModel(memberId, plans, memberships)
        vm.onPlanSelect(vm.state.first { it.plans.isNotEmpty() }.plans.single())
        vm.state.first { it.selectedPlan != null }

        vm.onFirstPaymentChange("")
        vm.save()
        val sold = assertIs<SellMembershipEvent.Sold>(vm.events.first())
        assertFalse(sold.paidNow, "pay later has no receipt to send")
    }

    @Test
    fun sellMembershipRenewsOnTheCurrentPlanWithoutCountingAsAChange() = runTest {
        val monthlyId = monthlyPlanId()
        plans.addPlan("Quarterly", 3, DurationUnit.MONTHS, 4000).getOrThrow()
        val memberId = members.addMember("Ravi").getOrThrow()
        memberships.sellMembership(memberId, plans.getPlan(monthlyId)!!, firstPaymentAmount = 1500).getOrThrow()

        val vm = SellMembershipViewModel(memberId, plans, memberships)
        val renewal = vm.state.first { it.selectedPlan != null }

        assertEquals("Monthly", renewal.selectedPlan?.name)
        assertTrue(renewal.isRenewal)
        assertEquals(LocalDate(2026, 12, 5), renewal.startDate, "continues from the current end")
        assertFalse(renewal.hasChanges)
    }

    @Test
    fun memberDetailRecordsAPaymentTakenEarlier() = runTest {
        val planId = monthlyPlanId()
        val memberId = members.addMember("Ravi").getOrThrow()
        val membershipId = memberships.sellMembership(memberId, plans.getPlan(planId)!!).getOrThrow()
        val vm = MemberDetailViewModel(memberId, memberDetail, members, memberships, payments, clock, tz)
        vm.state.first { it.detail != null }

        vm.openPaymentForm(membershipId)
        assertEquals(today, vm.state.value.paymentForm!!.paidOn)
        vm.onPaymentDateChange(LocalDate(2026, 11, 3))
        vm.submitPayment()
        assertIs<MemberDetailEvent.PaymentRecorded>(vm.events.first())

        assertEquals(LocalDate(2026, 11, 3), memberships.observeMemberships(memberId).first().single().payments.single().paidOn)
    }

    @Test
    fun memberDetailRecordsPartialPaymentAndRejectsOverpayment() = runTest {
        val planId = monthlyPlanId()
        val memberId = members.addMember("Ravi").getOrThrow()
        val plan = plans.getPlan(planId)!!
        val membershipId = memberships.sellMembership(memberId, plan, firstPaymentAmount = 500).getOrThrow()

        val vm = MemberDetailViewModel(memberId, memberDetail, members, memberships, payments)
        val loaded = vm.state.first { it.detail != null }
        assertEquals(MembershipStatus.ACTIVE, loaded.detail!!.status)
        assertEquals(1000, loaded.detail.totalDue)

        vm.openPaymentForm(membershipId)
        assertEquals("1000", vm.state.value.paymentForm!!.amountText)

        vm.onPaymentAmountChange("1001")
        vm.submitPayment()
        assertEquals(UiMessage.Overpayment(1000), vm.state.first { it.paymentForm?.error != null }.paymentForm!!.error)

        vm.onPaymentAmountChange("600")
        vm.submitPayment()
        assertIs<MemberDetailEvent.PaymentRecorded>(vm.events.first())
        assertEquals(MemberDetailEvent.ShowMessage(UiMessage.PaymentRecorded(600)), vm.events.first())
        val after = vm.state.first { it.detail?.totalDue == 400L }
        assertNull(after.paymentForm)
    }

    @Test
    fun membersSearchAndFilterAndDashboard() = runTest {
        val plan = plans.getPlan(monthlyPlanId())!!
        val ravi = members.addMember("Ravi", phone = "9876543210").getOrThrow()
        memberships.sellMembership(ravi, plan).getOrThrow()
        members.addMember("Asha")

        val vm = MembersViewModel(members)
        assertEquals(2, vm.state.first { !it.isLoading }.members.size)

        vm.onFilterChange(MemberFilter.WITH_DUES)
        assertEquals(listOf("Ravi"), vm.state.first { it.members.size == 1 }.members.map { it.name })

        vm.onFilterChange(MemberFilter.ALL)
        vm.onQueryChange("asha")
        // Results lag the typed query by the debounce, so wait for the results themselves.
        vm.state.first { it.members.map { m -> m.name } == listOf("Asha") }

        val board = DashboardViewModel(dashboard).state.first { !it.isLoading }.dashboard!!
        assertEquals(1, board.activeCount)
        assertEquals(1500, board.totalDue)
    }

    @Test
    fun membersSelectModeArchivesTickedMembersAndClears() = runTest {
        val ravi = members.addMember("Ravi").getOrThrow()
        val asha = members.addMember("Asha").getOrThrow()
        members.addMember("Mohit")
        val vm = MembersViewModel(members)
        vm.state.first { it.members.size == 3 }

        vm.toggleSelection(ravi)
        vm.toggleSelection(asha)
        assertEquals(setOf(ravi, asha), vm.state.first { it.selectedIds.size == 2 }.selectedIds)
        vm.toggleSelection(asha)
        vm.toggleSelection(asha)

        vm.archiveSelected()
        assertEquals(UiMessage.MembersArchived(2), vm.messages.first())
        val after = vm.state.first { it.members.size == 1 }
        assertEquals(listOf("Mohit"), after.members.map { it.name })
        assertEquals(false, after.isSelecting)

        vm.selectAll()
        assertEquals(1, vm.state.first { it.isSelecting }.selectedIds.size)
        vm.onFilterChange(MemberFilter.ARCHIVED)
        assertEquals(false, vm.state.first { it.filter == MemberFilter.ARCHIVED }.isSelecting)
    }
}
