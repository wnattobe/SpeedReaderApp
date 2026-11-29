package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import java.util.logging.Level
import java.util.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

class SpeedReadingEngine @Inject constructor(
    private val smartPauseCalculator: SmartPauseCalculator
) {

    private var clock: RsvpClock = RsvpClock.Monotonic

    private var playbackScope: CoroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private var groupTiming: RsvpGroupTiming = RsvpGroupTiming(clock)

    /** Test-only constructor with a controllable virtual clock and dispatcher. */
    internal constructor(
        smartPauseCalculator: SmartPauseCalculator,
        clock: RsvpClock,
        playbackScope: CoroutineScope
    ) : this(smartPauseCalculator) {
        this.clock = clock
        this.playbackScope = playbackScope
        this.groupTiming = RsvpGroupTiming(clock)
    }

    // Playback and UI commands commit transitions under the same monitor, outside suspensions.
    private var revision = RsvpPlanRevision(null, 0)
    private val document: ParsedDocument? get() = revision.document

    private val _display = MutableStateFlow(RsvpDisplay(revision, 0, null, RsvpDisplayState.Fallback))
    val display: StateFlow<RsvpDisplay> = _display.asStateFlow()

    private val _currentWordIndex = MutableStateFlow(0)

    val currentWordIndex: StateFlow<Int> = _currentWordIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    /** User playback intent; exposure timing also requires a prepared, rendered display. */
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    internal var exposureListener: RsvpExposureListener? = null
    private var exposing = false
    private var rendererAttached = false
    private var renderedDisplay: RsvpDisplay? = null

    /** Set when a page plan could not be produced in time and playback had to fall back. */
    private val _planFallbackNotice = MutableStateFlow(false)

    val planFallbackNotice: StateFlow<Boolean> = _planFallbackNotice.asStateFlow()

    /** Clears [planFallbackNotice] once the UI has told the reader. */
    @Synchronized
    fun consumePlanFallbackNotice() {
        _planFallbackNotice.value = false
    }

    // Contextual State
    private val _currentPdfPage = MutableStateFlow(-1)

    val currentPdfPage: StateFlow<Int> = _currentPdfPage.asStateFlow()

    private val _currentSectionTitle = MutableStateFlow("")

    val currentSectionTitle: StateFlow<String> = _currentSectionTitle.asStateFlow()

    private var config = EngineConfig()
    private var typographyPlans: List<RsvpPageTypographyPlan> = emptyList()
    private var planPageRanges: List<RsvpPageRange> = emptyList()
    private var timedOutPage: RsvpPageRange? = null

    // The last group completed, but its successor may still be waiting for an Auto Fit plan.
    private var pendingAdvance: Int? = null
    private var readingJob: Job? = null
    private val playbackChanged = Channel<Unit>(Channel.CONFLATED)

    @Synchronized
    fun setDocument(doc: ParsedDocument, startIndex: Int = 0) {
        replaceDocument(doc, startIndex.coerceIn(0, maxOf(0, doc.totalWords - 1)))
    }

    @Synchronized
    fun clearDocument() {
        replaceDocument(null, 0)
    }

    private fun replaceDocument(doc: ParsedDocument?, index: Int) {
        pause()
        revision = RsvpPlanRevision(doc, revision.documentGeneration + 1)
        typographyPlans = emptyList()
        planPageRanges = emptyList()
        pendingAdvance = null
        timedOutPage = null
        _planFallbackNotice.value = false
        groupTiming.reset()
        refreshDisplay(index)
    }

    @Synchronized
    fun applySettings(wpm: Int, pauseLevel: String, longWordDelay: Boolean, paraDelay: String, chunking: String) {
        val previous = config
        val updated = previous.copy(
            wpm = wpm.coerceAtLeast(1),
            smartPauseLevel = pauseLevel,
            longWordDelayEnabled = longWordDelay,
            paragraphDelayLevel = paraDelay,
            chunkMode = chunking
        )
        if (updated == previous) return

        config = updated
        if (previous.chunkMode != updated.chunkMode) {
            revision = RsvpPlanRevision(document, revision.documentGeneration)
            typographyPlans = emptyList()
            timedOutPage = null
            groupTiming.reset()
            // At a page boundary the preceding group has already completed. Retain its display
            // while restarting the wait for the next page under the new revision.
            refreshDisplay()
        }
        playbackChanged.trySend(Unit)
    }

    /** Applies plans from the captured document and seek position, including next-page prefetch. */
    @Synchronized
    fun setTypographyPlans(revision: RsvpPlanRevision, plans: List<RsvpPageTypographyPlan>): Boolean {
        if (this.revision !== revision) return false
        if (typographyPlans == plans) return true
        typographyPlans = plans
        val previousDisplay = _display.value
        refreshDisplay()
        if (previousDisplay !== _display.value || pendingAdvance != null) {
            playbackChanged.trySend(Unit)
        }
        return true
    }

    /**
     * Declares which pages must have a typography plan before playback may display or advance
     * through them. [pageRanges] limits the requirement to pages the UI actually plans, so
     * documents with uncovered words never stall.
     */
    @Synchronized
    fun setPagePlanRequirement(revision: RsvpPlanRevision, required: Boolean, pageRanges: List<RsvpPageRange>) {
        if (this.revision !== revision) return
        val requiredRanges = if (required) pageRanges else emptyList()
        if (planPageRanges == requiredRanges) return
        planPageRanges = requiredRanges
        timedOutPage = null
        refreshDisplay()
        playbackChanged.trySend(Unit)
    }

    @Synchronized
    fun setWpm(newWpm: Int) {
        val updated = config.copy(wpm = newWpm.coerceAtLeast(1))
        if (updated != config) {
            config = updated
            playbackChanged.trySend(Unit)
        }
    }

    /** Current settings snapshot; exposed for deterministic tests of the atomic publish. */
    @Synchronized
    internal fun configSnapshot(): EngineConfig = config

    internal fun baseDelayMs(wpm: Int): Long = (60_000.0 / wpm.coerceAtLeast(1)).toLong()

    @Synchronized
    fun togglePlayPause() {
        if (_isPlaying.value) pause() else play()
    }

    @Synchronized
    fun play() {
        val doc = document ?: return
        if (doc.totalWords <= 0 || readingJob?.isActive == true) return

        // At the end of the document, restart from the beginning instead of a silent no-op, so
        // the play button never appears "dead" after finishing a book.
        if (_currentWordIndex.value >= doc.totalWords) {
            resetPosition(0)
        }
        _isPlaying.value = true
        launchPlayback()
    }

    private fun launchPlayback() {
        val job = playbackScope.launch(start = CoroutineStart.LAZY) { runPlaybackLoop() }
        readingJob = job
        job.start()
    }

    private sealed interface PlaybackStep {
        data class AwaitPlan(val revision: RsvpPlanRevision, val index: Int, val page: RsvpPageRange) : PlaybackStep
        data object AwaitDraw : PlaybackStep
        data class Expose(val display: RsvpDisplay, val config: EngineConfig, val durationMs: Long) : PlaybackStep
    }

    private suspend fun runPlaybackLoop() {
        val job = currentCoroutineContext()[Job]
        try {
            while (currentCoroutineContext().isActive) {
                val step = synchronized(this) {
                    if (readingJob !== job) null else prepareStep()
                } ?: break
                when (step) {
                    is PlaybackStep.AwaitPlan -> awaitPlanCoverage(step, job)
                    PlaybackStep.AwaitDraw -> playbackChanged.receive()
                    is PlaybackStep.Expose -> {
                        val elapsed = step.durationMs == 0L || withTimeoutOrNull(step.durationMs) {
                            playbackChanged.receive()
                            false
                        } ?: true
                        synchronized(this) {
                            if (readingJob === job) {
                                val remaining = groupTiming.freezeSegment()
                                if (elapsed && remaining == 0L && _display.value === step.display && config == step.config) {
                                    completeExposure(step.display)
                                }
                            }
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            synchronized(this) {
                if (readingJob === job) groupTiming.reset()
            }
            Logger.getLogger(javaClass.name).log(Level.WARNING, "RSVP playback stopped after a failed step", failure)
        } finally {
            synchronized(this) {
                if (readingJob === job) pause()
            }
        }
    }

    private fun prepareStep(): PlaybackStep? {
        val doc = document ?: return null
        val index = pendingAdvance ?: _currentWordIndex.value
        val requiredPage = requiredPageAt(index)
        val plan = typographyPlanAt(index, requiredPage)
        if (requiredPage != null && requiredPage != timedOutPage && plan == null) {
            showWaiting(index)
            return PlaybackStep.AwaitPlan(revision, index, requiredPage)
        }

        val active = displayAt(index, plan, requiredPage)
        val chunk = active.chunk ?: return null
        pendingAdvance = null
        publishDisplay(active)
        val publishedDisplay = _display.value
        if (rendererAttached && renderedDisplay !== publishedDisplay) return PlaybackStep.AwaitDraw

        val timing = RsvpTimingSettings(config.wpm, config.smartPauseLevel, config.longWordDelayEnabled, config.paragraphDelayLevel)
        val key = RsvpGroupContentKey(revision.documentGeneration, chunk.startIndex, chunk.endExclusiveIndex, config.chunkMode)
        val duration = groupTiming.startSegment(key, timing, chunkDisplayDurationMs(doc, chunk, timing))
        if (!exposing) {
            exposing = true
            exposureListener?.onExposureStarted(doc, publishedDisplay.index)
        }
        return PlaybackStep.Expose(publishedDisplay, config, duration)
    }

    private fun completeExposure(display: RsvpDisplay) {
        val chunk = checkNotNull(display.chunk)
        val doc = checkNotNull(document)
        exposureListener?.onChunkCompleted(chunk)
        stopExposure()
        if (chunk.endExclusiveIndex >= doc.totalWords) {
            publishDisplay(display.copy(index = doc.totalWords))
            pause()
        } else {
            pendingAdvance = chunk.endExclusiveIndex
        }
    }

    @Synchronized
    fun attachRenderer() {
        rendererAttached = true
        renderedDisplay = null
        stopExposure()
        playbackChanged.trySend(Unit)
    }

    @Synchronized
    fun detachRenderer() {
        pause()
        rendererAttached = false
        renderedDisplay = null
    }

    /** Called by the text layer after drawing this exact display. Late callbacks are harmless. */
    @Synchronized
    fun onDisplayRendered(display: RsvpDisplay) {
        if (!rendererAttached || _display.value !== display || display.state == RsvpDisplayState.Waiting ||
            renderedDisplay === display
        ) return
        renderedDisplay = display
        playbackChanged.trySend(Unit)
    }

    private fun stopExposure() {
        groupTiming.freezeSegment()
        if (exposing) {
            exposing = false
            exposureListener?.onExposureStopped()
        }
    }

    @Synchronized
    fun pause() {
        cancelPlayback()
        _isPlaying.value = false
    }

    private fun cancelPlayback() {
        stopExposure()
        val job = readingJob
        readingJob = null
        job?.cancel()
    }

    @Synchronized
    fun seekTo(index: Int) {
        val maxIndex = maxOf(0, (document?.totalWords ?: 1) - 1)
        cancelPlayback()
        resetPosition(index.coerceIn(0, maxIndex))
        if (_isPlaying.value) launchPlayback()
    }

    private fun resetPosition(index: Int) {
        revision = RsvpPlanRevision(document, revision.documentGeneration)
        pendingAdvance = null
        timedOutPage = null
        _planFallbackNotice.value = false
        groupTiming.reset()
        refreshDisplay(index)
    }

    @Synchronized
    internal fun isParagraphEndAfter(currentIndex: Int, nextIndex: Int): Boolean =

        checkIfEndOfParagraph(currentIndex, nextIndex)

    @Synchronized
    fun skipWords(count: Int) {

        seekTo(_currentWordIndex.value + count)

    }

    @Synchronized
    fun seekToPreviousSentence() {
        val doc = document ?: return
        if (doc.totalWords <= 0) return

        val current = _currentWordIndex.value.coerceIn(0, doc.totalWords - 1)
        val startOfCurrent = sentenceStartFor(doc, current)

        // Mid-sentence: go back to the start of the sentence being read. Already at a sentence
        // start: step to the beginning of the previous sentence. This never lands inside the group
        // that is already on screen (the old -2 scan did).
        val target = if (current > startOfCurrent) {
            startOfCurrent
        } else {
            sentenceStartFor(doc, startOfCurrent - 1)
        }
        seekTo(target)
    }

    @Synchronized
    fun seekToNextSentence() {
        val doc = document ?: return
        if (doc.totalWords <= 0) return

        val current = _currentWordIndex.value.coerceIn(0, doc.totalWords - 1)

        // Boundaries are detected exactly like the chunker does (punctuation with trailing quotes,
        // abbreviation whitelist) and paragraph ends count as boundaries too. Scanning starts at
        // the current word, so a boundary that is already displayed still moves past it instead of
        // skipping the whole next sentence.
        var boundary = -1
        for (i in current until doc.totalWords) {
            if (isSentenceBoundaryAt(doc, i)) {
                boundary = i
                break
            }
        }
        if (boundary < 0) return

        val target = boundary + 1
        // The last word of the document has no next sentence: stay put instead of jumping to the
        // document end (which the old code did when no punctuation was found).
        if (target >= doc.totalWords) return

        seekTo(target)
    }

    private fun isSentenceBoundaryAt(doc: ParsedDocument, index: Int): Boolean {
        if (index in doc.paragraphEndWordIndices) return true
        val word = doc.getWordAt(index)?.text ?: return false
        return RsvpChunkManager.isSentenceEnding(word)
    }

    /** First word index of the sentence containing [index]; a boundary word belongs to its own. */
    private fun sentenceStartFor(doc: ParsedDocument, index: Int): Int {
        if (doc.totalWords <= 0) return 0
        val safeIndex = index.coerceIn(0, doc.totalWords - 1)
        for (i in (safeIndex - 1) downTo 0) {
            if (isSentenceBoundaryAt(doc, i)) return i + 1
        }
        return 0
    }

    /** Full display duration of [chunk], using the existing WPM, word and paragraph coefficients. */
    private fun chunkDisplayDurationMs(
        doc: ParsedDocument,
        chunk: RsvpChunk,
        timing: RsvpTimingSettings
    ): Long {

        val baseDelayMs = baseDelayMs(timing.wpm)

        var finalDelay = 0L

        for (i in chunk.startIndex until chunk.endExclusiveIndex) {

            val w = doc.getWordAt(i)?.text ?: continue

            val nextW = doc.getWordAt(i + 1)?.text

            val mult = smartPauseCalculator.getDelayMultiplier(

                word = w,

                nextWord = nextW,

                smartPauseLevel = timing.smartPauseLevel,

                longWordDelayEnabled = timing.longWordDelay,

                paragraphDelayLevel = timing.paragraphDelayLevel

            )

            finalDelay += maxOf(baseDelayMs, (baseDelayMs * mult).toLong())

        }

        val isEndOfParagraph = (chunk.startIndex until chunk.endExclusiveIndex).any { it in doc.paragraphEndWordIndices }

        if (isEndOfParagraph) {

            val paraMultiplier = smartPauseCalculator.getParagraphDelayMultiplier(timing.paragraphDelayLevel)

            if (paraMultiplier > 0) {

                finalDelay += (baseDelayMs * paraMultiplier).toLong()

            }

        }

        return finalDelay

    }

    private fun requiredPageAt(index: Int): RsvpPageRange? = planPageRanges.firstOrNull {
        index in it.startIndex until it.endExclusiveIndex
    }

    private fun typographyPlanAt(index: Int, requiredPage: RsvpPageRange?): RsvpPageTypographyPlan? =
        typographyPlans.firstOrNull {
            it.pageRange != timedOutPage && (requiredPage == null || it.pageRange == requiredPage) &&
                index in it.pageRange.startIndex until it.pageRange.endExclusiveIndex
        }

    private fun stillWaiting(step: PlaybackStep.AwaitPlan, job: Job?): Boolean =
        readingJob === job && revision === step.revision &&
            (pendingAdvance ?: _currentWordIndex.value) == step.index &&
            requiredPageAt(step.index) == step.page && timedOutPage != step.page &&
            typographyPlanAt(step.index, step.page) == null

    private suspend fun awaitPlanCoverage(step: PlaybackStep.AwaitPlan, job: Job?) {
        val ready = withTimeoutOrNull(5_000L) {
            while (synchronized(this) { stillWaiting(step, job) }) playbackChanged.receive()
            true
        }
        if (ready == null) {
            synchronized(this) {
                if (stillWaiting(step, job)) {
                    // Keep using fallback for this page, even if its plan arrives during a dwell.
                    // Other pages keep their coverage requirement.
                    timedOutPage = step.page
                    pendingAdvance = null
                    publishDisplay(displayAt(step.index, plan = null, page = step.page))
                    _planFallbackNotice.value = true
                }
            }
        }
    }

    private fun refreshDisplay(index: Int = _currentWordIndex.value) {
        pendingAdvance?.let { nextIndex ->
            showWaiting(nextIndex)
            return
        }
        val page = requiredPageAt(index)
        val plan = typographyPlanAt(index, page)
        if (page != null && page != timedOutPage && plan == null) showWaiting(index)
        else if (document?.totalWords == index && _display.value.revision.document === document) {
            // Preserve the last visible group at the end of the book.
            publishDisplay(_display.value.copy(revision = revision))
        } else publishDisplay(displayAt(index, plan, page))
    }

    private fun showWaiting(index: Int) {
        val previous = _display.value
        val waiting = if (pendingAdvance != null) {
            previous.copy(revision = revision, state = RsvpDisplayState.Waiting, waitingForIndex = index)
        } else {
            RsvpDisplay(revision, index, null, RsvpDisplayState.Waiting, waitingForIndex = index)
        }
        publishDisplay(waiting)
    }

    private fun displayAt(index: Int, plan: RsvpPageTypographyPlan?, page: RsvpPageRange?): RsvpDisplay {
        val plannedChunk = plan?.chunks?.firstOrNull { index in it.startIndex until it.endExclusiveIndex }
        if (plan != null && plannedChunk != null) {
            val chunk = if (plannedChunk.startIndex == index) plannedChunk else RsvpChunk(
                index, plannedChunk.words.drop(index - plannedChunk.startIndex), plannedChunk.endExclusiveIndex
            )
            return RsvpDisplay(revision, index, chunk, RsvpDisplayState.Planned, plan.fontSizeSp)
        }

        val fallback = document?.let { RsvpChunkManager.computeChunk(it, index, config.chunkMode) }
        // A fallback group can't consume the first word of a different, unprepared page.
        val boundary = page?.endExclusiveIndex ?: planPageRanges.firstOrNull { it.startIndex > index }?.startIndex
        val chunk = fallback?.takeIf { it.size > 0 }?.let {
            if (boundary != null && boundary in (it.startIndex + 1) until it.endExclusiveIndex) {
                RsvpChunk(it.startIndex, it.words.take(boundary - it.startIndex), boundary)
            } else it
        }
        return RsvpDisplay(revision, index, chunk, RsvpDisplayState.Fallback)
    }

    private fun publishDisplay(display: RsvpDisplay) {
        if (_display.value == display) return
        stopExposure()
        renderedDisplay = null
        val section = document?.getSectionAt(display.chunk?.startIndex ?: display.index)
        _currentPdfPage.value = section?.sourcePage ?: -1
        _currentSectionTitle.value = section?.title.orEmpty()
        _display.value = display
        _currentWordIndex.value = display.index
    }

    private fun checkIfEndOfParagraph(currentIndex: Int, nextIndex: Int): Boolean {

        val doc = document ?: return false

        val lastWordInChunk = (nextIndex - 1).coerceAtLeast(currentIndex)

        return lastWordInChunk in doc.paragraphEndWordIndices

    }

}
