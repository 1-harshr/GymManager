package com.harsh.gymmanager.ui.screens.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.harsh.gymmanager.ui.theme.MyGymTheme

// Previews of setup's "Bring in your members" step, for checking its layout in Android Studio's
// Design view without walking through setup on a phone.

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
