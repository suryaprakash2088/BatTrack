package com.example.engine

/**
 * Pure, deterministic, event-sourced ScoringEngine (PRD Section 8).
 * Zero Android dependencies so it runs identically on device, JVM tests, and server.
 */
class ScoringEngine {

    fun reduce(state: MatchState, event: ScoringEvent): EngineResult {
        if (event.id in state.appliedEventIds) {
            return EngineResult.Ok(state, emptyList())
        }
        if (event.leaseEpoch < state.activeLeaseEpoch) {
            return EngineResult.Rejected(
                ErrorCode.E_STALE_EPOCH,
                "Scorer lease expired or taken over by another device."
            )
        }

        val result = when (event) {
            is MatchStarted -> handleMatchStarted(state, event)
            is InningsStarted -> handleInningsStarted(state, event)
            is Delivery -> handleDelivery(state, event)
            is BowlerSelected -> handleBowlerSelected(state, event)
            is BatterArrived -> handleBatterArrived(state, event)
            is StrikeOverride -> handleStrikeOverride(state, event)
            is Retired -> handleRetired(state, event)
            is PenaltyRuns -> handlePenaltyRuns(state, event)
            is Substitution -> handleSubstitution(state, event)
            is OverEndedEarly -> handleOverEndedEarly(state, event)
            is TargetRevised -> handleTargetRevised(state, event)
            is InningsEnded -> handleInningsEnded(state, event)
            is MatchEnded -> handleMatchEnded(state, event)
            is EventVoided -> EngineResult.Rejected(
                ErrorCode.E_INVALID_STATE,
                "EventVoided must be processed via replay()"
            )
        }

        return when (result) {
            is EngineResult.Ok -> result.copy(
                state = result.state.copy(
                    lastSeq = maxOf(result.state.lastSeq, event.seq),
                    appliedEventIds = result.state.appliedEventIds + event.id
                )
            )
            is EngineResult.Rejected -> result
        }
    }

    fun replay(
        matchId: String,
        rules: RuleSet,
        events: List<ScoringEvent>,
        initialState: MatchState = MatchState(matchId = matchId, rules = rules)
    ): EngineResult {
        val activeEvents = resolveActiveEvents(events)
        var current = initialState
        var lastSignals: List<Signal> = emptyList()
        for (ev in activeEvents) {
            when (val res = reduce(current, ev)) {
                is EngineResult.Ok -> {
                    current = res.state
                    lastSignals = res.signals
                }
                is EngineResult.Rejected -> return res
            }
        }
        return EngineResult.Ok(current, lastSignals)
    }

    /**
     * Resolves append-only void/edit links into an ordered list of effective events.
     */
    fun resolveActiveEvents(events: List<ScoringEvent>): List<ScoringEvent> {
        val sorted = events.sortedBy { it.seq }
        val voidedTargets = mutableMapOf<String, ScoringEvent?>()
        for (ev in sorted) {
            if (ev is EventVoided) {
                voidedTargets[ev.targetEventId] = ev.replacementEvent
            }
        }
        val effective = mutableListOf<ScoringEvent>()
        for (ev in sorted) {
            if (ev is EventVoided) continue
            if (voidedTargets.containsKey(ev.id)) {
                val replacement = voidedTargets[ev.id]
                if (replacement != null) {
                    effective.add(replacement)
                }
            } else {
                effective.add(ev)
            }
        }
        return effective
    }

    private fun handleMatchStarted(state: MatchState, event: MatchStarted): EngineResult {
        return EngineResult.Ok(
            state.copy(
                status = MatchStatus.LIVE,
                sideATeamId = event.sideATeamId,
                sideBTeamId = event.sideBTeamId,
                tossWinnerTeamId = event.tossWinnerTeamId,
                tossDecision = event.decision
            )
        )
    }

