package com.samratvsn.sankalpa.data.repository

import com.samratvsn.sankalpa.domain.model.AccountSession
import com.samratvsn.sankalpa.domain.model.AuthFailure
import com.samratvsn.sankalpa.domain.model.AuthOutcome
import com.samratvsn.sankalpa.domain.repository.AccountRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.exception.AuthWeakPasswordException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.HttpRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Email + password authentication backed by supabase-kt Auth.
 * When [client] is null (sync not configured), every mutation returns UNAVAILABLE and the session flow is null.
 */
@Singleton
class DefaultAccountRepository @Inject constructor(
    private val client: SupabaseClient?,
) : AccountRepository {

    override val isSyncAvailable: Boolean = client != null

    override val currentSession: Flow<AccountSession?> =
        client?.auth?.sessionStatus
            ?.map { status -> status.toAccountSession() }
            ?: flowOf(null)

    override suspend fun signIn(email: String, password: String): AuthOutcome {
        val auth = client?.auth ?: return AuthOutcome.Failure(AuthFailure.UNAVAILABLE)
        return try {
            auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            when (val session = auth.sessionStatus.value.toAccountSession()) {
                null -> AuthOutcome.Failure(AuthFailure.UNKNOWN)
                else -> AuthOutcome.SignedIn(session)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOutcome.Failure(e.toAuthFailure())
        }
    }

    override suspend fun signUp(email: String, password: String): AuthOutcome {
        val auth = client?.auth ?: return AuthOutcome.Failure(AuthFailure.UNAVAILABLE)
        return try {
            auth.signUpWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            when (val session = auth.sessionStatus.value.toAccountSession()) {
                null -> AuthOutcome.ConfirmationRequired
                else -> AuthOutcome.SignedIn(session)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOutcome.Failure(e.toAuthFailure())
        }
    }

    override suspend fun signOut() {
        val auth = client?.auth ?: return
        try {
            auth.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Even if the revoke request fails, drop the local session so the device is signed out.
            try {
                auth.clearSession()
            } catch (clear: CancellationException) {
                throw clear
            } catch (_: Exception) {
                // Nothing further to clear.
            }
        }
    }

    private fun SessionStatus.toAccountSession(): AccountSession? {
        val authenticated = this as? SessionStatus.Authenticated ?: return null
        val user = authenticated.session.user ?: return null
        return AccountSession(userId = user.id, email = user.email)
    }

    private fun Exception.toAuthFailure(): AuthFailure = when (this) {
        is AuthWeakPasswordException -> AuthFailure.WEAK_PASSWORD
        is AuthRestException -> when (errorCode) {
            AuthErrorCode.InvalidCredentials -> AuthFailure.INVALID_CREDENTIALS
            AuthErrorCode.EmailExists, AuthErrorCode.UserAlreadyExists -> AuthFailure.EMAIL_IN_USE
            AuthErrorCode.EmailNotConfirmed -> AuthFailure.EMAIL_NOT_CONFIRMED
            AuthErrorCode.WeakPassword -> AuthFailure.WEAK_PASSWORD
            AuthErrorCode.OverRequestRateLimit -> AuthFailure.RATE_LIMITED
            AuthErrorCode.SignupDisabled -> AuthFailure.SIGNUP_DISABLED
            AuthErrorCode.EmailAddressInvalid -> AuthFailure.INVALID_EMAIL
            else -> AuthFailure.UNKNOWN
        }
        is HttpRequestTimeoutException, is HttpRequestException, is IOException -> AuthFailure.NETWORK
        else -> AuthFailure.UNKNOWN
    }
}
