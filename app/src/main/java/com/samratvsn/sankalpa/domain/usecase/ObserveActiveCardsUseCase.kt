package com.samratvsn.sankalpa.domain.usecase

import com.samratvsn.sankalpa.domain.model.Card
import com.samratvsn.sankalpa.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveActiveCardsUseCase @Inject constructor(
    private val cardRepository: CardRepository,
) {
    operator fun invoke(): Flow<List<Card>> = cardRepository.observeActiveCards()
}
