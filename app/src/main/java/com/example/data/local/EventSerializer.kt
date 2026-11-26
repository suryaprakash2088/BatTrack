package com.example.data.local

import com.example.engine.*
import org.json.JSONArray
import org.json.JSONObject

object EventSerializer {

    fun toJson(event: ScoringEvent): String {
        val obj = JSONObject()
        obj.put("schemaVersion", event.schemaVersion)
        obj.put("id", event.id)
        obj.put("seq", event.seq)
        obj.put("clientTs", event.clientTs)
        obj.put("leaseEpoch", event.leaseEpoch)

        when (event) {
            is MatchStarted -> {
                obj.put("type", "MATCH_STARTED")
                obj.put("sideATeamId", event.sideATeamId)
                obj.put("sideBTeamId", event.sideBTeamId)
                obj.put("tossWinnerTeamId", event.tossWinnerTeamId)
                obj.put("decision", event.decision.name)
            }
            is InningsStarted -> {
                obj.put("type", "INNINGS_STARTED")
                obj.put("inningsNo", event.inningsNo)
                obj.put("battingTeamId", event.battingTeamId)
                obj.put("bowlingTeamId", event.bowlingTeamId)
                obj.put("strikerId", event.strikerId)
                obj.put("nonStrikerId", event.nonStrikerId)
                obj.put("bowlerId", event.bowlerId)
                if (event.targetRuns != null) obj.put("targetRuns", event.targetRuns)
            }
            is Delivery -> {
                obj.put("type", "DELIVERY")
                obj.put("batRuns", event.batRuns)
                if (event.extra != null) obj.put("extra", event.extra.name)
                obj.put("extraRuns", event.extraRuns)
                obj.put("isBoundary", event.isBoundary)
                obj.put("runsRun", event.runsRun)
                if (event.shotZone != null) obj.put("shotZone", event.shotZone)
                if (event.comment != null) obj.put("comment", event.comment)
                if (event.wicket != null) {
                    val w = JSONObject()
                    w.put("type", event.wicket.type.name)
                    if (event.wicket.outPlayerId != null) w.put("outPlayerId", event.wicket.outPlayerId)
                    if (event.wicket.fielderId != null) w.put("fielderId", event.wicket.fielderId)
                    if (event.wicket.nextBatterId != null) w.put("nextBatterId", event.wicket.nextBatterId)
                    if (event.wicket.nextBatterAtStrikerEnd != null) {
                        w.put("nextBatterAtStrikerEnd", event.wicket.nextBatterAtStrikerEnd)
                    }
                    obj.put("wicket", w)
                }
            }
            is BowlerSelected -> {
                obj.put("type", "BOWLER_SELECTED")
                obj.put("bowlerId", event.bowlerId)
            }
            is BatterArrived -> {
                obj.put("type", "BATTER_ARRIVED")
                obj.put("playerId", event.playerId)
                obj.put("atStrikerEnd", event.atStrikerEnd)
            }
            is StrikeOverride -> {
                obj.put("type", "STRIKE_OVERRIDE")
                obj.put("newStrikerId", event.newStrikerId)
            }
            is Retired -> {
                obj.put("type", "RETIRED")
                obj.put("playerId", event.playerId)
                obj.put("kind", event.kind.name)
                if (event.nextBatterId != null) obj.put("nextBatterId", event.nextBatterId)
            }
            is PenaltyRuns -> {
                obj.put("type", "PENALTY_RUNS")
                obj.put("runs", event.runs)
                obj.put("awardedToBatting", event.awardedToBatting)
            }
            is Substitution -> {
                obj.put("type", "SUBSTITUTION")
                obj.put("outPlayerId", event.outPlayerId)
                obj.put("inPlayerId", event.inPlayerId)
                obj.put("role", event.role)
            }
            is OverEndedEarly -> {
                obj.put("type", "OVER_ENDED_EARLY")
                obj.put("reason", event.reason)
            }
            is TargetRevised -> {
                obj.put("type", "TARGET_REVISED")
                obj.put("newTarget", event.newTarget)
                if (event.newOvers != null) obj.put("newOvers", event.newOvers)
                obj.put("reason", event.reason)
            }
            is InningsEnded -> {
                obj.put("type", "INNINGS_ENDED")
                obj.put("reason", event.reason.name)
            }
            is MatchEnded -> {
                obj.put("type", "MATCH_ENDED")
                obj.put("resultType", event.resultType.name)
                if (event.winnerTeamId != null) obj.put("winnerTeamId", event.winnerTeamId)
                if (event.marginType != null) obj.put("marginType", event.marginType.name)
                if (event.marginValue != null) obj.put("marginValue", event.marginValue)
                if (event.playerOfMatchId != null) obj.put("playerOfMatchId", event.playerOfMatchId)
            }
            is EventVoided -> {
                obj.put("type", "EVENT_VOIDED")
                obj.put("targetEventId", event.targetEventId)
                if (event.replacementEvent != null) {
                    obj.put("replacementEvent", JSONObject(toJson(event.replacementEvent)))
                }
            }
        }
        return obj.toString()
    }

