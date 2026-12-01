package com.harsh.gymmanager.presentation.planedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harsh.gymmanager.domain.usecase.ObservePlanMembersUseCase
import com.harsh.gymmanager.domain.usecase.PlanMember
import com.harsh.gymmanager.domain.usecase.PlanUseCases
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

data class PlanMembersUiState(
    val isLoading: Boolean = true,
    /** The plan's name, once read; null if it's gone. */
    val planName: String? = null,
    /** Sorted by name. */
    val items: List<PlanMember> = emptyList(),
)

/** The members active on plan [planId], each a tap from their page. */
class PlanMembersViewModel(
    planId: String,
    planUseCases: PlanUseCases,
    observePlanMembers: ObservePlanMembersUseCase,
) : ViewModel() {
    val state: StateFlow<PlanMembersUiState> =
        combine(flow { emit(planUseCases.getPlan(planId)?.name) }, observePlanMembers(planId)) { name, members ->
            PlanMembersUiState(isLoading = false, planName = name, items = members)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanMembersUiState())
}
