package com.samratvsn.sankalpa.domain.model

/** Signed-in Supabase account, used only to scope Card sync. The Vault never uses this. */
data class AccountSession(
    val userId: String,
    val email: String?,
)

enum class AuthFailure {
    UNAVAILABLE,
    INVALID_CREDENTIALS,
    EMAIL_IN_USE,
    EMAIL_NOT_CONFIRMED,
    WEAK_PASSWORD,
    RATE_LIMITED,
    SIGNUP_DISABLED,
    INVALID_EMAIL,
    NETWORK,
    UNKNOWN,
}

sealed interface AuthOutcome {
    data class SignedIn(val session: AccountSession) : AuthOutcome
    data object ConfirmationRequired : AuthOutcome
    data class Failure(val reason: AuthFailure) : AuthOutcome
}
