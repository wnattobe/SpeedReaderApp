package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument

/** Identity for asynchronous work, retained during playback and replaced on a seek or document change. */
class RsvpPlanRevision internal constructor(
    internal val document: ParsedDocument?,
    internal val documentGeneration: Int
)

enum class RsvpDisplayState { Planned, Waiting, Fallback }

data class RsvpDisplay(
    val revision: RsvpPlanRevision,
    val index: Int,
    val chunk: RsvpChunk?,
    val state: RsvpDisplayState,
    val fontSizeSp: Float? = null,
    // At a page boundary the previous chunk can stay visible while the next one is prepared.
    val waitingForIndex: Int? = null
)

/** Synchronous notifications, independent of Compose and of conflated playback UI state. */
internal interface RsvpExposureListener {
    fun onExposureStarted(document: ParsedDocument, index: Int)
    fun onExposureStopped()
    fun onChunkCompleted(chunk: RsvpChunk)
}