    fun fromJson(json: String): ScoringEvent {
        val obj = JSONObject(json)
        val id = obj.getString("id")
        val seq = obj.getLong("seq")
        val schemaVersion = obj.optInt("schemaVersion", 1)
        val clientTs = obj.optLong("clientTs", 0L)
        val leaseEpoch = obj.optInt("leaseEpoch", 1)
        return when (obj.getString("type")) {
            "MATCH_STARTED" -> MatchStarted(
                id = id,
                seq = seq,
                sideATeamId = obj.getString("sideATeamId"),
                sideBTeamId = obj.getString("sideBTeamId"),
                tossWinnerTeamId = obj.getString("tossWinnerTeamId"),
                decision = TossDecision.valueOf(obj.getString("decision")),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "INNINGS_STARTED" -> InningsStarted(
                id = id,
                seq = seq,
                inningsNo = obj.getInt("inningsNo"),
                battingTeamId = obj.getString("battingTeamId"),
                bowlingTeamId = obj.getString("bowlingTeamId"),
                strikerId = obj.getString("strikerId"),
                nonStrikerId = obj.getString("nonStrikerId"),
                bowlerId = obj.getString("bowlerId"),
                targetRuns = if (obj.has("targetRuns")) obj.getInt("targetRuns") else null,
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "DELIVERY" -> {
                val wObj = obj.optJSONObject("wicket")
                val wicket = wObj?.let {
                    WicketInput(
                        type = DismissalType.valueOf(it.getString("type")),
                        outPlayerId = it.optString("outPlayerId").takeIf { s -> s.isNotEmpty() },
                        fielderId = it.optString("fielderId").takeIf { s -> s.isNotEmpty() },
                        nextBatterId = it.optString("nextBatterId").takeIf { s -> s.isNotEmpty() },
                        nextBatterAtStrikerEnd = if (it.has("nextBatterAtStrikerEnd")) it.getBoolean("nextBatterAtStrikerEnd") else null
                    )
                }
                Delivery(
                    id = id,
                    seq = seq,
                    batRuns = obj.getInt("batRuns"),
                    extra = obj.optString("extra").takeIf { it.isNotEmpty() }?.let { ExtraType.valueOf(it) },
                    extraRuns = obj.optInt("extraRuns", 0),
                    isBoundary = obj.optBoolean("isBoundary", false),
                    wicket = wicket,
                    shotZone = if (obj.has("shotZone")) obj.getInt("shotZone") else null,
                    runsRun = obj.optInt("runsRun", 0),
                    comment = obj.optString("comment").takeIf { it.isNotEmpty() },
                    schemaVersion = schemaVersion,
                    clientTs = clientTs,
                    leaseEpoch = leaseEpoch
                )
            }
            "BOWLER_SELECTED" -> BowlerSelected(
                id = id,
                seq = seq,
                bowlerId = obj.getString("bowlerId"),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "BATTER_ARRIVED" -> BatterArrived(
                id = id,
                seq = seq,
                playerId = obj.getString("playerId"),
                atStrikerEnd = obj.optBoolean("atStrikerEnd", true),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "STRIKE_OVERRIDE" -> StrikeOverride(
                id = id,
                seq = seq,
                newStrikerId = obj.getString("newStrikerId"),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "RETIRED" -> Retired(
                id = id,
                seq = seq,
                playerId = obj.getString("playerId"),
                kind = RetiredKind.valueOf(obj.getString("kind")),
                nextBatterId = obj.optString("nextBatterId").takeIf { it.isNotEmpty() },
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "PENALTY_RUNS" -> PenaltyRuns(
                id = id,
                seq = seq,
                runs = obj.getInt("runs"),
                awardedToBatting = obj.optBoolean("awardedToBatting", true),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "SUBSTITUTION" -> Substitution(
                id = id,
                seq = seq,
                outPlayerId = obj.getString("outPlayerId"),
                inPlayerId = obj.getString("inPlayerId"),
                role = obj.getString("role"),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "OVER_ENDED_EARLY" -> OverEndedEarly(
                id = id,
                seq = seq,
                reason = obj.optString("reason", "Over ended early"),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "TARGET_REVISED" -> TargetRevised(
                id = id,
                seq = seq,
                newTarget = obj.getInt("newTarget"),
                newOvers = if (obj.has("newOvers")) obj.getInt("newOvers") else null,
                reason = obj.optString("reason", "Revised"),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "INNINGS_ENDED" -> InningsEnded(
                id = id,
                seq = seq,
                reason = EndReason.valueOf(obj.getString("reason")),
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "MATCH_ENDED" -> MatchEnded(
                id = id,
                seq = seq,
                resultType = ResultType.valueOf(obj.getString("resultType")),
                winnerTeamId = obj.optString("winnerTeamId").takeIf { it.isNotEmpty() },
                marginType = obj.optString("marginType").takeIf { it.isNotEmpty() }?.let { MarginType.valueOf(it) },
                marginValue = if (obj.has("marginValue")) obj.getInt("marginValue") else null,
                playerOfMatchId = obj.optString("playerOfMatchId").takeIf { it.isNotEmpty() },
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            "EVENT_VOIDED" -> EventVoided(
                id = id,
                seq = seq,
                targetEventId = obj.getString("targetEventId"),
                replacementEvent = obj.optJSONObject("replacementEvent")?.let { fromJson(it.toString()) },
                schemaVersion = schemaVersion,
                clientTs = clientTs,
                leaseEpoch = leaseEpoch
            )
            else -> error("Unknown ScoringEvent type: ${obj.getString("type")}")
        }
    }

    fun eventTypeName(event: ScoringEvent): String = when (event) {
        is MatchStarted -> "MATCH_STARTED"
        is InningsStarted -> "INNINGS_STARTED"
        is Delivery -> "DELIVERY"
        is BowlerSelected -> "BOWLER_SELECTED"
        is BatterArrived -> "BATTER_ARRIVED"
        is StrikeOverride -> "STRIKE_OVERRIDE"
        is Retired -> "RETIRED"
        is PenaltyRuns -> "PENALTY_RUNS"
        is Substitution -> "SUBSTITUTION"
        is OverEndedEarly -> "OVER_ENDED_EARLY"
        is TargetRevised -> "TARGET_REVISED"
        is InningsEnded -> "INNINGS_ENDED"
        is MatchEnded -> "MATCH_ENDED"
        is EventVoided -> "EVENT_VOIDED"
    }

    fun parsePowerplays(json: String): List<PowerplayRange> {
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PowerplayRange(o.getInt("fromOver"), o.getInt("toOver"))
            }
        }.getOrDefault(listOf(PowerplayRange(1, 6)))
    }

    fun powerplaysToJson(ranges: List<PowerplayRange>): String {
        val arr = JSONArray()
        ranges.forEach { r ->
            arr.put(JSONObject().apply {
                put("fromOver", r.fromOver)
                put("toOver", r.toOver)
            })
        }
        return arr.toString()
    }
}

fun RuleSetEntity.toDomain(): RuleSet = RuleSet(
    id = id,
    name = name,
    version = version,
    oversPerInnings = oversPerInnings,
    ballsPerOver = ballsPerOver,
    playersPerSide = playersPerSide,
    maxOversPerBowler = maxOversPerBowler,
    widePenalty = widePenalty,
    noballPenalty = noballPenalty,
    wideRebowl = wideRebowl,
    noballRebowl = noballRebowl,
    freeHitOnNoball = freeHitOnNoball,
    powerplays = EventSerializer.parsePowerplays(powerplayJson),
    lastManBatting = lastManBatting,
    superOverEnabled = superOverEnabled
)

fun RuleSet.toEntity(isSystemPreset: Boolean = false, updatedAt: Long = System.currentTimeMillis()): RuleSetEntity =
    RuleSetEntity(
        id = id,
        name = name,
        version = version,
        oversPerInnings = oversPerInnings,
        ballsPerOver = ballsPerOver,
        playersPerSide = playersPerSide,
        maxOversPerBowler = maxOversPerBowler,
        widePenalty = widePenalty,
        noballPenalty = noballPenalty,
        wideRebowl = wideRebowl,
        noballRebowl = noballRebowl,
        freeHitOnNoball = freeHitOnNoball,
        powerplayJson = EventSerializer.powerplaysToJson(powerplays),
        lastManBatting = lastManBatting,
        superOverEnabled = superOverEnabled,
        isSystemPreset = isSystemPreset,
        updatedAt = updatedAt
    )
