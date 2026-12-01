package com.harsh.gymmanager.ui.screens.planedit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.presentation.planedit.PlanEditUiState
import com.harsh.gymmanager.ui.theme.MyGymTheme

// Previews of the plan form, for checking the duration row and its chips in Android Studio's
// Design view. A plan on one of the suggested lengths shows five chips; any other length shows all six.

private val ON_A_SUGGESTION = PlanEditUiState(isEditing = true, isLoading = false, name = "Monthly", durationText = "1", priceText = "1000")
private val WITH_MEMBERS = ON_A_SUGGESTION.copy(activeMembers = 12)
private val NO_MEMBERS = ON_A_SUGGESTION.copy(activeMembers = 0)
private val OFF_THE_SUGGESTIONS = ON_A_SUGGESTION.copy(name = "Two months", durationText = "2", durationUnit = DurationUnit.MONTHS, priceText = "1900")

@Composable
internal fun PlanEditPreview(state: PlanEditUiState, dark: Boolean) {
    MyGymTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(MyGymTheme.colors.bg)) {
            PlanEditContent(state, onBack = {}, onNameChange = {}, onDurationChange = {}, onDurationUnitChange = {}, onPriceChange = {}, onSave = {}, onOpenActiveMembers = {})
        }
    }
}

@Preview(name = "Five chips · dark · 412dp", widthDp = 412, heightDp = 915)
@Composable
private fun FiveChipsDarkPreview() = PlanEditPreview(ON_A_SUGGESTION, dark = true)

@Preview(name = "Five chips · light · 412dp", widthDp = 412, heightDp = 915)
@Composable
private fun FiveChipsLightPreview() = PlanEditPreview(ON_A_SUGGESTION, dark = false)

@Preview(name = "Six chips · dark · 412dp", widthDp = 412, heightDp = 915)
@Composable
private fun SixChipsDarkPreview() = PlanEditPreview(OFF_THE_SUGGESTIONS, dark = true)

@Preview(name = "Six chips · dark · 360dp", widthDp = 360, heightDp = 800)
@Composable
private fun SixChipsNarrowPreview() = PlanEditPreview(OFF_THE_SUGGESTIONS, dark = true)

@Preview(name = "12 active members · dark · 412dp", widthDp = 412, heightDp = 915)
@Composable
private fun ActiveMembersDarkPreview() = PlanEditPreview(WITH_MEMBERS, dark = true)

@Preview(name = "12 active members · light · 412dp", widthDp = 412, heightDp = 915)
@Composable
private fun ActiveMembersLightPreview() = PlanEditPreview(WITH_MEMBERS, dark = false)

@Preview(name = "No active members · dark · 412dp", widthDp = 412, heightDp = 915)
@Composable
private fun NoActiveMembersDarkPreview() = PlanEditPreview(NO_MEMBERS, dark = true)