    private fun handleInningsStarted(state: MatchState, event: InningsStarted): EngineResult {
        val prevInnings = state.inningsList.firstOrNull { it.inningsNo == event.inningsNo - 1 }
        val computedTarget = event.targetRuns ?: if (event.inningsNo == 2 && prevInnings != null) {
            val penaltyBonus = state.teamPenaltyRuns[event.battingTeamId] ?: 0
            prevInnings.runs + 1 + penaltyBonus
        } else null

        val striker = BatterState(
            playerId = event.strikerId,
            batOrder = 1,
            status = BatterStatus.BATTING
        )
        val nonStriker = BatterState(
            playerId = event.nonStrikerId,
            batOrder = 2,
            status = BatterStatus.BATTING
        )
        val bowler = BowlerState(playerId = event.bowlerId)
        val partnership = PartnershipRecord(
            wicketNo = 1,
            batter1Id = event.strikerId,
            batter2Id = event.nonStrikerId
        )

        val newInnings = InningsState(
            inningsNo = event.inningsNo,
            battingTeamId = event.battingTeamId,
            bowlingTeamId = event.bowlingTeamId,
            strikerId = event.strikerId,
            nonStrikerId = event.nonStrikerId,
            bowlerId = event.bowlerId,
            batters = linkedMapOf(
                event.strikerId to striker,
                event.nonStrikerId to nonStriker
            ),
            bowlers = linkedMapOf(event.bowlerId to bowler),
            currentPartnership = partnership,
            targetRuns = computedTarget,
            status = InningsStatus.IN_PROGRESS
        )

        val updatedList = state.inningsList.filterNot { it.inningsNo == event.inningsNo } + newInnings
        return EngineResult.Ok(
            state.copy(
                status = MatchStatus.LIVE,
                inningsList = updatedList.sortedBy { it.inningsNo },
                currentInningsNo = event.inningsNo
            )
        )
    }

    private fun handleDelivery(state: MatchState, event: Delivery): EngineResult {
        val rules = state.rules
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")

        // 1. Validate context
        if (inn.status != InningsStatus.IN_PROGRESS) {
            return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "Innings is already closed.")
        }
        if (inn.overComplete) {
            return EngineResult.Rejected(ErrorCode.E_OVER_COMPLETE, "Over complete. Select next bowler.")
        }
        val bowlerId = inn.bowlerId
            ?: return EngineResult.Rejected(ErrorCode.E_NO_BOWLER, "Select a bowler before scoring.")
        val strikerId = inn.strikerId
            ?: return EngineResult.Rejected(ErrorCode.E_BATTER_MISSING, "Striker is missing.")
        val nonStrikerId = inn.nonStrikerId
            ?: if (rules.lastManBatting && inn.wickets >= rules.playersPerSide - 1) null
            else return EngineResult.Rejected(ErrorCode.E_BATTER_MISSING, "Non-striker is missing.")

        if (event.batRuns !in 0..7 || event.extraRuns < 0) {
            return EngineResult.Rejected(ErrorCode.E_RUNS_RANGE, "Runs must be between 0 and 7.")
        }
        if (event.extra == ExtraType.WIDE && event.batRuns != 0) {
            return EngineResult.Rejected(ErrorCode.E_RUNS_RANGE, "Wide cannot have runs off the bat.")
        }

        // Validate wicket rules before mutating
        val wicket = event.wicket
        if (wicket != null) {
            if (!isDismissalAllowed(wicket.type, event.extra, inn.freeHitPending, rules)) {
                return EngineResult.Rejected(
                    ErrorCode.E_INVALID_DISMISSAL,
                    "${wicket.type.label} is not allowed on this delivery."
                )
            }
        }

        // 2. Classify delivery
        val isLegal = when (event.extra) {
            ExtraType.WIDE -> !rules.wideRebowl
            ExtraType.NOBALL -> !rules.noballRebowl
            ExtraType.PENALTY -> false
            ExtraType.BYE, ExtraType.LEGBYE, null -> true
        }
        val isBallFaced = event.extra != ExtraType.WIDE && event.extra != ExtraType.PENALTY

        // 3. Compute runs
        val totalExtraRuns = when (event.extra) {
            ExtraType.WIDE -> if (event.extraRuns > 0) event.extraRuns else rules.widePenalty + event.runsRun
            ExtraType.NOBALL -> if (event.extraRuns > 0) event.extraRuns else rules.noballPenalty
            ExtraType.BYE, ExtraType.LEGBYE -> if (event.extraRuns > 0) event.extraRuns else event.runsRun
            ExtraType.PENALTY -> event.extraRuns
            null -> 0
        }
        val batRunsCredited = if (event.extra == null || event.extra == ExtraType.NOBALL) event.batRuns else 0
        val teamRunsAdded = batRunsCredited + totalExtraRuns

        val updatedBatters = inn.batters.toMutableMap()
        val existingStriker = updatedBatters[strikerId] ?: BatterState(strikerId, updatedBatters.size + 1, status = BatterStatus.BATTING)
        val prevBatterRuns = existingStriker.runs

