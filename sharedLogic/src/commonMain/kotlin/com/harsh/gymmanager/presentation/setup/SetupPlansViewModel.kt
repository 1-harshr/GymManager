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

/** The plans most gyms sell, the list a new gym starts from. Their names come from the app's language. */
enum class PlanPreset(val durationValue: Int, val durationUnit: DurationUnit) {
    DAILY(1, DurationUnit.DAYS),
    WEEKLY(7, DurationUnit.DAYS),
    MONTHLY(1, DurationUnit.MONTHS),
    THREE_MONTHS(3, DurationUnit.MONTHS),
    SIX_MONTHS(6, DurationUnit.MONTHS),
    YEARLY(12, DurationUnit.MONTHS),
}

/** One plan in the list, starting from [PlanPreset]: its price to fill in, or ✕ to drop it. */
data class PlanRow(
    val id: Int,
    val name: String,
    val durationValue: Int,
    val durationUnit: DurationUnit,
    /** Starts empty: prices vary too much between gyms to guess. */
    val priceText: String = "",
    val priceError: UiMessage? = null,
    /** Already added, so trying again after a failure doesn't add it twice; it can't be removed then. */
    val saved: Boolean = false,
)

data class SetupPlansUiState(
    /** Still checking whether the gym has plans already. */
    val isLoading: Boolean = true,
    val rows: List<PlanRow> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: UiMessage? = null,
) {
    val planCount: Int get() = rows.size
}

sealed interface SetupPlansEvent {
    /** The plans are added, or the gym had some already: on to members. */
    data object Done : SetupPlansEvent
}

/**
 * First-time setup, step one: the plans the gym sells, starting from the usual ones in [PlanPreset]
 * named by [presetNames] in the app's language. [replay] offers them even when the gym has plans
 * already, for testing setup again.
 */
class SetupPlansViewModel(
    private val plans: PlanUseCases,
    presetNames: Map<PlanPreset, String>,
    replay: Boolean = false,
) : ViewModel() {
    private val _state = MutableStateFlow(
        SetupPlansUiState(
            rows = PlanPreset.entries.mapIndexed { i, preset ->
                PlanRow(i + 1, presetNames.getValue(preset), preset.durationValue, preset.durationUnit)
            },
        ),
    )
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

    fun onPriceChange(id: Int, value: String) = updateRow(id) { it.copy(priceText = value.filter(Char::isDigit), priceError = null) }

    /** Drops a plan they don't sell, unless it's already been added. */
    fun removeRow(id: Int) = _state.update { state -> state.copy(rows = state.rows.filterNot { it.id == id && !it.saved }, errorMessage = null) }

    fun save() {
        val current = _state.value
        if (current.isSaving || current.rows.isEmpty()) return
        val checked = current.rows.map { row ->
            if (!row.saved && parseRupees(row.priceText) == null) row.copy(priceError = UiMessage.EnterPrice) else row
        }
        if (checked.any { it.priceError != null }) {
            _state.update { it.copy(rows = checked) }
            return
        }
        _state.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            for (row in checked.filterNot { it.saved }) {
                val result = plans.addPlan(row.name, row.durationValue, row.durationUnit, parseRupees(row.priceText)!!)
                if (result.isFailure) {
                    val error = result.exceptionOrNull()!!.toUiMessage()
                    _state.update { it.copy(isSaving = false, errorMessage = error) }
                    return@launch
                }
                updateRow(row.id) { it.copy(saved = true) }
            }
            eventChannel.send(SetupPlansEvent.Done)
        }
    }

    private fun updateRow(id: Int, change: (PlanRow) -> PlanRow) = _state.update { state ->
        state.copy(rows = state.rows.map { if (it.id == id) change(it) else it }, errorMessage = null)
    }
}
