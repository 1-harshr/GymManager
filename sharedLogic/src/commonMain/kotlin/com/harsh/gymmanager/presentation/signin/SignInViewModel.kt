package com.harsh.gymmanager.presentation.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harsh.gymmanager.domain.repository.AuthRepository
import com.harsh.gymmanager.domain.repository.IdentityProvider
import com.harsh.gymmanager.domain.repository.IdentityToken
import com.harsh.gymmanager.domain.repository.SignInException
import com.harsh.gymmanager.domain.repository.SignInProblem
import com.harsh.gymmanager.domain.usecase.resultOf
import com.harsh.gymmanager.presentation.UiMessage
import com.harsh.gymmanager.presentation.toUiMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** Indian mobile numbers only for now: the +91 is shown, and the person types the 10 digits. */
const val PHONE_COUNTRY_CODE = "+91"
const val PHONE_DIGITS = 10
const val CODE_DIGITS = 6

/** How long before another code can be asked for. */
const val RESEND_WAIT_SECONDS = 30

/** The server's shortest password; checked here first so a new account doesn't fail on it. */
const val PASSWORD_MIN_LENGTH = 6

/** Email sign-in either opens an account that exists or makes a new one. */
enum class EmailMode { SIGN_IN, SIGN_UP }

data class SignInUiState(
    /** False while typing the number; true once a code has been sent to it. */
    val awaitingCode: Boolean = false,
    /** The 10 digits after +91. */
    val phone: String = "",
    val code: String = "",
    val isBusy: Boolean = false,
    val phoneError: UiMessage? = null,
    val codeError: UiMessage? = null,
    /** Seconds until "Send again" works; 0 when it does. */
    val resendInSeconds: Int = 0,
    /** Goes up with each rejected code, so the screen can react even when the message repeats. */
    val failedAttempts: Int = 0,
    /** Google or Apple while signing in with it. */
    val signingInWith: IdentityProvider? = null,
    val identityError: UiMessage? = null,
    /** True while the email and password step is showing. */
    val usingEmail: Boolean = false,
    val emailMode: EmailMode = EmailMode.SIGN_IN,
    val email: String = "",
    val password: String = "",
    val emailError: UiMessage? = null,
    val passwordError: UiMessage? = null,
    /** Anything else about the attempt, e.g. no connection, shown under the button. */
    val emailFormError: UiMessage? = null,
) {
    val isPhoneComplete: Boolean get() = phone.length == PHONE_DIGITS
    val isCodeComplete: Boolean get() = code.length == CODE_DIGITS
}

/**
 * Signs in by phone (send a code, then type it in), with Google or Apple, or with an email and password. There's nothing to do on
 * success; the app notices the new session and moves on by itself.
 */
class SignInViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    private var countdown: Job? = null

    private val fullPhone get() = PHONE_COUNTRY_CODE + _state.value.phone

    /** A pasted number may come with its 91 or a leading 0; both are dropped. */
    fun onPhoneChange(value: String) {
        val digits = value.filter(Char::isDigit)
        val local = when {
            digits.length > PHONE_DIGITS && digits.startsWith("91") -> digits.drop(2)
            digits.length > PHONE_DIGITS && digits.startsWith("0") -> digits.drop(1)
            else -> digits
        }
        _state.update { it.copy(phone = local.take(PHONE_DIGITS), phoneError = null, identityError = null) }
    }

    /**
     * Signs in with Google or Apple. [askProvider] shows their sheet and returns what they vouched for,
     * or null if the person backed out of it, which isn't an error.
     */
    fun signInWith(provider: IdentityProvider, askProvider: suspend () -> IdentityToken?) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, signingInWith = provider, identityError = null, phoneError = null) }
        viewModelScope.launch {
            resultOf { askProvider()?.also { auth.signInWithIdentity(it) } }
                // Stays busy once signed in: this screen is about to be replaced.
                .onSuccess { token -> if (token == null) _state.update { it.copy(isBusy = false, signingInWith = null) } }
                .onFailure { e -> _state.update { it.copy(isBusy = false, signingInWith = null, identityError = e.toUiMessage()) } }
        }
    }

    /** Fills in the last digit of the code verifies it straight away. */
    fun onCodeChange(value: String) {
        // The field stays focused while a code is checked, so typing then is ignored rather than lost mid-check.
        if (_state.value.isBusy) return
        val code = value.filter(Char::isDigit).take(CODE_DIGITS)
        _state.update { it.copy(code = code, codeError = null) }
        if (code.length == CODE_DIGITS) verifyCode()
    }

    fun sendCode() {
        val current = _state.value
        if (current.isBusy) return
        if (current.phone.length != PHONE_DIGITS) {
            _state.update { it.copy(phoneError = UiMessage.EnterPhone) }
            return
        }
        _state.update { it.copy(isBusy = true, phoneError = null, identityError = null) }
        viewModelScope.launch {
            resultOf { auth.sendPhoneCode(fullPhone) }
                .onSuccess {
                    _state.update { it.copy(isBusy = false, awaitingCode = true, code = "", codeError = null) }
                    startResendCountdown()
                }
                .onFailure { e -> _state.update { it.copy(isBusy = false, phoneError = e.toUiMessage()) } }
        }
    }

    fun resendCode() {
        val current = _state.value
        if (current.isBusy || current.resendInSeconds > 0) return
        _state.update { it.copy(isBusy = true, code = "", codeError = null) }
        viewModelScope.launch {
            resultOf { auth.sendPhoneCode(fullPhone) }
                .onSuccess {
                    _state.update { it.copy(isBusy = false) }
                    startResendCountdown()
                }
                .onFailure { e -> _state.update { it.copy(isBusy = false, codeError = e.toUiMessage()) } }
        }
    }

    fun verifyCode() {
        val current = _state.value
        if (current.isBusy) return
        if (current.code.length != CODE_DIGITS) {
            _state.update { it.copy(codeError = UiMessage.EnterCode) }
            return
        }
        _state.update { it.copy(isBusy = true, codeError = null) }
        viewModelScope.launch {
            resultOf { auth.verifyPhoneCode(fullPhone, current.code) }
                // Stays busy on success: this screen is about to be replaced.
                .onFailure { e ->
                    _state.update {
                        it.copy(isBusy = false, code = "", codeError = e.toUiMessage(), failedAttempts = it.failedAttempts + 1)
                    }
                }
        }
    }

    fun openEmail() = _state.update { it.copy(usingEmail = true, identityError = null, phoneError = null) }

    /** Back to the first screen; what was typed stays for next time, the errors don't. */
    fun closeEmail() = _state.update { it.copy(usingEmail = false, emailError = null, passwordError = null, emailFormError = null) }

    fun onEmailChange(value: String) = _state.update { it.copy(email = value.trim(), emailError = null, emailFormError = null) }

    fun onPasswordChange(value: String) = _state.update { it.copy(password = value, passwordError = null, emailFormError = null) }

    /** Between signing in and making a new account, keeping what's typed. */
    fun switchEmailMode() = _state.update {
        val next = if (it.emailMode == EmailMode.SIGN_IN) EmailMode.SIGN_UP else EmailMode.SIGN_IN
        it.copy(emailMode = next, emailError = null, passwordError = null, emailFormError = null)
    }

    fun submitEmail() {
        val current = _state.value
        if (current.isBusy) return
        val emailError = if (!looksLikeEmail(current.email)) UiMessage.EnterEmail else null
        val passwordError = when {
            current.password.isEmpty() -> UiMessage.EnterPassword
            current.emailMode == EmailMode.SIGN_UP && current.password.length < PASSWORD_MIN_LENGTH ->
                UiMessage.SignInFailed(SignInProblem.WEAK_PASSWORD)
            else -> null
        }
        if (emailError != null || passwordError != null) {
            _state.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        _state.update { it.copy(isBusy = true, emailError = null, passwordError = null, emailFormError = null) }
        viewModelScope.launch {
            resultOf {
                when (current.emailMode) {
                    EmailMode.SIGN_IN -> auth.signInWithEmail(current.email, current.password)
                    EmailMode.SIGN_UP -> auth.signUpWithEmail(current.email, current.password)
                }
            }
                // Stays busy on success: this screen is about to be replaced.
                .onFailure { e ->
                    val message = e.toUiMessage()
                    val problem = (e as? SignInException)?.problem
                    _state.update {
                        when (problem) {
                            SignInProblem.EMAIL_TAKEN, SignInProblem.INVALID_EMAIL -> it.copy(isBusy = false, emailError = message)
                            SignInProblem.WRONG_PASSWORD, SignInProblem.WEAK_PASSWORD -> it.copy(isBusy = false, passwordError = message)
                            else -> it.copy(isBusy = false, emailFormError = message)
                        }
                    }
                }
        }
    }

    private fun looksLikeEmail(value: String): Boolean {
        val at = value.indexOf('@')
        return at > 0 && value.indexOf('.', at) > at + 1 && !value.endsWith('.') && value.none(Char::isWhitespace)
    }

    /** Back to the number, to fix a typo. */
    fun changeNumber() {
        countdown?.cancel()
        _state.update { it.copy(awaitingCode = false, code = "", codeError = null, resendInSeconds = 0) }
    }

    private fun startResendCountdown() {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (left in RESEND_WAIT_SECONDS downTo 0) {
                _state.update { it.copy(resendInSeconds = left) }
                if (left > 0) delay(1.seconds)
            }
        }
    }
}