        // 4. Update batter
        val isFour = event.isBoundary && batRunsCredited == 4
        val isSix = event.isBoundary && batRunsCredited == 6
        val isDotForBatter = isBallFaced && batRunsCredited == 0
        val updatedStriker = existingStriker.copy(
            runs = existingStriker.runs + batRunsCredited,
            balls = existingStriker.balls + if (isBallFaced) 1 else 0,
            fours = existingStriker.fours + if (isFour) 1 else 0,
            sixes = existingStriker.sixes + if (isSix) 1 else 0,
            dots = existingStriker.dots + if (isDotForBatter) 1 else 0,
            status = BatterStatus.BATTING
        )
        updatedBatters[strikerId] = updatedStriker

        // 5. Update bowler
        val existingBowler = inn.bowlers[bowlerId] ?: BowlerState(bowlerId)
        val bowlerRunsAdded = when (event.extra) {
            ExtraType.WIDE -> totalExtraRuns
            ExtraType.NOBALL -> rules.noballPenalty + batRunsCredited
            ExtraType.BYE, ExtraType.LEGBYE, ExtraType.PENALTY -> 0
            null -> batRunsCredited
        }
        val isIllegalCount = event.extra == ExtraType.WIDE || event.extra == ExtraType.NOBALL
        val updatedBowler = existingBowler.copy(
            legalBalls = existingBowler.legalBalls + if (isLegal) 1 else 0,
            runsConceded = existingBowler.runsConceded + bowlerRunsAdded,
            wickets = existingBowler.wickets + if (wicket != null && wicket.type.creditedToBowler) 1 else 0,
            wides = existingBowler.wides + if (event.extra == ExtraType.WIDE) 1 else 0,
            noballs = existingBowler.noballs + if (event.extra == ExtraType.NOBALL) 1 else 0,
            dots = existingBowler.dots + if (isLegal && bowlerRunsAdded == 0) 1 else 0,
            foursConceded = existingBowler.foursConceded + if (isFour) 1 else 0,
            sixesConceded = existingBowler.sixesConceded + if (isSix) 1 else 0
        )
        val updatedBowlers = inn.bowlers.toMutableMap()
        updatedBowlers[bowlerId] = updatedBowler

        val newLegalBalls = inn.legalBalls + if (isLegal) 1 else 0
        val newTotalRuns = inn.runs + teamRunsAdded
        val newWickets = inn.wickets + if (wicket != null) 1 else 0

        val overNo = inn.legalBalls / rules.ballsPerOver
        val ballInOver = if (isLegal) ((newLegalBalls - 1) % rules.ballsPerOver) + 1 else 0

        val signals = mutableListOf<Signal>()
        if ((prevBatterRuns < 50 && updatedStriker.runs >= 50) || (prevBatterRuns < 100 && updatedStriker.runs >= 100)) {
            val milestone = if (updatedStriker.runs >= 100) 100 else 50
            signals.add(Signal.Milestone(strikerId, milestone))
        }

        // Update partnership before potential wicket closure
        var partnership = inn.currentPartnership
        var completedPartnerships = inn.partnerships
        if (partnership != null) {
            val b1Add = if (partnership.batter1Id == strikerId) batRunsCredited else 0
            val b2Add = if (partnership.batter2Id == strikerId) batRunsCredited else 0
            partnership = partnership.copy(
                runs = partnership.runs + teamRunsAdded,
                balls = partnership.balls + if (isLegal || event.extra == ExtraType.NOBALL) 1 else 0,
                batter1Runs = partnership.batter1Runs + b1Add,
                batter2Runs = partnership.batter2Runs + b2Add,
                extras = partnership.extras + totalExtraRuns
            )
        }

        // 7. Strike rotation from physically completed runs
        var nextStrikerId: String? = strikerId
        var nextNonStrikerId: String? = nonStrikerId
        if (event.runsRun % 2 == 1 && nextNonStrikerId != null) {
            val temp = nextStrikerId
            nextStrikerId = nextNonStrikerId
            nextNonStrikerId = temp
        }

