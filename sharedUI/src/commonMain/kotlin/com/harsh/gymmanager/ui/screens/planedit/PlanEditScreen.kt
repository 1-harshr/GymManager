package com.harsh.gymmanager.ui.screens.planedit

import androidx.compose.ui.text.input.ImeAction
import com.harsh.gymmanager.ui.format.durationLabel
import com.harsh.gymmanager.domain.suggestions.PLAN_LENGTHS
import com.harsh.gymmanager.ui.components.LoadingMark
import com.harsh.gymmanager.ui.components.SuggestionChips
import com.harsh.gymmanager.ui.components.WarningNote
import com.harsh.gymmanager.ui.components.rememberDiscardGuard
import gymmanager.sharedui.generated.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.harsh.gymmanager.ui.components.MyGymCard
import com.harsh.gymmanager.ui.icons.MyGymIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harsh.gymmanager.LocalAppDependencies
import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.presentation.planedit.PlanEditEvent
import com.harsh.gymmanager.presentation.planedit.PlanEditUiState
import com.harsh.gymmanager.presentation.planedit.PlanEditViewModel
import com.harsh.gymmanager.ui.components.MyGymButton
import com.harsh.gymmanager.ui.components.MyGymTextField
import com.harsh.gymmanager.ui.components.PushedHeader
import com.harsh.gymmanager.ui.components.SegmentedControl
import com.harsh.gymmanager.ui.format.asString
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import com.harsh.gymmanager.ui.theme.screenGutter

/** Adds a plan when [planId] is null. */
@Composable
fun PlanEditScreen(planId: String?, onBack: () -> Unit, onSaved: () -> Unit, onOpenActiveMembers: (String) -> Unit) {
    val deps = LocalAppDependencies.current
    val vm = viewModel(key = "plan-edit-$planId") { PlanEditViewModel(planId, deps.planUseCases, deps.observePlanMembers) }
    val state by vm.state.collectAsStateWithLifecycle()
    val back = rememberDiscardGuard(state.hasChanges, onBack)

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                PlanEditEvent.Saved -> onSaved()
                PlanEditEvent.NotFound -> onBack()
            }
        }
    }

    PlanEditContent(
        state, back,
        onNameChange = vm::onNameChange,
        onDurationChange = vm::onDurationChange,
        onDurationUnitChange = vm::onDurationUnitChange,
        onPriceChange = vm::onPriceChange,
        onSave = vm::save,
        onOpenActiveMembers = { planId?.let(onOpenActiveMembers) },
    )
}

/** The form itself, apart from the view model, so previews can show it in any state. */
@Composable
internal fun PlanEditContent(
    state: PlanEditUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onDurationUnitChange: (DurationUnit) -> Unit,
    onPriceChange: (String) -> Unit,
    onSave: () -> Unit,
    onOpenActiveMembers: () -> Unit,
) {
    Column(Modifier.fillMaxSize().imePadding()) {
        PushedHeader(if (state.isEditing) stringResource(Res.string.edit_plan) else stringResource(Res.string.new_plan), onBack)
        if (state.isLoading) LoadingMark(Modifier.weight(1f)) else Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).screenGutter(),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.lg),
        ) {
            MyGymTextField(
                state.name, onNameChange, stringResource(Res.string.plan_name),
                error = state.nameError?.asString(), placeholder = stringResource(Res.string.plan_name_hint), capitalization = KeyboardCapitalization.Words,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md), verticalAlignment = Alignment.Bottom) {
                MyGymTextField(
                    state.durationText, onDurationChange, stringResource(Res.string.plan_length),
                    Modifier.weight(1f), error = state.durationError?.asString(), keyboardType = KeyboardType.Number,
                )
                SegmentedControl(
                    listOf(DurationUnit.DAYS, DurationUnit.MONTHS), state.durationUnit,
                    { it?.let(onDurationUnitChange) },
                    { if (it == DurationUnit.DAYS) stringResource(Res.string.unit_days) else stringResource(Res.string.unit_months) },
                    Modifier.weight(1.2f).padding(bottom = if (state.durationError != null) 24.dp else 6.dp),
                )
            }
            val lengths = PLAN_LENGTHS.filterNot { (value, unit) -> state.durationText == value.toString() && state.durationUnit == unit }
            SuggestionChips(
                lengths.map { (value, unit) -> durationLabel(value, unit) },
                onPick = { i ->
                    val (value, unit) = lengths[i]
                    onDurationChange(value.toString())
                    onDurationUnitChange(unit)
                },
                singleRow = true,
            )
            MyGymTextField(
                state.priceText, onPriceChange, stringResource(Res.string.price),
                error = state.priceError?.asString(), prefix = "₹", keyboardType = KeyboardType.Number, imeAction = ImeAction.Done,
            )
            if (state.isEditing) {
                // Nothing until counted, so it never shows a number that's about to change.
                state.activeMembers?.let { ActiveMembersRow(it, onOpenActiveMembers) }
                WarningNote(stringResource(Res.string.plan_edit_note))
            }
        }
        // Next to the button, not at the end of the form, so a failed save is never off screen.
        state.errorMessage?.let {
            Text(
                it.asString(),
                Modifier.fillMaxWidth().screenGutter().padding(top = MyGymSpace.sm),
                style = MyGymTheme.typography.caption,
                color = MyGymTheme.colors.statusDue,
                textAlign = TextAlign.Center,
            )
        }
        MyGymButton(
            if (state.isSaving) stringResource(Res.string.saving) else if (state.isEditing) stringResource(Res.string.save_changes) else stringResource(Res.string.add_plan),
            onSave,
            Modifier.fillMaxWidth().screenGutter().navigationBarsPadding().padding(vertical = MyGymSpace.md),
            enabled = !state.isSaving && !state.isLoading,
        )
    }
}

/** "12 active members ›", opening who they are; "No active members" can't be tapped. */
@Composable
private fun ActiveMembersRow(count: Int, onClick: () -> Unit) {
    val colors = MyGymTheme.colors
    MyGymCard(onClick = if (count > 0) onClick else null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md)) {
            Icon(MyGymIcons.Users, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp))
            if (count > 0) {
                Text(pluralStringResource(Res.plurals.plan_active_members, count, count), Modifier.weight(1f), style = MyGymTheme.typography.bodyStrong)
                Icon(MyGymIcons.ChevronRight, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp))
            } else {
                Text(stringResource(Res.string.plan_no_active_members), Modifier.weight(1f), style = MyGymTheme.typography.body, color = colors.inkMuted)
            }
        }
    }
}
