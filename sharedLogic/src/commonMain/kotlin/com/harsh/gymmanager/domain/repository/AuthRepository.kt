package com.harsh.gymmanager.domain.repository

import kotlinx.coroutines.flow.StateFlow

sealed interface AuthState {
    /** The saved session is still being restored at launch. */
    data object Loading : AuthState

    data object SignedOut : AuthState

    data class SignedIn(val userId: String, val phone: String?, val email: String?) : AuthState
}

enum class SignInProblem {
    /** The code is wrong, or too old. */
    WRONG_CODE,
    /** Too many codes or attempts in a short time. */
    TOO_MANY_TRIES,
    /** The text message couldn't be sent to that number. */
    CODE_NOT_SENT,
    NO_CONNECTION,
    /** Google or Apple vouched for the person, but the sign-in didn't go through. */
    IDENTITY_REJECTED,
    /** No account with that email and password: either can be wrong, the server doesn't say which. */
    WRONG_PASSWORD,
    /** Creating an account for an email that already has one. */
    EMAIL_TAKEN,
    /** Too short or too simple for the server. */
    WEAK_PASSWORD,
    /** Not an email address the server accepts. */
    INVALID_EMAIL,
    /** New accounts aren't being taken right now. */
    SIGN_UP_CLOSED,
    /** The account was made but the server wants the email confirmed first, so nobody's signed in. */
    CONFIRM_EMAIL,
}

enum class IdentityProvider { GOOGLE, APPLE }

/**
 * Google's or Apple's word, given on the phone, for who is signing in. [nonce] is the random value the
 * token was asked for with (its hash is inside the token), so a token taken from elsewhere can't be replayed.
 */
class IdentityToken(val provider: IdentityProvider, val idToken: String, val nonce: String)

class SignInException(val problem: SignInProblem, cause: Throwable? = null) : Exception(problem.name, cause)

/** Signing in and out. Failures are [SignInException]s where the reason is known. */
interface AuthRepository {
    val authState: StateFlow<AuthState>

    /** Texts a one-time code to [phone], given with its country code, e.g. "+919876543210". */
    suspend fun sendPhoneCode(phone: String)

    /** Signs in with the code from [sendPhoneCode], creating the account the first time. */
    suspend fun verifyPhoneCode(phone: String, code: String)

    /** Signs in as the person Google or Apple vouched for, creating the account the first time. */
    suspend fun signInWithIdentity(token: IdentityToken)

    /** Signs in to an account made with [signUpWithEmail]. */
    suspend fun signInWithEmail(email: String, password: String)

    /** Makes an account with an email and password and signs in to it. */
    suspend fun signUpWithEmail(email: String, password: String)

    suspend fun signOut()
}
