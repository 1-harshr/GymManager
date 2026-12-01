package com.harsh.gymmanager.presentation

import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.domain.model.Plan
import com.harsh.gymmanager.domain.repository.PlanRepository
import com.harsh.gymmanager.domain.usecase.PlanUseCases
import com.harsh.gymmanager.presentation.setup.PlanPreset
import com.harsh.gymmanager.presentation.setup.SetupPlansViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SetupPlansViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = FakePlans()
    private val names = mapOf(
        PlanPreset.DAILY to "Daily",
        PlanPreset.WEEKLY to "Weekly",
        PlanPreset.MONTHLY to "Monthly",
        PlanPreset.THREE_MONTHS to "3 months",
        PlanPreset.SIX_MONTHS to "6 months",
        PlanPreset.YEARLY to "Yearly",
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun newVm() = SetupPlansViewModel(PlanUseCases(repo), names)

    @Test
    fun startsWithTheUsualPlansUnpriced() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()

        val rows = vm.state.value.rows
        assertEquals(listOf("Daily", "Weekly", "Monthly", "3 months", "6 months", "Yearly"), rows.map { it.name })
        assertEquals(
            listOf(1 to DurationUnit.DAYS, 7 to DurationUnit.DAYS, 1 to DurationUnit.MONTHS, 3 to DurationUnit.MONTHS, 6 to DurationUnit.MONTHS, 12 to DurationUnit.MONTHS),
            rows.map { it.durationValue to it.durationUnit },
        )
        assertTrue(rows.all { it.priceText.isEmpty() })
    }

    @Test
    fun aRemovedPlanLeavesTheListAndTheCount() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()

        vm.removeRow(vm.state.value.rows[0].id)

        assertEquals(listOf("Weekly", "Monthly", "3 months", "6 months", "Yearly"), vm.state.value.rows.map { it.name })
        assertEquals(5, vm.state.value.planCount)
    }

    @Test
    fun aMissingPriceIsMarkedAndNothingSaves() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()
        vm.state.value.rows.dropLast(1).forEach { vm.onPriceChange(it.id, "1000") }

        vm.save()
        advanceUntilIdle()

        assertEquals(UiMessage.EnterPrice, vm.state.value.rows.last().priceError)
        assertTrue(repo.added.isEmpty())
    }

    @Test
    fun savingAddsWhatsLeftWithItsPrices() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()
        val rows = vm.state.value.rows
        rows.filterNot { it.name == "Monthly" || it.name == "3 months" }.forEach { vm.removeRow(it.id) }
        vm.onPriceChange(rows.first { it.name == "Monthly" }.id, "1,000")
        vm.onPriceChange(rows.first { it.name == "3 months" }.id, "2700")

        vm.save()
        advanceUntilIdle()

        assertEquals(
            listOf(Triple("Monthly", 1, 1000L), Triple("3 months", 3, 2700L)),
            repo.added.map { Triple(it.name, it.durationValue, it.defaultPrice) },
        )
    }

    private class FakePlans : PlanRepository {
        val added = mutableListOf<Plan>()
        override fun observeActivePlans(): Flow<List<Plan>> = MutableStateFlow(emptyList())
        override fun observeAllPlans(): Flow<List<Plan>> = MutableStateFlow(emptyList())
        override suspend fun getPlan(id: String): Plan? = null
        override suspend fun addPlan(plan: Plan): String {
            added += plan
            return added.size.toString()
        }
        override suspend fun updatePlan(plan: Plan) = Unit
        override suspend fun archivePlan(id: String) = Unit
        override suspend fun restorePlan(id: String) = Unit
        override suspend fun archivePlans(ids: List<String>): Int = 0
        override suspend fun restorePlans(ids: List<String>): Int = 0
    }
}
