package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PlayerEntity
import com.example.data.local.ScoringEventEntity
import com.example.data.repository.BatTrackRepository
import com.example.data.repository.MatchLiveBundle
import com.example.engine.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface KeypadMode {
    data object Normal : KeypadMode
    data class ExtraArmed(val type: ExtraType) : KeypadMode
}

sealed interface ScoringSheet {
    data object Wicket : ScoringSheet
    data object BowlerPicker : ScoringSheet
    data object BatterArrival : ScoringSheet
    data object MoreActions : ScoringSheet
    data object PenaltySheet : ScoringSheet
    data object TargetRevisionSheet : ScoringSheet
    data object BallHistorySheet : ScoringSheet
    data class ShotZonePrompt(val deliveryId: String) : ScoringSheet
    data class RetireConfirm(val playerId: String) : ScoringSheet
    data class SecondInningsSetup(val suggestedTarget: Int) : ScoringSheet
    data object MatchResultConfirm : ScoringSheet
}

sealed interface ScoringEffect {
    data class ShowMessage(val text: String) : ScoringEffect
    data class ShowUndoSnackbar(val label: String, val voidedEvent: ScoringEvent) : ScoringEffect
    data object WicketFlashHaptic : ScoringEffect
    data object LightTapHaptic : ScoringEffect
}

