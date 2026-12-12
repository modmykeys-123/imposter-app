package com.example

import com.example.model.GamePhase
import com.example.model.JsonParsers
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameModelsTest {

    @Test
    fun `parseRoomState parses phase, players, settings, and leaderboard ties`() {
        val json = JSONObject()
            .put("roomCode", "K7M9PQ")
            .put("phase", "MATCH_END")
            .put("hostId", "p1")
            .put("currentRound", 5)
            .put("totalRounds", 5)
            .put("phaseEndsAt", JSONObject.NULL)
            .put("serverNow", 1700000000000L)
            .put("maxImposters", 2)
            .put("canStart", false)
            .put(
                "settings",
                JSONObject()
                    .put("roomName", "Night Table")
                    .put("isPublic", true)
                    .put("imposterCount", 1)
                    .put("totalRounds", 5)
                    .put("category", "Food")
                    .put("imposterClue", true)
                    .put("clueTimeSec", 20)
                    .put("discussionTimeSec", 90)
                    .put("votingTimeSec", 30)
            )
            .put(
                "players",
                JSONArray().put(
                    JSONObject()
                        .put("id", "p1")
                        .put("nickname", "Alex")
                        .put("isHost", true)
                        .put("isReady", true)
                        .put("connected", true)
                        .put("micOn", false)
                        .put("points", 12)
                        .put("roundsAsImposter", 2)
                        .put("roundsWonAsImposter", 1)
                        .put("roundsWonAsCrew", 2)
                        .put("hasVoted", false)
                        .put("readyToVote", false)
                        .put("typedClue", JSONObject.NULL)
                )
            )
            .put("turnOrder", JSONArray())
            .put("currentTurnIndex", 0)
            .put("currentSpeakerId", JSONObject.NULL)
            .put("allowedSpeakerIds", JSONArray().put("p1"))
            .put("votesSubmittedCount", 0)
            .put("readyToVoteCount", 0)
            .put(
                "leaderboard",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("rank", 1)
                            .put("playerId", "p1")
                            .put("nickname", "Alex")
                            .put("points", 12)
                            .put("roundsAsImposter", 2)
                            .put("roundsWonAsImposter", 1)
                            .put("roundsWonAsCrew", 2)
                            .put("connected", true)
                    )
                    .put(
                        JSONObject()
                            .put("rank", 1)
                            .put("playerId", "p2")
                            .put("nickname", "Sam")
                            .put("points", 12)
                            .put("roundsAsImposter", 1)
                            .put("roundsWonAsImposter", 1)
                            .put("roundsWonAsCrew", 2)
                            .put("connected", true)
                    )
            )

        val state = JsonParsers.parseRoomState(json)
        assertEquals(GamePhase.MATCH_END, state.phase)
        assertEquals("K7M9PQ", state.roomCode)
        assertEquals(1, state.players.size)
        assertEquals(2, state.leaderboard?.size)
        assertEquals(1, state.leaderboard?.get(0)?.rank)
        assertEquals(1, state.leaderboard?.get(1)?.rank)
    }

    @Test
    fun `parsePrivateRole keeps secretWord null for imposter`() {
        val impJson = JSONObject()
            .put("round", 2)
            .put("totalRounds", 5)
            .put("category", "Animals")
            .put("isImposter", true)
            .put("secretWord", JSONObject.NULL)
            .put("imposterClue", "Category: Animals • Hint: Jungle")

        val imp = JsonParsers.parsePrivateRole(impJson)
        assertTrue(imp.isImposter)
        assertNull(imp.secretWord)
        assertEquals("Category: Animals • Hint: Jungle", imp.imposterClue)

        val crewJson = JSONObject()
            .put("round", 2)
            .put("totalRounds", 5)
            .put("category", "Animals")
            .put("isImposter", false)
            .put("secretWord", "Tiger")
            .put("imposterClue", JSONObject.NULL)

        val crew = JsonParsers.parsePrivateRole(crewJson)
        assertFalse(crew.isImposter)
        assertEquals("Tiger", crew.secretWord)
        assertNull(crew.imposterClue)
    }
}
