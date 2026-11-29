package com.speedreader.app.presentation.reader

import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.rsvp.ReadingTimeCosts
import com.speedreader.app.domain.rsvp.ReadingTimeEstimator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

private data class EstimateInputs(
    val document: ParsedDocument?,
    val smartPauseLevel: String,
    val longWordDelay: Boolean,
    val paragraphDelayLevel: String
)

@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeReadingTimeCosts(
    document: StateFlow<ParsedDocument?>,
    settings: SettingsRepository,
    scope: CoroutineScope
): StateFlow<ReadingTimeCosts?> {
    val estimator = ReadingTimeEstimator()
    // Position, WPM and display settings don't change the relative cost of the words.
    return combine(
        document, settings.rsvpSmartPauseLevelFlow, settings.rsvpLongWordDelayFlow, settings.rsvpParagraphDelayFlow,
        ::EstimateInputs
    ).distinctUntilChanged().transformLatest { inputs ->
        emit(null)
        inputs.document?.let { doc ->
            emit(estimator.precompute(doc, inputs.smartPauseLevel, inputs.longWordDelay, inputs.paragraphDelayLevel))
        }
    }.stateIn(scope, SharingStarted.Lazily, null)
}