        // 6. Apply wicket (if present)
        val fallOfWickets = inn.fallOfWickets.toMutableList()
        var awaitingBatterEnd: Boolean? = null
        if (wicket != null) {
            val outId = wicket.outPlayerId ?: strikerId
            val outBatter = updatedBatters[outId]
                ?: return EngineResult.Rejected(ErrorCode.E_BATTER_MISSING, "Dismissed batter not at crease.")
            updatedBatters[outId] = outBatter.copy(
                status = if (wicket.type == DismissalType.RETIRED_OUT) BatterStatus.RETIRED_OUT else BatterStatus.OUT,
                dismissalType = wicket.type,
                dismissedByBowlerId = if (wicket.type.creditedToBowler) bowlerId else null,
                fielderId = wicket.fielderId,
                dismissedDeliveryId = event.id
            )
            fallOfWickets.add(
                FallOfWicket(
                    wicketNo = newWickets,
                    score = newTotalRuns,
                    overText = OversFormatter.format(newLegalBalls, rules.ballsPerOver),
                    playerId = outId
                )
            )
            if (partnership != null) {
                completedPartnerships = completedPartnerships + partnership
            }
            signals.add(Signal.WicketFell(outId, newWickets))

            val isAllOut = newWickets >= rules.maxWickets
            if (isAllOut) {
                if (nextStrikerId == outId) nextStrikerId = null
                if (nextNonStrikerId == outId) nextNonStrikerId = null
                partnership = null
            } else {
                // Determine surviving batter
                val survivorId = if (outId == strikerId) nonStrikerId else strikerId
                // Determine which end the new batter takes
                val newAtStrikerEnd = wicket.nextBatterAtStrikerEnd ?: when (wicket.type) {
                    DismissalType.RUN_OUT -> nextStrikerId == outId
                    else -> true // on caught/bowled/lbw/stumped/hit-wicket, new batter faces unless crossed flag says false
                }
                if (wicket.nextBatterId != null) {
                    val nextOrder = (updatedBatters.values.maxOfOrNull { it.batOrder } ?: 2) + 1
                    updatedBatters[wicket.nextBatterId] = updatedBatters[wicket.nextBatterId]?.copy(
                        status = BatterStatus.BATTING
                    ) ?: BatterState(
                        playerId = wicket.nextBatterId,
                        batOrder = nextOrder,
                        status = BatterStatus.BATTING
                    )
                    if (newAtStrikerEnd) {
                        nextStrikerId = wicket.nextBatterId
                        nextNonStrikerId = survivorId
                    } else {
                        nextStrikerId = survivorId
                        nextNonStrikerId = wicket.nextBatterId
                    }
                    partnership = if (nextStrikerId != null && nextNonStrikerId != null) {
                        PartnershipRecord(
                            wicketNo = newWickets + 1,
                            batter1Id = nextStrikerId,
                            batter2Id = nextNonStrikerId
                        )
                    } else null
                } else {
                    if (newAtStrikerEnd) {
                        nextStrikerId = null
                        nextNonStrikerId = survivorId
                        awaitingBatterEnd = true
                    } else {
                        nextStrikerId = survivorId
                        nextNonStrikerId = null
                        awaitingBatterEnd = false
                    }
                    partnership = null
                }
            }
        }

        // 8. Over completion
        val newOverBowlerRuns = inn.currentOverBowlerRuns + bowlerRunsAdded
        val newOverIllegalCount = inn.currentOverIllegalCount + if (isIllegalCount) 1 else 0
        val chipLabel = formatBallChip(event)
        val newOverBalls = inn.overBalls + BallInOver(
            deliveryId = event.id,
            label = chipLabel,
            batRuns = batRunsCredited,
            extra = event.extra,
            extraRuns = totalExtraRuns,
            isLegal = isLegal,
            isBoundary = event.isBoundary,
            isWicket = wicket != null
        )

        var overCompletedNow = false
        var finalBowlerId: String? = bowlerId
        var finalLastBowlerId = inn.lastBowlerId
        if (isLegal && newLegalBalls % rules.ballsPerOver == 0) {
            overCompletedNow = true
            // Swap ends at end of over
            val temp = nextStrikerId
            nextStrikerId = nextNonStrikerId
            nextNonStrikerId = temp

            // Maiden check: 0 runs charged to bowler and no wides/no-balls
            if (newOverBowlerRuns == 0 && newOverIllegalCount == 0) {
                val curBowler = updatedBowlers[bowlerId]!!
                updatedBowlers[bowlerId] = curBowler.copy(maidens = curBowler.maidens + 1)
            }
            finalLastBowlerId = bowlerId
            finalBowlerId = null
        }

