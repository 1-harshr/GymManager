package com.harsh.gymmanager.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.harsh.gymmanager.ui.theme.MyGymTheme

// Previews of "How will you use My Gym?", the first screen for an account with no gym.

@Composable
private fun ChoosePreview(dark: Boolean) {
    MyGymTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(MyGymTheme.colors.bg)) {
            ChooseStep(onChoose = {}, onSignOut = {})
        }
    }
}

@Preview(name = "Onboarding · light", widthDp = 412, heightDp = 915)
@Composable
private fun ChooseLightPreview() = ChoosePreview(dark = false)

@Preview(name = "Onboarding · dark", widthDp = 412, heightDp = 915)
@Composable
private fun ChooseDarkPreview() = ChoosePreview(dark = true)
