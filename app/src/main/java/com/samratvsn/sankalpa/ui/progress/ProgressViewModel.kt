package com.samratvsn.sankalpa.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samratvsn.sankalpa.domain.model.ProgressReport
import com.samratvsn.sankalpa.domain.usecase.ObserveProgressReportUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ProgressViewModel @Inject constructor(
    observeProgressReport: ObserveProgressReportUseCase,
) : ViewModel() {

    val uiState: StateFlow<ProgressReport> = observeProgressReport()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressReport.EMPTY)
}