        // 9. Free hit
        val nextFreeHit = when {
            event.extra == ExtraType.NOBALL && rules.freeHitOnNoball -> true
            isLegal -> false
            else -> inn.freeHitPending
        }
        if (nextFreeHit && event.extra == ExtraType.NOBALL) {
            signals.add(Signal.FreeHitNext)
        }

        // 10. Innings end check
        val maxOvers = inn.revisedOvers ?: rules.oversPerInnings
        val targetReached = inn.targetRuns != null && newTotalRuns >= inn.targetRuns
        val allOut = newWickets >= rules.maxWickets
        val oversDone = newLegalBalls >= maxOvers * rules.ballsPerOver

        val endSuggestedReason = when {
            targetReached -> EndReason.TARGET_REACHED
            allOut -> EndReason.ALL_OUT
            oversDone -> EndReason.OVERS_DONE
            else -> null
        }
        if (endSuggestedReason != null) {
            signals.add(Signal.InningsEndSuggested(endSuggestedReason))
        } else if (overCompletedNow) {
            signals.add(Signal.OverCompleted)
        }

        // 11. Projection append
        val record = DeliveryRecord(
            id = event.id,
            seq = event.seq,
            inningsNo = inn.inningsNo,
            overNo = overNo,
            ballInOver = ballInOver,
            deliverySeq = inn.deliveries.size + 1,
            bowlerId = bowlerId,
            strikerId = strikerId,
            nonStrikerId = nonStrikerId ?: "",
            batRuns = batRunsCredited,
            extraType = event.extra,
            extraRuns = totalExtraRuns,
            isLegal = isLegal,
            isBoundaryFour = isFour,
            isBoundarySix = isSix,
            isFreeHit = inn.freeHitPending,
            wicketType = wicket?.type,
            outPlayerId = wicket?.let { it.outPlayerId ?: strikerId },
            fielderId = wicket?.fielderId,
            shotZone = event.shotZone,
            comment = event.comment,
            scoreAfterRuns = newTotalRuns,
            scoreAfterWickets = newWickets,
            label = chipLabel
        )

        val updatedInnings = inn.copy(
            runs = newTotalRuns,
            wickets = newWickets,
            legalBalls = newLegalBalls,
            extrasWide = inn.extrasWide + if (event.extra == ExtraType.WIDE) totalExtraRuns else 0,
            extrasNoball = inn.extrasNoball + if (event.extra == ExtraType.NOBALL) totalExtraRuns else 0,
            extrasBye = inn.extrasBye + if (event.extra == ExtraType.BYE) totalExtraRuns else 0,
            extrasLegbye = inn.extrasLegbye + if (event.extra == ExtraType.LEGBYE) totalExtraRuns else 0,
            extrasPenalty = inn.extrasPenalty + if (event.extra == ExtraType.PENALTY) totalExtraRuns else 0,
            strikerId = nextStrikerId,
            nonStrikerId = nextNonStrikerId,
            bowlerId = finalBowlerId,
            lastBowlerId = finalLastBowlerId,
            overBalls = if (overCompletedNow) emptyList() else newOverBalls,
            currentOverBowlerRuns = if (overCompletedNow) 0 else newOverBowlerRuns,
            currentOverIllegalCount = if (overCompletedNow) 0 else newOverIllegalCount,
            overComplete = overCompletedNow && endSuggestedReason == null,
            awaitingBatterAtStrikerEnd = awaitingBatterEnd,
            batters = updatedBatters,
            bowlers = updatedBowlers,
            deliveries = inn.deliveries + record,
            currentPartnership = partnership,
            partnerships = completedPartnerships,
            fallOfWickets = fallOfWickets,
            freeHitPending = nextFreeHit
        )

