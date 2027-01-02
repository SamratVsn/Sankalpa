package com.samratvsn.sankalpa.ui.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samratvsn.sankalpa.core.crypto.CryptoFailure
import com.samratvsn.sankalpa.core.crypto.CryptoResult
import com.samratvsn.sankalpa.core.crypto.VaultCryptoManager
import com.samratvsn.sankalpa.domain.model.VaultPlainItem
import com.samratvsn.sankalpa.domain.repository.VaultRepository
import com.samratvsn.sankalpa.domain.usecase.LockVaultUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class VaultError { TOO_SHORT, MISMATCH, WRONG_PASSPHRASE, EMPTY_FIELDS, GENERIC }

data class VaultUiState(
    val initialized: Boolean? = null,
    val unlocked: Boolean = false,
    val busy: Boolean = false,
    val error: VaultError? = null,
    val passphrase: String = "",
    val confirmPassphrase: String = "",
    val items: List<VaultPlainItem> = emptyList(),
    val newTitle: String = "",
    val newBody: String = "",
    val adding: Boolean = false,
)

@HiltViewModel
class VaultViewModel @Inject constructor(
    private val vaultRepository: VaultRepository,
    private val lockVault: LockVaultUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val initialized = vaultRepository.isInitialized()
            _uiState.update { it.copy(initialized = initialized) }
        }
    }

    fun onPassphraseChange(value: String) {
        _uiState.update { it.copy(passphrase = value, error = null) }
    }

    fun onConfirmPassphraseChange(value: String) {
        _uiState.update { it.copy(confirmPassphrase = value, error = null) }
    }

    fun onNewTitleChange(value: String) {
        _uiState.update { it.copy(newTitle = value) }
    }

    fun onNewBodyChange(value: String) {
        _uiState.update { it.copy(newBody = value) }
    }

    fun createVault() {
        val state = _uiState.value
        if (state.busy) return
        if (state.passphrase.length < VaultCryptoManager.MIN_PASSPHRASE_LENGTH) {
            _uiState.update { it.copy(error = VaultError.TOO_SHORT) }
            return
        }
        if (state.passphrase != state.confirmPassphrase) {
            _uiState.update { it.copy(error = VaultError.MISMATCH) }
            return
        }
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = vaultRepository.createVault(state.passphrase.toCharArray())
            when (result) {
                is CryptoResult.Success -> {
                    val items = loadItems()
                    _uiState.update {
                        it.copy(
                            initialized = true,
                            unlocked = true,
                            busy = false,
                            error = null,
                            passphrase = "",
                            confirmPassphrase = "",
                            items = items,
                        )
                    }
                }
                is CryptoResult.Failure -> _uiState.update {
                    it.copy(busy = false, error = result.reason.toVaultError())
                }
            }
        }
    }

    fun unlock() {
        val state = _uiState.value
        if (state.busy) return
        if (state.passphrase.isBlank()) {
            _uiState.update { it.copy(error = VaultError.WRONG_PASSPHRASE) }
            return
        }
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = vaultRepository.unlock(state.passphrase.toCharArray())
            when (result) {
                is CryptoResult.Success -> {
                    val items = loadItems()
                    _uiState.update {
                        it.copy(
                            unlocked = true,
                            busy = false,
                            error = null,
                            passphrase = "",
                            items = items,
                        )
                    }
                }
                is CryptoResult.Failure -> _uiState.update {
                    it.copy(
                        busy = false,
                        error = if (result.reason == CryptoFailure.INVALID_PASSPHRASE) {
                            VaultError.WRONG_PASSPHRASE
                        } else {
                            result.reason.toVaultError()
                        },
                    )
                }
            }
        }
    }

    fun addItem() {
        val state = _uiState.value
        if (state.adding) return
        if (state.newTitle.isBlank() || state.newBody.isBlank()) {
            _uiState.update { it.copy(error = VaultError.EMPTY_FIELDS) }
            return
        }
        _uiState.update { it.copy(adding = true, error = null) }
        viewModelScope.launch {
            when (vaultRepository.addItem(state.newTitle, state.newBody)) {
                is CryptoResult.Success -> {
                    val items = loadItems()
                    _uiState.update {
                        it.copy(adding = false, newTitle = "", newBody = "", items = items)
                    }
                }
                is CryptoResult.Failure -> _uiState.update {
                    it.copy(adding = false, error = VaultError.GENERIC)
                }
            }
        }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch {
            when (vaultRepository.deleteItem(id)) {
                is CryptoResult.Success -> {
                    val items = loadItems()
                    _uiState.update { it.copy(items = items, error = null) }
                }
                is CryptoResult.Failure -> _uiState.update {
                    it.copy(error = VaultError.GENERIC)
                }
            }
        }
    }

    /** Called from VaultActivity.onStop (when not rotating) and the Lock button. Wipes all plaintext from state. */
    fun lock() {
        lockVault()
        _uiState.update { state ->
            VaultUiState(
                initialized = state.initialized ?: true,
                unlocked = false,
            )
        }
    }

    private suspend fun loadItems(): List<VaultPlainItem> =
        when (val result = vaultRepository.listItems()) {
            is CryptoResult.Success -> result.value
            is CryptoResult.Failure -> emptyList()
        }

    private fun CryptoFailure.toVaultError(): VaultError = when (this) {
        CryptoFailure.INVALID_PASSPHRASE -> VaultError.WRONG_PASSPHRASE
        else -> VaultError.GENERIC
    }
}