class LiveScoringViewModel(
    private val matchId: String,
    private val repository: BatTrackRepository,
    private val scoringEngine: ScoringEngine = ScoringEngine()
) : ViewModel() {

    val bundle: StateFlow<MatchLiveBundle?> = repository.observeMatchBundle(matchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val eventMatch: StateFlow<com.example.data.local.Match?> = repository.observeEventMatch(matchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val eventInnings: StateFlow<List<com.example.data.local.Innings>> = repository.observeEventInnings(matchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val overs: StateFlow<List<com.example.data.local.Over>> = repository.observeOversForMatch(matchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ballEvents: StateFlow<List<com.example.data.local.BallEvent>> = repository.observeBallEventsForMatch(matchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingSyncCount: StateFlow<Int> = repository.observePendingEventCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _keypadMode = MutableStateFlow<KeypadMode>(KeypadMode.Normal)
    val keypadMode: StateFlow<KeypadMode> = _keypadMode.asStateFlow()

    private val _activeSheet = MutableStateFlow<ScoringSheet?>(null)
    val activeSheet: StateFlow<ScoringSheet?> = _activeSheet.asStateFlow()

    private val _inningsEndBannerReason = MutableStateFlow<EndReason?>(null)
    val inningsEndBannerReason: StateFlow<EndReason?> = _inningsEndBannerReason.asStateFlow()

    private val _effects = MutableSharedFlow<ScoringEffect>()
    val effects: SharedFlow<ScoringEffect> = _effects.asSharedFlow()

    fun dismissSheet() {
        _activeSheet.value = null
    }

    fun openSheet(sheet: ScoringSheet) {
        _activeSheet.value = sheet
    }

    fun armExtra(type: ExtraType) {
        val current = _keypadMode.value
        _keypadMode.value = if (current is KeypadMode.ExtraArmed && current.type == type) {
            KeypadMode.Normal
        } else {
            KeypadMode.ExtraArmed(type)
        }
    }

    fun cancelExtra() {
        _keypadMode.value = KeypadMode.Normal
    }

    fun recordRunTap(runs: Int, forceAllRun: Boolean = false) {
        val mode = _keypadMode.value
        viewModelScope.launch {
            val res = when (mode) {
                KeypadMode.Normal -> processRuns(runs = runs, forceAllRun = forceAllRun)
                is KeypadMode.ExtraArmed -> when (mode.type) {
                    ExtraType.WIDE -> processWide(additionalRuns = runs)
                    ExtraType.NOBALL -> processNoBall(runsOffBat = runs, forceAllRun = forceAllRun)
                    ExtraType.BYE, ExtraType.LEGBYE -> processByeOrLegBye(mode.type, runs = runs)
                    ExtraType.PENALTY -> validateAndCommit { seq ->
                        PenaltyRuns(
                            id = UUID.randomUUID().toString(),
                            seq = seq,
                            runs = runs.coerceAtLeast(1),
                            awardedToBatting = true,
                            clientTs = System.currentTimeMillis()
                        )
                    }
                }
            }
            _keypadMode.value = KeypadMode.Normal
            handleEngineResult(res)
        }
    }

    suspend fun processRuns(runs: Int, forceAllRun: Boolean = false): EngineResult {
        val isBoundary = !forceAllRun && (runs == 4 || runs == 6)
        return validateAndCommit { seq ->
            Delivery(
                id = UUID.randomUUID().toString(),
                seq = seq,
                batRuns = runs,
                isBoundary = isBoundary,
                runsRun = if (isBoundary) 0 else runs,
                clientTs = System.currentTimeMillis()
            )
        }
    }

    suspend fun processWide(additionalRuns: Int = 0): EngineResult {
        val rules = bundle.value?.rules ?: PresetRuleSets.Standard
        return validateAndCommit { seq ->
            Delivery(
                id = UUID.randomUUID().toString(),
                seq = seq,
                batRuns = 0,
                extra = ExtraType.WIDE,
                extraRuns = rules.widePenalty + additionalRuns,
                runsRun = additionalRuns,
                clientTs = System.currentTimeMillis()
            )
        }
    }

    suspend fun processNoBall(runsOffBat: Int = 0, forceAllRun: Boolean = false): EngineResult {
        val rules = bundle.value?.rules ?: PresetRuleSets.Standard
        val isBoundary = !forceAllRun && (runsOffBat == 4 || runsOffBat == 6)
        return validateAndCommit { seq ->
            Delivery(
                id = UUID.randomUUID().toString(),
                seq = seq,
                batRuns = runsOffBat,
                extra = ExtraType.NOBALL,
                extraRuns = rules.noballPenalty,
                isBoundary = isBoundary,
                runsRun = if (isBoundary) 0 else runsOffBat,
                clientTs = System.currentTimeMillis()
            )
        }
    }

    suspend fun processByeOrLegBye(extraType: ExtraType, runs: Int): EngineResult {
        val actualRuns = runs.coerceAtLeast(1)
        return validateAndCommit { seq ->
            Delivery(
                id = UUID.randomUUID().toString(),
                seq = seq,
                batRuns = 0,
                extra = extraType,
                extraRuns = actualRuns,
                runsRun = actualRuns,
                clientTs = System.currentTimeMillis()
            )
        }
    }

    suspend fun processWicket(
        dismissalType: DismissalType,
        outPlayerId: String?,
        fielderId: String?,
        runsCompleted: Int,
        extraType: ExtraType?,
        nextBatterId: String?,
        nextBatterAtStrikerEnd: Boolean?
    ): EngineResult {
        val rules = bundle.value?.rules ?: PresetRuleSets.Standard
        val extraRuns = when (extraType) {
            ExtraType.WIDE -> rules.widePenalty + runsCompleted
            ExtraType.NOBALL -> rules.noballPenalty
            ExtraType.BYE, ExtraType.LEGBYE -> runsCompleted
            else -> 0
        }
        val batRuns = if (extraType == null || extraType == ExtraType.NOBALL) runsCompleted else 0

        return validateAndCommit { seq ->
            Delivery(
                id = UUID.randomUUID().toString(),
                seq = seq,
                batRuns = batRuns,
                extra = extraType,
                extraRuns = extraRuns,
                isBoundary = false,
                wicket = WicketInput(
                    type = dismissalType,
                    outPlayerId = outPlayerId,
                    fielderId = fielderId,
                    nextBatterId = nextBatterId,
                    nextBatterAtStrikerEnd = nextBatterAtStrikerEnd
                ),
                runsRun = runsCompleted,
                clientTs = System.currentTimeMillis()
            )
        }
    }

    fun confirmWicket(
        dismissalType: DismissalType,
        outPlayerId: String?,
        fielderId: String?,
        runsCompleted: Int,
        extraType: ExtraType?,
        nextBatterId: String?,
        nextBatterAtStrikerEnd: Boolean?
    ) {
        viewModelScope.launch {
            val res = processWicket(
                dismissalType = dismissalType,
                outPlayerId = outPlayerId,
                fielderId = fielderId,
                runsCompleted = runsCompleted,
                extraType = extraType,
                nextBatterId = nextBatterId,
                nextBatterAtStrikerEnd = nextBatterAtStrikerEnd
            )
            _activeSheet.value = null
            _keypadMode.value = KeypadMode.Normal
            if (res is EngineResult.Ok) {
                _effects.emit(ScoringEffect.WicketFlashHaptic)
            }
            handleEngineResult(res)
        }
    }

    private suspend fun validateAndCommit(eventFactory: (nextSeq: Long) -> ScoringEvent): EngineResult {
        val currentState = bundle.value?.state
        if (currentState != null) {
            val previewEvent = eventFactory(currentState.lastSeq + 1L)
            val precheck = scoringEngine.reduce(currentState, previewEvent)
            if (precheck is EngineResult.Rejected) {
                return precheck
            }
        }
        return repository.appendEvent(matchId, eventFactory)
    }

    fun selectBowler(bowlerId: String) {
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                BowlerSelected(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    bowlerId = bowlerId,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            handleEngineResult(res)
        }
    }

    fun selectArrivingBatter(playerId: String, atStrikerEnd: Boolean) {
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                BatterArrived(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    playerId = playerId,
                    atStrikerEnd = atStrikerEnd,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            handleEngineResult(res)
        }
    }

    fun swapStrike(newStrikerId: String) {
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                StrikeOverride(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    newStrikerId = newStrikerId,
                    clientTs = System.currentTimeMillis()
                )
            }
            handleEngineResult(res)
        }
    }

    fun retireBatter(playerId: String, kind: RetiredKind, nextBatterId: String?) {
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                Retired(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    playerId = playerId,
                    kind = kind,
                    nextBatterId = nextBatterId,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            handleEngineResult(res)
        }
    }

    fun addPenaltyRuns(runs: Int, awardedToBatting: Boolean) {
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                PenaltyRuns(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    runs = runs,
                    awardedToBatting = awardedToBatting,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            handleEngineResult(res)
        }
    }

    fun endOverEarly(reason: String) {
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                OverEndedEarly(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    reason = reason,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            handleEngineResult(res)
        }
    }

    fun reviseTarget(newTarget: Int, newOvers: Int?, reason: String) {
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                TargetRevised(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    newTarget = newTarget,
                    newOvers = newOvers,
                    reason = reason,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            handleEngineResult(res)
        }
    }

    fun undoLast() {
        viewModelScope.launch {
            val (res, voided) = repository.undoLastScoringAction(matchId)
            _inningsEndBannerReason.value = null
            if (res is EngineResult.Ok && voided != null) {
                val label = when (voided) {
                    is Delivery -> "${voided.batRuns + voided.extraRuns} runs"
                    is BowlerSelected -> "Bowler change"
                    else -> "Last action"
                }
                _effects.emit(ScoringEffect.ShowUndoSnackbar(label, voided))
            } else if (res is EngineResult.Rejected) {
                _effects.emit(ScoringEffect.ShowMessage(res.message))
            }
        }
    }

    suspend fun undoLastBall(): EngineResult {
        val (res, voided) = repository.undoLastBallEvent(matchId)
        _inningsEndBannerReason.value = null
        _keypadMode.value = KeypadMode.Normal
        if (res is EngineResult.Ok && voided != null) {
            val label = when (voided) {
                is Delivery -> "${voided.batRuns + voided.extraRuns} runs"
                else -> "Last ball"
            }
            _effects.emit(ScoringEffect.ShowUndoSnackbar(label, voided))
        } else if (res is EngineResult.Rejected) {
            _effects.emit(ScoringEffect.ShowMessage(res.message))
        }
        return res
    }

    fun undoLastBallEvent() {
        viewModelScope.launch {
            undoLastBall()
        }
    }

    fun redo(voidedEvent: ScoringEvent) {
        viewModelScope.launch {
            val res = repository.redoEvent(matchId, voidedEvent)
            handleEngineResult(res)
        }
    }

    fun editHistoricalDelivery(
        targetEventId: String,
        newBatRuns: Int,
        newExtra: ExtraType?,
        newExtraRuns: Int,
        newIsBoundary: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.editHistoricalDelivery(
                matchId = matchId,
                targetEventId = targetEventId,
                newBatRuns = newBatRuns,
                newExtra = newExtra,
                newExtraRuns = newExtraRuns,
                newIsBoundary = newIsBoundary
            )
            if (res is EngineResult.Ok) {
                _activeSheet.value = null
                _effects.emit(ScoringEffect.ShowMessage("Ball edited & score recomputed"))
            } else if (res is EngineResult.Rejected) {
                _effects.emit(ScoringEffect.ShowMessage(res.message))
            }
        }
    }

    fun setLastDeliveryShotZone(zone: Int) {
        val b = bundle.value ?: return
        val lastDelivery = b.state.currentInnings?.deliveries?.lastOrNull() ?: return
        val eventEntity = b.events.firstOrNull { it.id == lastDelivery.id } ?: return
        val orig = com.example.data.local.EventSerializer.fromJson(eventEntity.payload) as? Delivery ?: return
        viewModelScope.launch {
            val replacement = orig.copy(id = UUID.randomUUID().toString(), shotZone = zone)
            val res = repository.appendEvent(matchId) { seq ->
                EventVoided(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    targetEventId = orig.id,
                    replacementEvent = replacement,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            if (res is EngineResult.Ok) {
                _effects.emit(ScoringEffect.ShowMessage("Shot zone saved"))
            }
        }
    }

    fun confirmEndInnings(reason: EndReason) {
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                InningsEnded(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    reason = reason,
                    clientTs = System.currentTimeMillis()
                )
            }
            _inningsEndBannerReason.value = null
            if (res is EngineResult.Ok) {
                val st = res.state
                if (st.inningsList.size == 1 && reason != EndReason.ABANDONED) {
                    val target = st.inningsList.first().runs + 1
                    _activeSheet.value = ScoringSheet.SecondInningsSetup(target)
                } else {
                    _activeSheet.value = ScoringSheet.MatchResultConfirm
                }
            } else if (res is EngineResult.Rejected) {
                _effects.emit(ScoringEffect.ShowMessage(res.message))
            }
        }
    }

    fun startSecondInnings(strikerId: String, nonStrikerId: String, bowlerId: String) {
        val b = bundle.value ?: return
        val firstInn = b.state.inningsList.firstOrNull { it.inningsNo == 1 } ?: return
        val target = firstInn.runs + 1 + (b.state.teamPenaltyRuns[firstInn.bowlingTeamId] ?: 0)
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                InningsStarted(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    inningsNo = 2,
                    battingTeamId = firstInn.bowlingTeamId,
                    bowlingTeamId = firstInn.battingTeamId,
                    strikerId = strikerId,
                    nonStrikerId = nonStrikerId,
                    bowlerId = bowlerId,
                    targetRuns = target,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            handleEngineResult(res)
        }
    }

    fun confirmMatchResult(playerOfMatchId: String?) {
        val b = bundle.value ?: return
        val draft = b.state.resultDraft ?: MatchResultDraft(ResultType.TIE, summaryText = "Match tied")
        viewModelScope.launch {
            val res = repository.appendEvent(matchId) { seq ->
                MatchEnded(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    resultType = draft.resultType,
                    winnerTeamId = draft.winnerTeamId,
                    marginType = draft.marginType,
                    marginValue = draft.marginValue,
                    playerOfMatchId = playerOfMatchId,
                    clientTs = System.currentTimeMillis()
                )
            }
            _activeSheet.value = null
            handleEngineResult(res)
        }
    }

    private suspend fun handleEngineResult(res: EngineResult) {
        when (res) {
            is EngineResult.Ok -> {
                _effects.emit(ScoringEffect.LightTapHaptic)
                val signals = res.signals
                val suggestedEnd = signals.filterIsInstance<Signal.InningsEndSuggested>().firstOrNull()
                if (suggestedEnd != null) {
                    _inningsEndBannerReason.value = suggestedEnd.reason
                } else if (signals.any { it is Signal.OverCompleted }) {
                    _activeSheet.value = ScoringSheet.BowlerPicker
                } else {
                    val inn = res.state.currentInnings
                    if (inn != null && inn.awaitingBatterAtStrikerEnd != null) {
                        _activeSheet.value = ScoringSheet.BatterArrival
                    }
                }
                val milestone = signals.filterIsInstance<Signal.Milestone>().firstOrNull()
                if (milestone != null) {
                    val pName = bundle.value?.playersById?.get(milestone.playerId)?.fullName ?: "Batter"
                    _effects.emit(ScoringEffect.ShowMessage("Milestone! $pName reaches ${milestone.runs}!"))
                }
            }
            is EngineResult.Rejected -> {
                when (res.code) {
                    ErrorCode.E_NO_BOWLER, ErrorCode.E_OVER_COMPLETE -> _activeSheet.value = ScoringSheet.BowlerPicker
                    else -> Unit
                }
                _effects.emit(ScoringEffect.ShowMessage(res.message))
            }
        }
    }

    fun availableNextBatters(bundle: MatchLiveBundle): List<PlayerEntity> {
        val inn = bundle.state.currentInnings ?: return emptyList()
        val battingTeamIds = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamAPlayerIds else bundle.teamBPlayerIds
        return battingTeamIds.mapNotNull { pid ->
            val st = inn.batters[pid]?.status
            if (st == null || st == BatterStatus.DID_NOT_BAT || st == BatterStatus.RETIRED_HURT) {
                bundle.playersById[pid]
            } else null
        }
    }

    fun bowlingTeamSquad(bundle: MatchLiveBundle): List<PlayerEntity> {
        val inn = bundle.state.currentInnings ?: return emptyList()
        val bowlIds = if (inn.bowlingTeamId == bundle.teamA?.id) bundle.teamAPlayerIds else bundle.teamBPlayerIds
        return bowlIds.mapNotNull { bundle.playersById[it] }
    }

    class Factory(
        private val matchId: String,
        private val repository: BatTrackRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LiveScoringViewModel(matchId, repository) as T
        }
    }
}