        val updatedList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it }
        return EngineResult.Ok(state.copy(inningsList = updatedList), signals)
    }

    private fun handleBowlerSelected(state: MatchState, event: BowlerSelected): EngineResult {
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")
        if (inn.status != InningsStatus.IN_PROGRESS) {
            return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "Innings is closed.")
        }
        if (inn.lastBowlerId == event.bowlerId && inn.overComplete) {
            return EngineResult.Rejected(
                ErrorCode.E_SAME_BOWLER,
                "Bowler cannot bowl consecutive overs."
            )
        }
        val bowler = inn.bowlers[event.bowlerId] ?: BowlerState(event.bowlerId)
        val maxOvers = state.rules.maxOversPerBowler
        if (maxOvers != null && bowler.legalBalls >= maxOvers * state.rules.ballsPerOver) {
            return EngineResult.Rejected(
                ErrorCode.E_BOWLER_QUOTA,
                "Bowler has reached maximum quota of $maxOvers overs."
            )
        }
        val updatedBowlers = inn.bowlers.toMutableMap()
        updatedBowlers[event.bowlerId] = bowler
        val updatedInnings = inn.copy(
            bowlerId = event.bowlerId,
            bowlers = updatedBowlers,
            overComplete = false
        )
        return EngineResult.Ok(
            state.copy(inningsList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it })
        )
    }

    private fun handleBatterArrived(state: MatchState, event: BatterArrived): EngineResult {
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")
        val updatedBatters = inn.batters.toMutableMap()
        val nextOrder = (updatedBatters.values.maxOfOrNull { it.batOrder } ?: 0) + 1
        updatedBatters[event.playerId] = updatedBatters[event.playerId]?.copy(
            status = BatterStatus.BATTING
        ) ?: BatterState(
            playerId = event.playerId,
            batOrder = nextOrder,
            status = BatterStatus.BATTING
        )

        val placeAtStriker = inn.awaitingBatterAtStrikerEnd ?: event.atStrikerEnd
        val newStriker = if (placeAtStriker) event.playerId else inn.strikerId
        val newNonStriker = if (!placeAtStriker) event.playerId else inn.nonStrikerId
        val newPartnership = if (newStriker != null && newNonStriker != null) {
            PartnershipRecord(
                wicketNo = inn.wickets + 1,
                batter1Id = newStriker,
                batter2Id = newNonStriker
            )
        } else inn.currentPartnership

        val updatedInnings = inn.copy(
            strikerId = newStriker,
            nonStrikerId = newNonStriker,
            awaitingBatterAtStrikerEnd = null,
            batters = updatedBatters,
            currentPartnership = newPartnership
        )
        return EngineResult.Ok(
            state.copy(inningsList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it })
        )
    }

    private fun handleStrikeOverride(state: MatchState, event: StrikeOverride): EngineResult {
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")
        val currentStriker = inn.strikerId
        val currentNonStriker = inn.nonStrikerId
        val (newStriker, newNonStriker) = if (event.newStrikerId == currentNonStriker) {
            currentNonStriker to currentStriker
        } else {
            event.newStrikerId to currentNonStriker
        }
        val updatedInnings = inn.copy(strikerId = newStriker, nonStrikerId = newNonStriker)
        return EngineResult.Ok(
            state.copy(inningsList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it })
        )
    }

    private fun handleRetired(state: MatchState, event: Retired): EngineResult {
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")
        val batter = inn.batters[event.playerId]
            ?: return EngineResult.Rejected(ErrorCode.E_BATTER_MISSING, "Batter not found in innings.")
        val updatedBatters = inn.batters.toMutableMap()
        val status = if (event.kind == RetiredKind.HURT) BatterStatus.RETIRED_HURT else BatterStatus.RETIRED_OUT
        updatedBatters[event.playerId] = batter.copy(
            status = status,
            dismissalType = if (event.kind == RetiredKind.OUT) DismissalType.RETIRED_OUT else null
        )
        val newWickets = inn.wickets + if (event.kind == RetiredKind.OUT) 1 else 0
        val wasStriker = inn.strikerId == event.playerId
        var nextStriker = inn.strikerId
        var nextNonStriker = inn.nonStrikerId
        var awaitingEnd: Boolean? = null
        if (event.nextBatterId != null) {
            val order = (updatedBatters.values.maxOfOrNull { it.batOrder } ?: 0) + 1
            updatedBatters[event.nextBatterId] = updatedBatters[event.nextBatterId]?.copy(
                status = BatterStatus.BATTING
            ) ?: BatterState(event.nextBatterId, order, status = BatterStatus.BATTING)
            if (wasStriker) nextStriker = event.nextBatterId else nextNonStriker = event.nextBatterId
        } else {
            if (wasStriker) {
                nextStriker = null
                awaitingEnd = true
            } else {
                nextNonStriker = null
                awaitingEnd = false
            }
        }
        val updatedInnings = inn.copy(
            wickets = newWickets,
            strikerId = nextStriker,
            nonStrikerId = nextNonStriker,
            awaitingBatterAtStrikerEnd = awaitingEnd,
            batters = updatedBatters
        )
        return EngineResult.Ok(
            state.copy(inningsList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it })
        )
    }

    private fun handlePenaltyRuns(state: MatchState, event: PenaltyRuns): EngineResult {
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")
        if (event.runs <= 0) {
            return EngineResult.Rejected(ErrorCode.E_RUNS_RANGE, "Penalty runs must be positive.")
        }
        if (event.awardedToBatting) {
            val updatedInnings = inn.copy(
                runs = inn.runs + event.runs,
                extrasPenalty = inn.extrasPenalty + event.runs
            )
            val signals = mutableListOf<Signal>()
            if (updatedInnings.targetRuns != null && updatedInnings.runs >= updatedInnings.targetRuns) {
                signals.add(Signal.InningsEndSuggested(EndReason.TARGET_REACHED))
            }
            return EngineResult.Ok(
                state.copy(inningsList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it }),
                signals
            )
        } else {
            val teamPenalties = state.teamPenaltyRuns.toMutableMap()
            teamPenalties[inn.bowlingTeamId] = (teamPenalties[inn.bowlingTeamId] ?: 0) + event.runs
            return EngineResult.Ok(state.copy(teamPenaltyRuns = teamPenalties))
        }
    }

    private fun handleSubstitution(state: MatchState, event: Substitution): EngineResult {
        return EngineResult.Ok(state.copy(substitutions = state.substitutions + event))
    }

    private fun handleOverEndedEarly(state: MatchState, event: OverEndedEarly): EngineResult {
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")
        val updatedInnings = inn.copy(
            lastBowlerId = inn.bowlerId,
            bowlerId = null,
            overBalls = emptyList(),
            currentOverBowlerRuns = 0,
            currentOverIllegalCount = 0,
            overComplete = true,
            strikerId = inn.nonStrikerId,
            nonStrikerId = inn.strikerId
        )
        return EngineResult.Ok(
            state.copy(inningsList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it }),
            listOf(Signal.OverCompleted)
        )
    }

    private fun handleTargetRevised(state: MatchState, event: TargetRevised): EngineResult {
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")
        val updatedInnings = inn.copy(
            targetRuns = event.newTarget,
            revisedOvers = event.newOvers ?: inn.revisedOvers
        )
        return EngineResult.Ok(
            state.copy(inningsList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it })
        )
    }

    private fun handleInningsEnded(state: MatchState, event: InningsEnded): EngineResult {
        val inn = state.currentInnings
            ?: return EngineResult.Rejected(ErrorCode.E_INNINGS_CLOSED, "No active innings.")
        val updatedBatters = inn.batters.mapValues { (_, b) ->
            if (b.status == BatterStatus.BATTING) b.copy(status = BatterStatus.NOT_OUT) else b
        }
        val completedPartnerships = if (inn.currentPartnership != null && inn.currentPartnership.balls > 0) {
            inn.partnerships + inn.currentPartnership
        } else inn.partnerships

        val updatedInnings = inn.copy(
            status = InningsStatus.COMPLETED,
            endReason = event.reason,
            overComplete = false,
            batters = updatedBatters,
            partnerships = completedPartnerships,
            currentPartnership = null
        )
        val updatedList = state.inningsList.map { if (it.inningsNo == inn.inningsNo) updatedInnings else it }

        var draft: MatchResultDraft? = null
        var nextStatus = MatchStatus.INNINGS_BREAK
        val signals = mutableListOf<Signal>()

        if (inn.inningsNo >= 2 && updatedList.size >= 2) {
            val first = updatedList.first { it.inningsNo == 1 }
            val second = updatedInnings
            draft = computeResultDraft(first, second, state.rules)
            if (draft.resultType == ResultType.TIE && state.rules.superOverEnabled) {
                signals.add(Signal.SuperOverSuggested)
            }
        }
        if (event.reason == EndReason.ABANDONED) {
            nextStatus = MatchStatus.ABANDONED
            draft = MatchResultDraft(ResultType.ABANDONED, summaryText = "Match abandoned")
        }

        return EngineResult.Ok(
            state.copy(
                status = nextStatus,
                inningsList = updatedList,
                resultDraft = draft
            ),
            signals
        )
    }

    private fun handleMatchEnded(state: MatchState, event: MatchEnded): EngineResult {
        val summary = when (event.resultType) {
            ResultType.WIN -> {
                val margin = when (event.marginType) {
                    MarginType.RUNS -> "${event.marginValue ?: 0} runs"
                    MarginType.WICKETS -> "${event.marginValue ?: 0} wickets"
                    MarginType.SUPER_OVER -> "Super Over"
                    null -> ""
                }
                if (margin.isNotEmpty()) "Won by $margin" else "Match won"
            }
            ResultType.TIE -> "Match tied"
            ResultType.NO_RESULT -> "No result"
            ResultType.ABANDONED -> "Match abandoned"
            ResultType.DRAW -> "Match drawn"
        }
        return EngineResult.Ok(
            state.copy(
                status = if (event.resultType == ResultType.ABANDONED) MatchStatus.ABANDONED else MatchStatus.COMPLETED,
                resultDraft = MatchResultDraft(
                    resultType = event.resultType,
                    winnerTeamId = event.winnerTeamId,
                    marginType = event.marginType,
                    marginValue = event.marginValue,
                    playerOfMatchId = event.playerOfMatchId,
                    summaryText = summary
                )
            )
        )
    }

    fun computeResultDraft(first: InningsState, second: InningsState, rules: RuleSet): MatchResultDraft {
        val target = second.targetRuns ?: (first.runs + 1)
        return when {
            second.runs >= target -> {
                val wicketsLeft = (rules.maxWickets - second.wickets).coerceAtLeast(1)
                MatchResultDraft(
                    resultType = ResultType.WIN,
                    winnerTeamId = second.battingTeamId,
                    marginType = MarginType.WICKETS,
                    marginValue = wicketsLeft,
                    summaryText = "Won by $wicketsLeft wicket${if (wicketsLeft == 1) "" else "s"}"
                )
            }
            second.runs == target - 1 -> {
                MatchResultDraft(
                    resultType = ResultType.TIE,
                    winnerTeamId = null,
                    summaryText = "Match tied"
                )
            }
            else -> {
                val marginRuns = (target - 1) - second.runs
                MatchResultDraft(
                    resultType = ResultType.WIN,
                    winnerTeamId = first.battingTeamId,
                    marginType = MarginType.RUNS,
                    marginValue = marginRuns,
                    summaryText = "Won by $marginRuns run${if (marginRuns == 1) "" else "s"}"
                )
            }
        }
    }

    fun isDismissalAllowed(
        type: DismissalType,
        extra: ExtraType?,
        freeHit: Boolean,
        rules: RuleSet
    ): Boolean {
        if (freeHit) {
            return type == DismissalType.RUN_OUT ||
                type == DismissalType.OBSTRUCTING ||
                type == DismissalType.HIT_BALL_TWICE
        }
        return when (extra) {
            ExtraType.WIDE -> type == DismissalType.STUMPED ||
                type == DismissalType.HIT_WICKET ||
                type == DismissalType.RUN_OUT ||
                type == DismissalType.OBSTRUCTING
            ExtraType.NOBALL -> type == DismissalType.RUN_OUT ||
                type == DismissalType.OBSTRUCTING ||
                type == DismissalType.HIT_BALL_TWICE ||
                (type == DismissalType.CAUGHT && !rules.freeHitOnNoball)
            ExtraType.BYE, ExtraType.LEGBYE -> type == DismissalType.RUN_OUT ||
                type == DismissalType.STUMPED ||
                type == DismissalType.HIT_WICKET ||
                type == DismissalType.OBSTRUCTING
            ExtraType.PENALTY -> false
            null -> true
        }
    }

    private fun formatBallChip(d: Delivery): String {
        val wPrefix = if (d.wicket != null) "W" else ""
        return when (d.extra) {
            ExtraType.WIDE -> if (d.runsRun > 0) "${wPrefix}Wd+${d.runsRun}" else "${wPrefix}Wd"
            ExtraType.NOBALL -> if (d.batRuns > 0) "${wPrefix}Nb+${d.batRuns}" else "${wPrefix}Nb"
            ExtraType.BYE -> "${wPrefix}B${d.runsRun}"
            ExtraType.LEGBYE -> "${wPrefix}LB${d.runsRun}"
            ExtraType.PENALTY -> "P${d.extraRuns}"
            null -> if (d.wicket != null) {
                if (d.batRuns > 0) "W+${d.batRuns}" else "W"
            } else d.batRuns.toString()
        }
    }
}
