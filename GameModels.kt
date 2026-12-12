package com.example.model

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

enum class GamePhase(val wireName: String, val displayLabel: String) {
    LOBBY("LOBBY", "Lobby"),
    ROLE_REVEAL("ROLE_REVEAL", "Role Reveal"),
    CLUE_TURNS("CLUE_TURNS", "Clue Turns"),
    DISCUSSION("DISCUSSION", "Discussion"),
    VOTING("VOTING", "Voting"),
    IMPOSTER_GUESS("IMPOSTER_GUESS", "Final Guess"),
    ROUND_RESULT("ROUND_RESULT", "Round Result"),
    MATCH_END("MATCH_END", "Leaderboard");

    companion object {
        fun fromWire(value: String?): GamePhase =
            entries.firstOrNull { it.wireName == value } ?: LOBBY
    }
}

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    OFFLINE,
    UNREACHABLE
}

enum class AudioRoute {
    EARPIECE,
    SPEAKER,
    BLUETOOTH
}

@Immutable
data class PlayerInfo(
    val id: String,
    val nickname: String,
    val isHost: Boolean,
    val isReady: Boolean,
    val connected: Boolean,
    val micOn: Boolean,
    val points: Int,
    val roundsAsImposter: Int,
    val roundsWonAsImposter: Int,
    val roundsWonAsCrew: Int,
    val hasVoted: Boolean,
    val readyToVote: Boolean,
    val typedClue: String?
)

@Immutable
data class RoomSettings(
    val roomName: String,
    val isPublic: Boolean,
    val imposterCount: Int,
    val totalRounds: Int,
    val category: String,
    val imposterClue: Boolean,
    val clueTimeSec: Int,
    val discussionTimeSec: Int,
    val votingTimeSec: Int
)

@Immutable
data class VotingOutcome(
    val ejectedPlayerId: String?,
    val ejectedPlayerName: String?,
    val wasImposter: Boolean,
    val caughtImposterId: String?,
    val isTie: Boolean,
    val zeroVotes: Boolean,
    val voteCounts: Map<String, Int>,
    val votesByVoter: Map<String, String>
)

@Immutable
data class RoundResult(
    val round: Int,
    val totalRounds: Int,
    val winner: String,
    val reason: String,
    val secretWord: String,
    val category: String,
    val imposterIds: List<String>,
    val ejectedPlayerId: String?,
    val caughtImposterId: String?,
    val imposterGuess: String?,
    val imposterGuessCorrect: Boolean,
    val pointsDelta: Map<String, Int>,
    val noPoints: Boolean
)

@Immutable
data class LeaderboardEntry(
    val rank: Int,
    val playerId: String,
    val nickname: String,
    val points: Int,
    val roundsAsImposter: Int,
    val roundsWonAsImposter: Int,
    val roundsWonAsCrew: Int,
    val connected: Boolean
)

@Immutable
data class RoomState(
    val roomCode: String,
    val phase: GamePhase,
    val hostId: String,
    val currentRound: Int,
    val totalRounds: Int,
    val phaseEndsAt: Long?,
    val serverNow: Long,
    val maxImposters: Int,
    val canStart: Boolean,
    val settings: RoomSettings,
    val players: List<PlayerInfo>,
    val turnOrder: List<String>,
    val currentTurnIndex: Int,
    val currentSpeakerId: String?,
    val allowedSpeakerIds: List<String>,
    val votesSubmittedCount: Int,
    val readyToVoteCount: Int,
    val caughtImposterId: String?,
    val lastVotingOutcome: VotingOutcome?,
    val lastRoundResult: RoundResult?,
    val leaderboard: List<LeaderboardEntry>?
)

@Immutable
data class PublicRoomItem(
    val roomCode: String,
    val roomName: String,
    val hostName: String,
    val playerCount: Int,
    val maxPlayers: Int,
    val phase: GamePhase,
    val joinable: Boolean
)

