package com.harsh.gymmanager.ui.screens.signin

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.harsh.gymmanager.domain.repository.AuthRepository
import com.harsh.gymmanager.domain.repository.AuthState
import com.harsh.gymmanager.domain.repository.IdentityToken
import com.harsh.gymmanager.domain.repository.SignInProblem
import com.harsh.gymmanager.presentation.UiMessage
import com.harsh.gymmanager.presentation.signin.SignInUiState
import com.harsh.gymmanager.presentation.signin.SignInViewModel
import com.harsh.gymmanager.presentation.signin.EmailMode
import com.harsh.gymmanager.ui.theme.MyGymTheme
import kotlinx.coroutines.flow.MutableStateFlow

// Previews of the sign-in screen and its email step, for checking them in Android Studio's Design
// view without signing out. Nothing here talks to a server.

/** Signs nobody in; the previews only need a view model to hand the screen. */
private object NoAuth : AuthRepository {
    override val authState = MutableStateFlow<AuthState>(AuthState.SignedOut)
    override suspend fun sendPhoneCode(phone: String) = Unit
    override suspend fun verifyPhoneCode(phone: String, code: String) = Unit
    override suspend fun signInWithIdentity(token: IdentityToken) = Unit
    override suspend fun signInWithEmail(email: String, password: String) = Unit
    override suspend fun signUpWithEmail(email: String, password: String) = Unit
    override suspend fun signOut() = Unit
}

private val SIGN_IN = SignInUiState(usingEmail = true)
private val SIGN_IN_TYPED = SIGN_IN.copy(email = "owner@irontemple.in", password = "secret1")
private val SIGN_IN_WRONG = SIGN_IN_TYPED.copy(passwordError = UiMessage.SignInFailed(SignInProblem.WRONG_PASSWORD))
private val SIGN_IN_GAPS = SIGN_IN.copy(emailError = UiMessage.EnterEmail, passwordError = UiMessage.EnterPassword)
private val SIGN_UP = SIGN_IN.copy(emailMode = EmailMode.SIGN_UP)
private val SIGN_UP_TAKEN = SIGN_UP.copy(
    email = "owner@irontemple.in",
    password = "secret12",
    emailError = UiMessage.SignInFailed(SignInProblem.EMAIL_TAKEN),
)

@Composable
private fun StartPreview(dark: Boolean) {
    MyGymTheme(darkTheme = dark) {
        PhoneStep(SignInUiState(), SignInViewModel(NoAuth), onTryDemo = {})
    }
}

@Composable
private fun EmailPreview(state: SignInUiState, dark: Boolean) {
    MyGymTheme(darkTheme = dark) {
        EmailStep(state, SignInViewModel(NoAuth))
    }
}

@Preview(name = "Start · Continue with email · light", widthDp = 412, heightDp = 915)
@Composable
private fun StartLightPreview() = StartPreview(dark = false)

@Preview(name = "Start · Continue with email · dark", widthDp = 412, heightDp = 915)
@Composable
private fun StartDarkPreview() = StartPreview(dark = true)

@Preview(name = "Email · sign in · light", widthDp = 412, heightDp = 915)
@Composable
private fun EmailSignInPreview() = EmailPreview(SIGN_IN_TYPED, dark = false)

@Preview(name = "Email · sign in · dark", widthDp = 412, heightDp = 915)
@Composable
private fun EmailSignInDarkPreview() = EmailPreview(SIGN_IN_TYPED, dark = true)

@Preview(name = "Email · tapped with gaps", widthDp = 412, heightDp = 915)
@Composable
private fun EmailGapsPreview() = EmailPreview(SIGN_IN_GAPS, dark = false)

@Preview(name = "Email · wrong password", widthDp = 412, heightDp = 915)
@Composable
private fun EmailWrongPreview() = EmailPreview(SIGN_IN_WRONG, dark = false)

@Preview(name = "Email · create account", widthDp = 412, heightDp = 915)
@Composable
private fun EmailSignUpPreview() = EmailPreview(SIGN_UP, dark = false)

@Preview(name = "Email · create account, email taken", widthDp = 412, heightDp = 915)
@Composable
private fun EmailTakenPreview() = EmailPreview(SIGN_UP_TAKEN, dark = false)
