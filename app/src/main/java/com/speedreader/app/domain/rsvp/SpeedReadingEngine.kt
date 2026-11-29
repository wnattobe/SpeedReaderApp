package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedWord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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

    // Document and generation are published together so the playback loop can never combine a
    // chunk computed from one document with the identity of another.
    private data class DocumentState(val document: ParsedDocument?, val generation: Int)

    @Volatile private var documentState = DocumentState(null, 0)

    private val document: ParsedDocument? get() = documentState.document

    private val _currentWordIndex = MutableStateFlow(0)

    val currentWordIndex: StateFlow<Int> = _currentWordIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)

    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentWord = MutableStateFlow<ParsedWord?>(null)

    val currentWord: StateFlow<ParsedWord?> = _currentWord.asStateFlow()

    private val _currentChunk = MutableStateFlow<RsvpChunk?>(null)

    val currentChunk: StateFlow<RsvpChunk?> = _currentChunk.asStateFlow()

    /** True while playback is holding at a page whose typography plan is not ready yet. */
    private val _waitingForPlan = MutableStateFlow(false)

    val waitingForPlan: StateFlow<Boolean> = _waitingForPlan.asStateFlow()

    /** Set when a page plan could not be produced in time and playback had to fall back. */
    private val _planFallbackNotice = MutableStateFlow(false)

    val planFallbackNotice: StateFlow<Boolean> = _planFallbackNotice.asStateFlow()

    /** Clears [planFallbackNotice] once the UI has told the reader. */
    fun consumePlanFallbackNotice() {
        _planFallbackNotice.value = false
    }

    // Contextual State
    private val _currentPdfPage = MutableStateFlow(-1)

    val currentPdfPage: StateFlow<Int> = _currentPdfPage.asStateFlow()

    private val _currentSectionTitle = MutableStateFlow("")

    val currentSectionTitle: StateFlow<String> = _currentSectionTitle.asStateFlow()

    // Single immutable snapshot of every playback-relevant setting. The playback loop reads one
    // snapshot per step, so a settings change from the UI thread can never combine an old chunk
    // mode with a new WPM (or a stale typography requirement) inside a single step.
    @Volatile private var config: EngineConfig = EngineConfig()

    // Page typography plans (cache) and the pages the UI depends on being planned. The lists are
    // immutable and swapped atomically through @Volatile references.
    @Volatile private var typographyPlans: List<RsvpPageTypographyPlan> = emptyList()

    @Volatile private var planCoverageRequired: Boolean = false

    @Volatile private var planPageRanges: List<RsvpPageRange> = emptyList()

    @Volatile private var readingJob: Job? = null

    private val settingsChanged = Channel<Unit>(Channel.CONFLATED)

    private val plansChanged = Channel<Unit>(Channel.CONFLATED)

    fun setDocument(doc: ParsedDocument, startIndex: Int = 0) {
        pause()

        // Publish document and generation as one value: the playback loop snapshots this pair, so
        // a chunk can never be computed from a document that has already been replaced.
        documentState = DocumentState(doc, documentState.generation + 1)

        typographyPlans = emptyList()
        _currentWordIndex.value = startIndex.coerceIn(0, maxOf(0, doc.totalWords - 1))
        groupTiming.reset()
        updateCurrentWord()
        plansChanged.trySend(Unit)
    }

    fun clearDocument() {
        pause()
        documentState = DocumentState(null, documentState.generation + 1)
        typographyPlans = emptyList()
        _currentWordIndex.value = 0
        _currentWord.value = null
        _currentChunk.value = null
        _currentPdfPage.value = -1
        _currentSectionTitle.value = ""
        groupTiming.reset()
        plansChanged.trySend(Unit)
    }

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

        // chunkMode is part of the chunk identity: a mode change reshapes the current chunk, so the
        // group timing state must be discarded to avoid advancing with the old chunk's bounds
        // (which silently skips words) and to re-time the freshly computed chunk.
        val chunkingChanged = previous.chunkMode != updated.chunkMode
        config = updated

        if (chunkingChanged) {
            typographyPlans = emptyList()
            groupTiming.reset()
        }

        updateCurrentWord()
        settingsChanged.trySend(Unit)
    }

    /**
     * Apply cached current/next Auto Fit page plans.
     *
     * A cache-only update (for example the next page finishing in the background) must not restart
     * the active group, so playback is only re-timed when the displayed group actually changed.
     */
    fun setTypographyPlans(plans: List<RsvpPageTypographyPlan>) {

        if (typographyPlans == plans) return

        typographyPlans = plans

        val previousChunk = _currentChunk.value

        updateCurrentWord()

        plansChanged.trySend(Unit)

        if (_isPlaying.value && previousChunk != _currentChunk.value) {

            settingsChanged.trySend(Unit)

        }

    }

    fun setTypographyPlan(plan: RsvpPageTypographyPlan?) = setTypographyPlans(listOfNotNull(plan))

    /**
     * Declares which pages must have a typography plan before playback may display or advance
     * through them. [pageRanges] limits the requirement to pages the UI actually plans, so
     * documents with uncovered words never stall.
     */
    fun setPagePlanRequirement(required: Boolean, pageRanges: List<RsvpPageRange>) {

        if (planCoverageRequired == required && planPageRanges == pageRanges) return

        planCoverageRequired = required

        planPageRanges = pageRanges

        // Re-evaluate a pending wait immediately when the requirement is relaxed or replaced.
        plansChanged.trySend(Unit)

    }

    fun setWpm(newWpm: Int) {
        val updated = config.copy(wpm = newWpm.coerceAtLeast(1))
        if (updated != config) {
            config = updated
            settingsChanged.trySend(Unit)
        }
    }

    /** Current settings snapshot; exposed for deterministic tests of the atomic publish. */
    internal fun configSnapshot(): EngineConfig = config

    internal fun baseDelayMs(wpm: Int): Long = (60_000.0 / wpm.coerceAtLeast(1)).toLong()

    @Synchronized
    fun togglePlayPause() {
        if (_isPlaying.value) pause() else play()
    }

    @Synchronized
    fun play() {
        val doc = document ?: return

        // At the end of the document, restart from the beginning instead of a silent no-op, so
        // the play button never appears "dead" after finishing a book.
        if (_currentWordIndex.value >= doc.totalWords) {
            _currentWordIndex.value = 0
            groupTiming.reset()
            updateCurrentWord()
        }

        // Guarded by the same monitor as pause(), so two concurrent play() calls can never start
        // two loops that would each advance the index.
        if (readingJob?.isActive == true) return

        _isPlaying.value = true
        readingJob = playbackScope.launch { runPlaybackLoop() }
    }

    /**
     * Playback loop.
     *
     * Every step reads one immutable [EngineConfig] snapshot, so a settings change on the UI thread
     * can never combine an old chunk mode with a new WPM inside a single step. The loop always
     * restores a consistent stopped state in [finally], so a failure or cancellation can never
     * leave `isPlaying = true` behind a dead loop.
     */
    private suspend fun runPlaybackLoop() {
        val job = currentCoroutineContext()[Job]
        try {
            while (currentCoroutineContext().isActive && _isPlaying.value) {
                val docState = documentState
                val activeDocument = docState.document ?: break
                val index = _currentWordIndex.value
                if (index >= activeDocument.totalWords) {
                    pause()
                    break
                }

                // Never display or advance through a page whose plan has not been prepared yet.
                if (needsPlanFor(index) && !hasPlanCoverage(index)) {
                    awaitPlanCoverage(index)
                    continue
                }

                val stepConfig = config
                val activeChunk = updateCurrentWord(stepConfig, docState)
                if (activeChunk == null) {
                    pause()
                    break
                }

                val stepTiming = RsvpTimingSettings(
                    wpm = stepConfig.wpm,
                    smartPauseLevel = stepConfig.smartPauseLevel,
                    longWordDelay = stepConfig.longWordDelayEnabled,
                    paragraphDelayLevel = stepConfig.paragraphDelayLevel
                )
                val contentKey = RsvpGroupContentKey(
                    documentGeneration = docState.generation,
                    startIndex = activeChunk.startIndex,
                    endExclusiveIndex = activeChunk.endExclusiveIndex,
                    chunkMode = stepConfig.chunkMode
                )
                val fullDelay = chunkDisplayDurationMs(activeDocument, activeChunk, stepTiming)
                val displayMs = groupTiming.startSegment(contentKey, stepTiming, fullDelay)

                if (displayMs > 0L) {
                    val elapsed = withTimeoutOrNull(displayMs) {
                        settingsChanged.receive()
                        false
                    } ?: true
                    groupTiming.freezeSegment()
                    if (!elapsed) continue
                } else {
                    groupTiming.freezeSegment()
                }

                // The document or the position changed while this group was displayed: re-evaluate
                // instead of advancing from a stale index.
                if (documentState.generation != docState.generation ||
                    _currentWordIndex.value != index
                ) {
                    continue
                }

                val nextWordIndex = activeChunk.endExclusiveIndex
                if (nextWordIndex >= activeDocument.totalWords) {
                    _currentWordIndex.value = activeDocument.totalWords
                    pause()
                    break
                }

                // Page boundary: keep the last prepared group visible and wait for the next plan
                // instead of advancing into text that cannot be rendered yet.
                if (needsPlanFor(nextWordIndex) && !hasPlanCoverage(nextWordIndex)) {
                    awaitPlanCoverage(nextWordIndex)
                    continue
                }

                _currentWordIndex.value = nextWordIndex
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            // Fall through to finally: a failed step stops playback cleanly instead of leaving a
            // dead loop that still reports isPlaying = true.
        } finally {
            // Only the loop that still owns readingJob may publish the stopped state. The check and
            // the write happen under the same monitor as play()/pause(), so a pause + immediate
            // play() can never have its new job stopped by the previous loop's teardown.
            synchronized(this) {
                if (readingJob === job) {
                    runCatching { groupTiming.freezeSegment() }
                    _isPlaying.value = false
                    _waitingForPlan.value = false
                    readingJob = null
                }
            }
        }
    }

    @Synchronized
    fun pause() {

        // Freeze the leftover time before stopping so resuming continues the same group.

        if (_isPlaying.value) groupTiming.freezeSegment()

        _isPlaying.value = false

        _waitingForPlan.value = false

        settingsChanged.trySend(Unit)

        plansChanged.trySend(Unit)

        readingJob?.cancel()

        readingJob = null

    }

    fun seekTo(index: Int) {

        val maxIndex = maxOf(0, (document?.totalWords ?: 1) - 1)

        _currentWordIndex.value = index.coerceIn(0, maxIndex)

        // A seek always starts the group at the new position from its full duration.

        groupTiming.reset()

        updateCurrentWord()

        // Keep playback running after a seek (skip buttons, sentence jumps, position slider).

        // The reading loop re-reads the index on every iteration, so it picks up the new

        // position; the channel signal just makes it start the new chunk immediately instead of

        // waiting out the remainder of the old one.

        if (_isPlaying.value) settingsChanged.trySend(Unit)

    }

    internal fun isParagraphEndAfter(currentIndex: Int, nextIndex: Int): Boolean =

        checkIfEndOfParagraph(currentIndex, nextIndex)

    fun skipWords(count: Int) {

        seekTo(_currentWordIndex.value + count)

    }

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

    /** Whether the UI plans this page, so playback must have its plan before showing it. */
    private fun needsPlanFor(index: Int): Boolean =

        planCoverageRequired && planPageRanges.any { index >= it.startIndex && index < it.endExclusiveIndex }

    private fun hasPlanCoverage(index: Int): Boolean =

        typographyPlans.any { plan ->

            index >= plan.pageRange.startIndex && index < plan.pageRange.endExclusiveIndex &&

                plan.chunks.any { index >= it.startIndex && index < it.endExclusiveIndex }

        }

    /**
     * Holds playback at [index] until the page plan arrives, without advancing any words.
     *
     * The wait is bounded. If the UI cannot produce a plan for this page (measurement keeps
     * failing, the page is pathological, …) playback must not stay in "Sayfa hazırlanıyor…"
     * forever. After [planWaitTimeoutMs] the plan requirement is dropped so the engine falls back
     * to its own chunking, and [planFallbackNotice] tells the reader what happened.
     */
    private suspend fun awaitPlanCoverage(index: Int) {
        if (!needsPlanFor(index) || hasPlanCoverage(index)) return

        _waitingForPlan.value = true

        try {
            val planWaitTimeoutMs = 5_000L
            val covered = withTimeoutOrNull(planWaitTimeoutMs) {
                while (currentCoroutineContext().isActive && _isPlaying.value &&
                    needsPlanFor(index) && !hasPlanCoverage(index)
                ) {
                    plansChanged.receive()
                }
                true
            } == true

            if (!covered && _isPlaying.value && needsPlanFor(index) && !hasPlanCoverage(index)) {
                setPagePlanRequirement(false, emptyList())
                _planFallbackNotice.value = true
            }
        } finally {
            _waitingForPlan.value = false
        }
    }

    private fun updateCurrentWord(): RsvpChunk? = updateCurrentWord(config, documentState)

    private fun updateCurrentWord(stepConfig: EngineConfig, docState: DocumentState): RsvpChunk? {
        val doc = docState.document ?: return null

        val currentIndex = _currentWordIndex.value

        // Context tracking: O(log n) section lookup instead of a linear section scan per step.
        doc.getSectionAt(currentIndex)?.let { section ->
            _currentPdfPage.value = section.sourcePage
            _currentSectionTitle.value = section.title
        }

        val pagePlan = typographyPlans.firstOrNull {
            currentIndex in it.pageRange.startIndex until it.pageRange.endExclusiveIndex
        }

        val plannedChunk = pagePlan?.chunks
            ?.firstOrNull { currentIndex in it.startIndex until it.endExclusiveIndex }
            ?.let { planned ->
                if (planned.startIndex == currentIndex) {
                    planned
                } else {
                    RsvpChunk(
                        startIndex = currentIndex,
                        words = planned.words.drop(currentIndex - planned.startIndex),
                        endExclusiveIndex = planned.endExclusiveIndex
                    )
                }
            }

        val chunk = plannedChunk
            ?: RsvpChunkManager.computeChunk(doc, currentIndex, stepConfig.chunkMode)

        _currentChunk.value = chunk
        _currentWord.value = ParsedWord(text = chunk.text, globalIndex = chunk.startIndex)
        return chunk
    }

    private fun checkIfEndOfParagraph(currentIndex: Int, nextIndex: Int): Boolean {

        val doc = document ?: return false

        val lastWordInChunk = (nextIndex - 1).coerceAtLeast(currentIndex)

        return lastWordInChunk in doc.paragraphEndWordIndices

    }

}
