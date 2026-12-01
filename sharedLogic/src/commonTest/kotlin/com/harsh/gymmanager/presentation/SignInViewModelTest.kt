package com.harsh.gymmanager.presentation

import com.harsh.gymmanager.domain.repository.AuthRepository
import com.harsh.gymmanager.domain.repository.AuthState
import com.harsh.gymmanager.domain.repository.IdentityProvider
import com.harsh.gymmanager.domain.repository.IdentityToken
import com.harsh.gymmanager.domain.repository.SignInException
import com.harsh.gymmanager.domain.repository.SignInProblem
import com.harsh.gymmanager.presentation.signin.RESEND_WAIT_SECONDS
import com.harsh.gymmanager.presentation.signin.SignInViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private class FakeAuth : AuthRepository {
        override val authState = MutableStateFlow<AuthState>(AuthState.SignedOut)
        val codesSent = mutableListOf<String>()
        val verified = mutableListOf<Pair<String, String>>()
        var failSend: SignInProblem? = null
        var failVerify: SignInProblem? = null

        override suspend fun sendPhoneCode(phone: String) {
            failSend?.let { throw SignInException(it) }
            codesSent += phone
        }

        override suspend fun verifyPhoneCode(phone: String, code: String) {
            failVerify?.let { throw SignInException(it) }
            verified += phone to code
        }

        val identities = mutableListOf<IdentityToken>()
        var failIdentity: SignInProblem? = null

        override suspend fun signInWithIdentity(token: IdentityToken) {
            failIdentity?.let { throw SignInException(it) }
            identities += token
        }

        val emailSignIns = mutableListOf<Pair<String, String>>()
        val emailSignUps = mutableListOf<Pair<String, String>>()
        var failEmail: SignInProblem? = null

        override suspend fun signInWithEmail(email: String, password: String) {
            failEmail?.let { throw SignInException(it) }
            emailSignIns += email to password
        }

        override suspend fun signUpWithEmail(email: String, password: String) {
            failEmail?.let { throw SignInException(it) }
            emailSignUps += email to password
        }

        override suspend fun signOut() = Unit
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun aShortNumberIsNotSent() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        vm.onPhoneChange("98765")
        vm.sendCode()
        runCurrent()
        assertEquals(UiMessage.EnterPhone, vm.state.value.phoneError)
        assertTrue(auth.codesSent.isEmpty())
    }

    @Test
    fun pastedNumbersLoseTheirCountryCodeOrLeadingZero() {
        val vm = SignInViewModel(FakeAuth())
        vm.onPhoneChange("+91 98765 43210")
        assertEquals("9876543210", vm.state.value.phone)
        vm.onPhoneChange("09876543210")
        assertEquals("9876543210", vm.state.value.phone)
        vm.onPhoneChange("98765-432109")
        assertEquals("9876543210", vm.state.value.phone)
    }

    @Test
    fun sendingTheCodeMovesOnAndStartsTheResendWait() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        vm.onPhoneChange("9000000001")
        vm.sendCode()
        runCurrent()
        assertEquals(listOf("+919000000001"), auth.codesSent)
        assertTrue(vm.state.value.awaitingCode)
        assertEquals(RESEND_WAIT_SECONDS, vm.state.value.resendInSeconds)

        vm.resendCode()
        runCurrent()
        assertEquals(1, auth.codesSent.size, "can't resend during the wait")

        advanceTimeBy(RESEND_WAIT_SECONDS * 1000L + 1)
        assertEquals(0, vm.state.value.resendInSeconds)
        vm.resendCode()
        runCurrent()
        assertEquals(2, auth.codesSent.size)
    }

    @Test
    fun theSixthDigitVerifiesTheCode() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        vm.onPhoneChange("9000000001")
        vm.sendCode()
        runCurrent()
        vm.onCodeChange("12345")
        runCurrent()
        assertTrue(auth.verified.isEmpty())
        vm.onCodeChange("123456")
        runCurrent()
        assertEquals(listOf("+919000000001" to "123456"), auth.verified)
    }

    @Test
    fun aWrongCodeIsClearedWithAReason() = runTest(dispatcher) {
        val auth = FakeAuth().apply { failVerify = SignInProblem.WRONG_CODE }
        val vm = SignInViewModel(auth)
        vm.onPhoneChange("9000000001")
        vm.sendCode()
        runCurrent()
        vm.onCodeChange("000000")
        runCurrent()
        val state = vm.state.value
        assertEquals(UiMessage.SignInFailed(SignInProblem.WRONG_CODE), state.codeError)
        assertEquals("", state.code)
        assertFalse(state.isBusy)
    }

    @Test
    fun noConnectionIsShownOnTheNumber() = runTest(dispatcher) {
        val vm = SignInViewModel(FakeAuth().apply { failSend = SignInProblem.NO_CONNECTION })
        vm.onPhoneChange("9000000001")
        vm.sendCode()
        runCurrent()
        assertEquals(UiMessage.SignInFailed(SignInProblem.NO_CONNECTION), vm.state.value.phoneError)
        assertFalse(vm.state.value.awaitingCode)
    }

    @Test
    fun changingTheNumberGoesBackAndStopsTheWait() = runTest(dispatcher) {
        val vm = SignInViewModel(FakeAuth())
        vm.onPhoneChange("9000000001")
        vm.sendCode()
        runCurrent()
        vm.changeNumber()
        assertFalse(vm.state.value.awaitingCode)
        assertEquals(0, vm.state.value.resendInSeconds)
        assertNull(vm.state.value.codeError)
        assertEquals("9000000001", vm.state.value.phone)
    }

    @Test
    fun signsInWithWhatGoogleVouchedFor() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        val token = IdentityToken(IdentityProvider.GOOGLE, idToken = "id", nonce = "n")
        vm.signInWith(IdentityProvider.GOOGLE) { token }
        assertEquals(IdentityProvider.GOOGLE, vm.state.value.signingInWith)
        runCurrent()
        assertEquals(listOf(token), auth.identities)
        assertTrue(vm.state.value.isBusy)
    }

    @Test
    fun backingOutOfTheSheetIsNotAnError() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        vm.signInWith(IdentityProvider.APPLE) { null }
        runCurrent()
        assertTrue(auth.identities.isEmpty())
        assertFalse(vm.state.value.isBusy)
        assertNull(vm.state.value.signingInWith)
        assertNull(vm.state.value.identityError)
    }

    @Test
    fun aRejectedIdentityIsExplained() = runTest(dispatcher) {
        val auth = FakeAuth().apply { failIdentity = SignInProblem.IDENTITY_REJECTED }
        val vm = SignInViewModel(auth)
        vm.signInWith(IdentityProvider.GOOGLE) { IdentityToken(IdentityProvider.GOOGLE, "id", "n") }
        runCurrent()
        assertFalse(vm.state.value.isBusy)
        assertEquals(UiMessage.SignInFailed(SignInProblem.IDENTITY_REJECTED), vm.state.value.identityError)
    }

    @Test
    fun emailSignInSendsWhatWasTyped() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        vm.openEmail()
        vm.onEmailChange(" owner@gym.in ")
        vm.onPasswordChange("secret1")
        vm.submitEmail()
        runCurrent()
        assertEquals(listOf("owner@gym.in" to "secret1"), auth.emailSignIns)
        assertTrue(auth.emailSignUps.isEmpty())
    }

    @Test
    fun aBadEmailOrMissingPasswordIsCaughtBeforeAsking() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        vm.openEmail()
        vm.onEmailChange("owner@gym")
        vm.submitEmail()
        runCurrent()
        assertEquals(UiMessage.EnterEmail, vm.state.value.emailError)
        assertEquals(UiMessage.EnterPassword, vm.state.value.passwordError)
        assertTrue(auth.emailSignIns.isEmpty())
    }

    @Test
    fun aNewAccountNeedsALongEnoughPassword() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        vm.openEmail()
        vm.switchEmailMode()
        vm.onEmailChange("new@gym.in")
        vm.onPasswordChange("12345")
        vm.submitEmail()
        runCurrent()
        assertEquals(UiMessage.SignInFailed(SignInProblem.WEAK_PASSWORD), vm.state.value.passwordError)
        assertTrue(auth.emailSignUps.isEmpty())

        vm.onPasswordChange("123456")
        vm.submitEmail()
        runCurrent()
        assertEquals(listOf("new@gym.in" to "123456"), auth.emailSignUps)
    }

    @Test
    fun serverRefusalsLandOnTheRightField() = runTest(dispatcher) {
        val auth = FakeAuth()
        val vm = SignInViewModel(auth)
        vm.openEmail()
        vm.onEmailChange("owner@gym.in")
        vm.onPasswordChange("wrong-one")

        auth.failEmail = SignInProblem.WRONG_PASSWORD
        vm.submitEmail()
        runCurrent()
        assertEquals(UiMessage.SignInFailed(SignInProblem.WRONG_PASSWORD), vm.state.value.passwordError)
        assertFalse(vm.state.value.isBusy)

        vm.switchEmailMode()
        auth.failEmail = SignInProblem.EMAIL_TAKEN
        vm.submitEmail()
        runCurrent()
        assertEquals(UiMessage.SignInFailed(SignInProblem.EMAIL_TAKEN), vm.state.value.emailError)

        auth.failEmail = SignInProblem.NO_CONNECTION
        vm.submitEmail()
        runCurrent()
        assertEquals(UiMessage.SignInFailed(SignInProblem.NO_CONNECTION), vm.state.value.emailFormError)
    }

    @Test
    fun switchingModesKeepsWhatsTypedAndClosingClearsErrors() {
        val vm = SignInViewModel(FakeAuth())
        vm.openEmail()
        vm.onEmailChange("owner@gym.in")
        vm.onPasswordChange("secret1")
        vm.switchEmailMode()
        assertEquals("owner@gym.in", vm.state.value.email)
        assertEquals("secret1", vm.state.value.password)

        vm.onEmailChange("bad")
        vm.submitEmail()
        vm.closeEmail()
        assertFalse(vm.state.value.usingEmail)
        assertNull(vm.state.value.emailError)
    }
}
