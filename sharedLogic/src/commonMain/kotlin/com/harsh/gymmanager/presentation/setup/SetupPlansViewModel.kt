package com.harsh.gymmanager.presentation.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.domain.usecase.PlanUseCases
import com.harsh.gymmanager.presentation.UiMessage
import com.harsh.gymmanager.presentation.parseRupees
import com.harsh.gymmanager.presentation.toUiMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The plans most gyms sell, offered when a new gym is set up. Their names come from the app's language. */
enum class PlanPreset(val durationValue: Int, val durationUnit: DurationUnit, val pickedAtFirst: Boolean) {
    MONTHLY(1, DurationUnit.MONTHS, true),
    THREE_MONTHS(3, DurationUnit.MONTHS, true),
    SIX_MONTHS(6, DurationUnit.MONTHS, true),
    YEARLY(12, DurationUnit.MONTHS, true),
    TRIAL(1, DurationUnit.DAYS, false),
}

data class PresetRow(
    val preset: PlanPreset,
    val picked: Boolean = preset.pickedAtFirst,
    /** Starts empty: prices vary too much between gyms to guess. */
    val priceText: String = "",
    val priceError: UiMessage? = null,
    /** Already added, so trying again after a failure doesn't add it twice. */
    val saved: Boolean = false,
)

data class SetupPlansUiState(
    /** Still checking whether the gym has plans already. */
    val isLoading: Boolean = true,
    val rows: List<PresetRow> = PlanPreset.entries.map { PresetRow(it) },
    val isSaving: Boolean = false,
    val errorMessage: UiMessage? = null,
) {
    val pickedCount: Int get() = rows.count { it.picked }
}

sealed interface SetupPlansEvent {
    /** The plans are added, or the gym had some already: on to members. */
    data object Done : SetupPlansEvent
}

/**
 * First-time setup, step one: pick from [PlanPreset] and price them. [replay] offers the presets
 * even when the gym has plans already, for testing setup again.
 */
class SetupPlansViewModel(private val plans: PlanUseCases, replay: Boolean = false) : ViewModel() {
    private val _state = MutableStateFlow(SetupPlansUiState())
    val state: StateFlow<SetupPlansUiState> = _state.asStateFlow()

    private val eventChannel = Channel<SetupPlansEvent>(Channel.BUFFERED)
    val events: Flow<SetupPlansEvent> = eventChannel.receiveAsFlow()

    init {
        // Coming back to setup after adding plans goes straight on to members.
        viewModelScope.launch {
            val existing = if (replay) emptyList() else runCatching { plans.observePlans().first() }.getOrDefault(emptyList())
            if (existing.isNotEmpty()) eventChannel.send(SetupPlansEvent.Done) else _state.update { it.copy(isLoading = false) }
        }
    }

    fun onPickedChange(preset: PlanPreset, picked: Boolean) = updateRow(preset) { it.copy(picked = picked, priceError = null) }

    /** Typing a price picks the plan too. */
    fun onPriceChange(preset: PlanPreset, value: String) = updateRow(preset) {
        it.copy(priceText = value.filter(Char::isDigit), picked = true, priceError = null)
    }

    /** [names] gives each preset's name in the app's language. */
    fun save(names: Map<PlanPreset, String>) {
        val current = _state.value
        if (current.isSaving || current.pickedCount == 0) return
        val checked = current.rows.map { row ->
            if (row.picked && !row.saved && parseRupees(row.priceText) == null) row.copy(priceError = UiMessage.EnterPrice) else row
        }
        if (checked.any { it.priceError != null }) {
            _state.update { it.copy(rows = checked) }
            return
        }
        _state.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            for (row in checked.filter { it.picked && !it.saved }) {
                val preset = row.preset
                val result = plans.addPlan(
                    names.getValue(preset), preset.durationValue, preset.durationUnit, parseRupees(row.priceText)!!,
                )
                if (result.isFailure) {
                    val error = result.exceptionOrNull()!!.toUiMessage()
                    _state.update { it.copy(isSaving = false, errorMessage = error) }
                    return@launch
                }
                updateRow(preset) { it.copy(saved = true) }
            }
            eventChannel.send(SetupPlansEvent.Done)
        }
    }

    private fun updateRow(preset: PlanPreset, change: (PresetRow) -> PresetRow) = _state.update { state ->
        state.copy(rows = state.rows.map { if (it.preset == preset) change(it) else it }, errorMessage = null)
    }
}
