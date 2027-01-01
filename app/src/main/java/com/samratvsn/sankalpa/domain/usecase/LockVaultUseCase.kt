package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.repository.VaultRepository
import javax.inject.Inject

class LockVaultUseCase @Inject constructor(
    private val vaultRepository: VaultRepository,
) {
    operator fun invoke() = vaultRepository.lock()
}
