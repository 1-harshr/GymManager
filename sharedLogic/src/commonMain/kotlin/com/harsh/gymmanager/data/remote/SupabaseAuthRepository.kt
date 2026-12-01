package com.harsh.gymmanager.data.remote

import com.harsh.gymmanager.domain.repository.AuthRepository
import com.harsh.gymmanager.domain.repository.AuthState
import com.harsh.gymmanager.domain.repository.IdentityProvider
import com.harsh.gymmanager.domain.repository.IdentityToken
import com.harsh.gymmanager.domain.repository.SignInException
import com.harsh.gymmanager.domain.repository.SignInProblem
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.auth.providers.Apple
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn

internal class SupabaseAuthRepository(private val supabase: SupabaseClient, scope: CoroutineScope) : AuthRepository {
    /**
     * Once someone is signed in they stay signed in until they sign out or the session is gone: the
     * library passes through "initialising" and "refresh failed" whenever the app returns to the front
     * or the connection drops, and neither should send them back to the start.
     */
    override val authState: StateFlow<AuthState> =
        supabase.auth.sessionStatus
            .runningFold<SessionStatus, AuthState>(AuthState.Loading) { previous, status ->
                when (status) {
                    is SessionStatus.Initializing -> previous.takeIf { it is AuthState.SignedIn } ?: AuthState.Loading
                    is SessionStatus.Authenticated -> status.session.user?.toAuthState() ?: previous
                    // Usually just no network; the saved session is kept and retried.
                    is SessionStatus.RefreshFailure ->
                        previous.takeIf { it is AuthState.SignedIn }
                            ?: supabase.auth.currentUserOrNull()?.toAuthState()
                            ?: AuthState.SignedOut
                    is SessionStatus.NotAuthenticated -> AuthState.SignedOut
                }
            }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, AuthState.Loading)

    // Supabase gives an empty phone, not none, to someone who signed in with Google, which would
    // hide their email wherever the phone is shown first.
    private fun UserInfo.toAuthState() =
        AuthState.SignedIn(userId = id, phone = phone?.takeIf { it.isNotBlank() }, email = email?.takeIf { it.isNotBlank() })

    /** Turns the failures a person can act on into [SignInException]s; anything else passes through. */
    private inline fun explained(block: () -> Unit) {
        try {
            block()
        } catch (e: AuthRestException) {
            val problem = when (e.errorCode) {
                AuthErrorCode.OtpExpired -> SignInProblem.WRONG_CODE
                AuthErrorCode.OverSmsSendRateLimit, AuthErrorCode.OverRequestRateLimit -> SignInProblem.TOO_MANY_TRIES
                AuthErrorCode.SmsSendFailed -> SignInProblem.CODE_NOT_SENT
                AuthErrorCode.InvalidCredentials -> SignInProblem.WRONG_PASSWORD
                AuthErrorCode.UserAlreadyExists, AuthErrorCode.EmailExists -> SignInProblem.EMAIL_TAKEN
                AuthErrorCode.WeakPassword -> SignInProblem.WEAK_PASSWORD
                AuthErrorCode.EmailAddressInvalid, AuthErrorCode.ValidationFailed -> SignInProblem.INVALID_EMAIL
                AuthErrorCode.SignupDisabled, AuthErrorCode.EmailProviderDisabled -> SignInProblem.SIGN_UP_CLOSED
                AuthErrorCode.EmailNotConfirmed -> SignInProblem.CONFIRM_EMAIL
                else -> throw e
            }
            throw SignInException(problem, e)
        } catch (e: HttpRequestException) {
            throw SignInException(SignInProblem.NO_CONNECTION, e)
        }
    }

    override suspend fun sendPhoneCode(phone: String) = explained {
        supabase.auth.signInWith(OTP) { this.phone = phone }
    }

    override suspend fun verifyPhoneCode(phone: String, code: String) = explained {
        supabase.auth.verifyPhoneOtp(type = OtpType.Phone.SMS, phone = phone, token = code)
    }

    override suspend fun signInWithIdentity(token: IdentityToken) = explained {
        try {
            supabase.auth.signInWith(IDToken) {
                idToken = token.idToken
                provider = when (token.provider) {
                    IdentityProvider.GOOGLE -> Google
                    IdentityProvider.APPLE -> Apple
                }
                nonce = token.nonce
            }
        } catch (e: AuthRestException) {
            // A provider that isn't switched on, a token for another app, a nonce that doesn't match.
            if (e.errorCode == AuthErrorCode.OverRequestRateLimit) throw e
            throw SignInException(SignInProblem.IDENTITY_REJECTED, e)
        }
    }

    override suspend fun signInWithEmail(email: String, password: String) = explained {
        supabase.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    override suspend fun signUpWithEmail(email: String, password: String) = explained {
        // With confirmation off the server signs them straight in; a user handed back instead means it wants the email confirmed.
        val unconfirmed = supabase.auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }
        if (unconfirmed != null) throw SignInException(SignInProblem.CONFIRM_EMAIL)
    }

    /** Works offline too: the server is told when it can be, and this phone forgets the session either way. */
    override suspend fun signOut() {
        try {
            supabase.auth.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            supabase.auth.clearSession()
        }
    }
}
