package com.samratvsn.sankalpa.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samratvsn.sankalpa.data.local.settings.ThemePreferences
import com.samratvsn.sankalpa.domain.model.AccountSession
import com.samratvsn.sankalpa.domain.model.AuthFailure
import com.samratvsn.sankalpa.domain.model.AuthOutcome
import com.samratvsn.sankalpa.domain.model.ThemeMode
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.domain.repository.AccountRepository
import com.samratvsn.sankalpa.worker.NotificationScheduler
import com.samratvsn.sankalpa.worker.SyncScheduler
import com.samratvsn.sankalpa.worker.SyncState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AuthMessage {
    data object EmptyFields : AuthMessage
    data object ConfirmationRequired : AuthMessage
    data class Failed(val reason: AuthFailure) : AuthMessage
}

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = false,
    val defaultTaskPriority: TodoPriority = TodoPriority.MEDIUM,
    val syncAvailable: Boolean = false,
    val session: AccountSession? = null,
    val email: String = "",
    val password: String = "",
    val authBusy: Boolean = false,
    val authMessage: AuthMessage? = null,
    val syncState: SyncState = SyncState.IDLE,
)

private data class FormState(
    val email: String = "",
    val password: String = "",
    val busy: Boolean = false,
    val message: AuthMessage? = null,
)

private data class PreferencesSnapshot(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = false,
    val defaultPriority: TodoPriority = TodoPriority.MEDIUM,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val themePreferences: ThemePreferences,
    private val accountRepository: AccountRepository,
    private val syncScheduler: SyncScheduler,
    private val notificationScheduler: NotificationScheduler,
) : ViewModel() {

    private val form = MutableStateFlow(FormState())

    private val session: StateFlow<AccountSession?> = accountRepository.currentSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val syncState: StateFlow<SyncState> = syncScheduler.observeState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncState.IDLE)

    private val preferences: StateFlow<PreferencesSnapshot> = combine(
        themePreferences.themeMode,
        themePreferences.notificationsEnabled,
        themePreferences.defaultTaskPriority,
    ) { theme, notifications, priority ->
        PreferencesSnapshot(theme, notifications, priority)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PreferencesSnapshot())

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences,
        session,
        form,
        syncState,
    ) { prefs, account, formState, sync ->
        SettingsUiState(
            themeMode = prefs.themeMode,
            notificationsEnabled = prefs.notificationsEnabled,
            defaultTaskPriority = prefs.defaultPriority,
            syncAvailable = accountRepository.isSyncAvailable,
            session = account,
            email = formState.email,
            password = formState.password,
            authBusy = formState.busy,
            authMessage = formState.message,
            syncState = sync,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SettingsUiState(syncAvailable = accountRepository.isSyncAvailable),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themePreferences.setThemeMode(mode) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setNotificationsEnabled(enabled)
            notificationScheduler.updateDailyNudge(enabled)
        }
    }

    fun setDefaultTaskPriority(priority: TodoPriority) {
        viewModelScope.launch { themePreferences.setDefaultTaskPriority(priority) }
    }

    fun onEmailChange(value: String) {
        form.update { it.copy(email = value, message = null) }
    }

    fun onPasswordChange(value: String) {
        form.update { it.copy(password = value, message = null) }
    }

    fun signIn() = submit { email, password -> accountRepository.signIn(email, password) }

    fun signUp() = submit { email, password -> accountRepository.signUp(email, password) }

    fun signOut() {
        if (!accountRepository.isSyncAvailable) return
        viewModelScope.launch {
            syncScheduler.cancel()
            accountRepository.signOut()
            form.update { it.copy(password = "", busy = false, message = null) }
        }
    }

    fun syncNow() {
        val userId = session.value?.userId ?: return
        syncScheduler.requestSync(userId)
    }

    private fun submit(request: suspend (String, String) -> AuthOutcome) {
        val current = form.value
        if (current.busy) return
        val email = current.email.trim()
        val password = current.password
        if (email.isEmpty() || password.isEmpty()) {
            form.update { it.copy(message = AuthMessage.EmptyFields) }
            return
        }
        form.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            when (val outcome = request(email, password)) {
                is AuthOutcome.SignedIn -> {
                    form.update {
                        it.copy(busy = false, email = "", password = "", message = null)
                    }
                    syncScheduler.requestSync(outcome.session.userId)
                }
                AuthOutcome.ConfirmationRequired -> form.update {
                    it.copy(busy = false, password = "", message = AuthMessage.ConfirmationRequired)
                }
                is AuthOutcome.Failure -> form.update {
                    it.copy(
                        busy = false,
                        password = "",
                        message = AuthMessage.Failed(outcome.reason),
                    )
                }
            }
        }
    }
}