@Immutable
data class PrivateRole(
    val round: Int,
    val totalRounds: Int,
    val category: String,
    val isImposter: Boolean,
    val secretWord: String?,
    val imposterClue: String?
)

@Immutable
data class WebRtcSignal(
    val type: String,
    val fromPlayerId: String,
    val sdpType: String?,
    val sdp: String?,
    val candidateMid: String?,
    val candidateMLineIndex: Int?,
    val candidateSdp: String?
)

@Immutable
data class LocalPreferences(
    val nickname: String,
    val serverUrl: String,
    val soundEnabled: Boolean,
    val vibrationEnabled: Boolean,
    val lastRoomCode: String?,
    val lastPlayerId: String?,
    val lastPlayerToken: String?
)

object JsonParsers {
    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val v = optString(key, "")
        return v.ifEmpty { null }
    }

    fun parsePlayer(obj: JSONObject): PlayerInfo = PlayerInfo(
        id = obj.optString("id"),
        nickname = obj.optString("nickname"),
        isHost = obj.optBoolean("isHost"),
        isReady = obj.optBoolean("isReady"),
        connected = obj.optBoolean("connected", true),
        micOn = obj.optBoolean("micOn", false),
        points = obj.optInt("points", 0),
        roundsAsImposter = obj.optInt("roundsAsImposter", 0),
        roundsWonAsImposter = obj.optInt("roundsWonAsImposter", 0),
        roundsWonAsCrew = obj.optInt("roundsWonAsCrew", 0),
        hasVoted = obj.optBoolean("hasVoted", false),
        readyToVote = obj.optBoolean("readyToVote", false),
        typedClue = obj.optStringOrNull("typedClue")
    )

    fun parseSettings(obj: JSONObject): RoomSettings = RoomSettings(
        roomName = obj.optString("roomName", "Secret Table"),
        isPublic = obj.optBoolean("isPublic", true),
        imposterCount = obj.optInt("imposterCount", 1),
        totalRounds = obj.optInt("totalRounds", 5),
        category = obj.optString("category", "Random"),
        imposterClue = obj.optBoolean("imposterClue", true),
        clueTimeSec = obj.optInt("clueTimeSec", 20),
        discussionTimeSec = obj.optInt("discussionTimeSec", 90),
        votingTimeSec = obj.optInt("votingTimeSec", 30)
    )

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotEmpty() }
    }

    private fun parseIntMap(obj: JSONObject?): Map<String, Int> {
        if (obj == null) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = obj.optInt(k, 0)
        }
        return out
    }

    private fun parseStringMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = LinkedHashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = obj.optString(k, "")
        }
        return out
    }

    fun parseVotingOutcome(obj: JSONObject?): VotingOutcome? {
        if (obj == null) return null
        return VotingOutcome(
            ejectedPlayerId = obj.optStringOrNull("ejectedPlayerId"),
            ejectedPlayerName = obj.optStringOrNull("ejectedPlayerName"),
            wasImposter = obj.optBoolean("wasImposter", false),
            caughtImposterId = obj.optStringOrNull("caughtImposterId"),
            isTie = obj.optBoolean("isTie", false),
            zeroVotes = obj.optBoolean("zeroVotes", false),
            voteCounts = parseIntMap(obj.optJSONObject("voteCounts")),
            votesByVoter = parseStringMap(obj.optJSONObject("votesByVoter"))
        )
    }

    fun parseRoundResult(obj: JSONObject?): RoundResult? {
        if (obj == null) return null
        return RoundResult(
            round = obj.optInt("round", 1),
            totalRounds = obj.optInt("totalRounds", 5),
            winner = obj.optString("winner", "NONE"),
            reason = obj.optString("reason", ""),
            secretWord = obj.optString("secretWord", ""),
            category = obj.optString("category", ""),
            imposterIds = parseStringList(obj.optJSONArray("imposterIds")),
            ejectedPlayerId = obj.optStringOrNull("ejectedPlayerId"),
            caughtImposterId = obj.optStringOrNull("caughtImposterId"),
            imposterGuess = obj.optStringOrNull("imposterGuess"),
            imposterGuessCorrect = obj.optBoolean("imposterGuessCorrect", false),
            pointsDelta = parseIntMap(obj.optJSONObject("pointsDelta")),
            noPoints = obj.optBoolean("noPoints", false)
        )
    }

    fun parseLeaderboard(arr: JSONArray?): List<LeaderboardEntry>? {
        if (arr == null) return null
        return List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            LeaderboardEntry(
                rank = obj.optInt("rank", idx + 1),
                playerId = obj.optString("playerId"),
                nickname = obj.optString("nickname"),
                points = obj.optInt("points", 0),
                roundsAsImposter = obj.optInt("roundsAsImposter", 0),
                roundsWonAsImposter = obj.optInt("roundsWonAsImposter", 0),
                roundsWonAsCrew = obj.optInt("roundsWonAsCrew", 0),
                connected = obj.optBoolean("connected", true)
            )
        }
    }

    fun parseRoomState(obj: JSONObject): RoomState {
        val playersArr = obj.optJSONArray("players") ?: JSONArray()
        val players = List(playersArr.length()) { idx -> parsePlayer(playersArr.getJSONObject(idx)) }
        val endsAt = if (obj.isNull("phaseEndsAt")) null else obj.optLong("phaseEndsAt", 0L).takeIf { it > 0L }

        return RoomState(
            roomCode = obj.optString("roomCode"),
            phase = GamePhase.fromWire(obj.optString("phase")),
            hostId = obj.optString("hostId"),
            currentRound = obj.optInt("currentRound", 0),
            totalRounds = obj.optInt("totalRounds", 5),
            phaseEndsAt = endsAt,
            serverNow = obj.optLong("serverNow", System.currentTimeMillis()),
            maxImposters = obj.optInt("maxImposters", 1),
            canStart = obj.optBoolean("canStart", false),
            settings = parseSettings(obj.optJSONObject("settings") ?: JSONObject()),
            players = players,
            turnOrder = parseStringList(obj.optJSONArray("turnOrder")),
            currentTurnIndex = obj.optInt("currentTurnIndex", 0),
            currentSpeakerId = obj.optStringOrNull("currentSpeakerId"),
            allowedSpeakerIds = parseStringList(obj.optJSONArray("allowedSpeakerIds")),
            votesSubmittedCount = obj.optInt("votesSubmittedCount", 0),
            readyToVoteCount = obj.optInt("readyToVoteCount", 0),
            caughtImposterId = obj.optStringOrNull("caughtImposterId"),
            lastVotingOutcome = parseVotingOutcome(obj.optJSONObject("lastVotingOutcome")),
            lastRoundResult = parseRoundResult(obj.optJSONObject("lastRoundResult")),
            leaderboard = parseLeaderboard(obj.optJSONArray("leaderboard"))
        )
    }

    fun parsePublicRooms(arr: JSONArray?): List<PublicRoomItem> {
        if (arr == null) return emptyList()
        return List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            PublicRoomItem(
                roomCode = obj.optString("roomCode"),
                roomName = obj.optString("roomName"),
                hostName = obj.optString("hostName"),
                playerCount = obj.optInt("playerCount", 1),
                maxPlayers = obj.optInt("maxPlayers", 6),
                phase = GamePhase.fromWire(obj.optString("phase")),
                joinable = obj.optBoolean("joinable", false)
            )
        }
    }

    fun parsePrivateRole(obj: JSONObject): PrivateRole = PrivateRole(
        round = obj.optInt("round", 1),
        totalRounds = obj.optInt("totalRounds", 5),
        category = obj.optString("category", ""),
        isImposter = obj.optBoolean("isImposter", false),
        secretWord = obj.optStringOrNull("secretWord"),
        imposterClue = obj.optStringOrNull("imposterClue")
    )
}
