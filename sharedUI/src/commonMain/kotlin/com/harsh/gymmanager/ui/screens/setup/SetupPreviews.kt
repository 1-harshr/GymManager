package com.harsh.gymmanager.ui.screens.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.presentation.UiMessage
import com.harsh.gymmanager.presentation.setup.PlanRow
import com.harsh.gymmanager.presentation.setup.SetupPlansUiState
import com.harsh.gymmanager.ui.theme.MyGymTheme

// Previews of setup's steps ("What do you sell?" and "Bring in your members"), for checking their
// layout in Android Studio's Design view without walking through setup on a phone.

/** As a new gym first sees it: the usual plans, no prices yet. */
private val PLANS_FRESH = SetupPlansUiState(
    isLoading = false,
    rows = listOf(
        PlanRow(5, "Daily", 1, DurationUnit.DAYS),
        PlanRow(6, "Weekly", 7, DurationUnit.DAYS),
        PlanRow(1, "Monthly", 1, DurationUnit.MONTHS),
        PlanRow(2, "3 months", 3, DurationUnit.MONTHS),
        PlanRow(3, "6 months", 6, DurationUnit.MONTHS),
        PlanRow(4, "Yearly", 12, DurationUnit.MONTHS),
    ),
)

/** Half way: three prices in, Daily and 6 months removed. */
private val PLANS_TYPING = PLANS_FRESH.copy(
    rows = listOf(
        PlanRow(6, "Weekly", 7, DurationUnit.DAYS, priceText = "300"),
        PlanRow(1, "Monthly", 1, DurationUnit.MONTHS, priceText = "1000"),
        PlanRow(2, "3 months", 3, DurationUnit.MONTHS, priceText = "2700"),
        PlanRow(4, "Yearly", 12, DurationUnit.MONTHS),
    ),
)

/** Tapped Add with a price missing. */
private val PLANS_MISSING = PLANS_TYPING.copy(
    rows = PLANS_TYPING.rows.map { if (it.id == 4) it.copy(priceError = UiMessage.EnterPrice) else it },
)

@Composable
private fun PlansStepPreview(state: SetupPlansUiState, dark: Boolean) {
    MyGymTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(MyGymTheme.colors.bg)) {
            SetupPlansContent(state, onBack = null, onSkip = {})
        }
    }
}

@Preview(name = "Plans step · fresh · dark", widthDp = 412, heightDp = 915)
@Composable
private fun PlansFreshDarkPreview() = PlansStepPreview(PLANS_FRESH, dark = true)

@Preview(name = "Plans step · fresh · light", widthDp = 412, heightDp = 915)
@Composable
private fun PlansFreshLightPreview() = PlansStepPreview(PLANS_FRESH, dark = false)

@Preview(name = "Plans step · typing prices · dark", widthDp = 412, heightDp = 915)
@Composable
private fun PlansTypingDarkPreview() = PlansStepPreview(PLANS_TYPING, dark = true)

@Preview(name = "Plans step · price missing · dark", widthDp = 412, heightDp = 915)
@Composable
private fun PlansMissingDarkPreview() = PlansStepPreview(PLANS_MISSING, dark = true)

@Preview(name = "Plans step · 360dp · dark", widthDp = 360, heightDp = 800)
@Composable
private fun PlansNarrowPreview() = PlansStepPreview(PLANS_FRESH, dark = true)

@Composable
private fun MembersStepPreview(dark: Boolean) {
    MyGymTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(MyGymTheme.colors.bg)) {
            SetupMembersScreen(onImport = {}, onLater = {}, onBack = {})
        }
    }
}

@Preview(name = "Members step · light", widthDp = 412, heightDp = 915)
@Composable
private fun MembersStepLightPreview() = MembersStepPreview(dark = false)

@Preview(name = "Members step · dark", widthDp = 412, heightDp = 915)
@Composable
private fun MembersStepDarkPreview() = MembersStepPreview(dark = true)
