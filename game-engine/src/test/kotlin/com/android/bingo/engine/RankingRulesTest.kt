package com.android.bingo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic audit of the sequential ranking rules (no database, no Android).
 * The backend, the local bot game and the Nearby host all use RankingRules.resolveCall.
 */
class RankingRulesTest {

    private fun seats(n: Int) = (1..n).map { "P$it" }

    private fun counts(seats: List<String>, vararg overrides: Pair<String, Int>, default: Int = 0): Map<String, Int> =
        seats.associateWith { default } + overrides.toMap()

    // ---- required scenarios -------------------------------------------------------------

    @Test
    fun twoPlayersNeedSameFinalNumber_onlyTheCurrentPlayerWins() {
        val s = seats(2)
        val r = RankingRules.resolveCall(s, emptyList(), "P1", counts(s, default = 5), totalCalls = 21)
        assertEquals("P1", r.securedThisCall)
        assertEquals(listOf("P1", "P2"), r.ranking) // P2 is simply the last one standing, not a second winner on this call
        assertTrue(r.finished)
        assertNull(r.nextTurnId)
    }

    @Test
    fun threePlayersNeedSameFinalNumber_currentWinsFirstAndTheRestContinue() {
        val s = seats(3)
        val r = RankingRules.resolveCall(s, emptyList(), "P3", counts(s, default = 5), totalCalls = 21)
        assertEquals("P3", r.securedThisCall)
        assertEquals(listOf("P3"), r.ranking)
        assertFalse(r.finished)
        assertEquals("P1", r.nextTurnId) // wraps to the next unfinished player
    }

    @Test
    fun currentPlayerWinsAndIsRemoved_nextTurnGoesToTheNextEligiblePlayer() {
        val s = seats(4)
        // P2 wins: next is P3
        val r1 = RankingRules.resolveCall(s, emptyList(), "P2", counts(s, "P2" to 5), 10)
        assertEquals(listOf("P2"), r1.ranking)
        assertEquals("P3", r1.nextTurnId)
        // P4 then wins: P2 is already out of the rotation, so the turn wraps to P1
        val r2 = RankingRules.resolveCall(s, r1.ranking, "P4", counts(s, "P2" to 5, "P4" to 5), 11)
        assertEquals(listOf("P2", "P4"), r2.ranking)
        assertEquals("P1", r2.nextTurnId)
        // original relative order P1, P3 is kept: P1 -> P3 -> P1 ...
        assertEquals("P3", RankingRules.nextAfter(s, listOf("P1", "P3"), "P1"))
        assertEquals("P1", RankingRules.nextAfter(s, listOf("P1", "P3"), "P3"))
    }

    @Test
    fun playerWinsAfterAnotherPlayerHasAlreadyBeenEliminated() {
        val s = seats(4)
        // P2 already holds 1st place; P1 now wins. The turn must skip P2 and go to P3.
        val r = RankingRules.resolveCall(s, listOf("P2"), "P1", counts(s, "P2" to 5, "P1" to 5), 14)
        assertEquals("P1", r.securedThisCall)
        assertEquals(listOf("P2", "P1"), r.ranking)
        assertEquals("P3", r.nextTurnId)
        assertFalse(r.finished)
    }

    @Test
    fun manyPlayersCompleteTheFifthLineOnTheSameCall_onlyTheCurrentPlayerGetsThePosition() {
        val s = seats(5)
        val first = RankingRules.resolveCall(s, emptyList(), "P2", counts(s, default = 5), 21)
        assertEquals(listOf("P2"), first.ranking)
        assertEquals("P2", first.securedThisCall)
        // The others (all with 5 lines) must wait for their own turn, one position per call.
        val second = RankingRules.resolveCall(s, first.ranking, first.nextTurnId, counts(s, default = 5), 22)
        assertEquals("P3", second.securedThisCall)
        assertEquals(listOf("P2", "P3"), second.ranking)
    }

    @Test
    fun lastRemainingPlayerReceivesTheFinalPosition_evenWithoutBingo() {
        val s = seats(3)
        val r = RankingRules.resolveCall(s, listOf("P1"), "P2", counts(s, "P1" to 5, "P2" to 5, "P3" to 1), 18)
        assertEquals(listOf("P1", "P2", "P3"), r.ranking)
        assertTrue(r.finished)
        assertNull(r.nextTurnId)
    }

    @Test
    fun gameReaches25CallsWithoutEveryoneCompletingBingo_unplacedPlayersAreRankedInTurnOrderAfterTheCaller() {
        val s = seats(5)
        // Call 25 by P3, who is the only one with 5 lines.
        val r = RankingRules.resolveCall(s, emptyList(), "P3", counts(s, "P3" to 5), totalCalls = 25)
        assertTrue(r.finished)
        assertEquals(listOf("P3", "P4", "P5", "P1", "P2"), r.ranking)
        // Call 25 by a player with fewer than 5 lines: nobody secures, everyone is still placed exactly once.
        val none = RankingRules.resolveCall(s, emptyList(), "P5", counts(s, default = 4), totalCalls = 25)
        assertNull(none.securedThisCall)
        assertEquals(listOf("P1", "P2", "P3", "P4", "P5"), none.ranking)
        assertEquals(5, none.ranking.toSet().size)
    }

    // ---- the ten audit rules ------------------------------------------------------------

    @Test
    fun onlyTheCurrentPlayerCanSecure_otherPlayersWithFiveLinesWait() {
        val s = seats(3)
        // P1 is current with 4 lines; P2 and P3 already have 5, but it is not their turn.
        val r = RankingRules.resolveCall(s, emptyList(), "P1", counts(s, "P1" to 4, "P2" to 5, "P3" to 5), 20)
        assertNull(r.securedThisCall)
        assertTrue(r.ranking.isEmpty())
        assertEquals("P2", r.nextTurnId)
        // When P2's turn comes, P2 secures the position without needing a new line.
        val r2 = RankingRules.resolveCall(s, r.ranking, "P2", counts(s, "P1" to 4, "P2" to 5, "P3" to 5), 21)
        assertEquals("P2", r2.securedThisCall)
    }

    @Test
    fun aPlayerNeverSecuresASecondPosition() {
        val s = seats(4)
        // Stale turn pointing at an already ranked player must not add a duplicate position.
        val r = RankingRules.resolveCall(s, listOf("P1"), "P1", counts(s, default = 5), 22)
        assertNull(r.securedThisCall)
        assertEquals(1, r.ranking.count { it == "P1" })
        // Duplicate ids in a persisted ranking are collapsed.
        val dup = RankingRules.resolveCall(s, listOf("P1", "P1"), "P2", counts(s, "P2" to 5), 22)
        assertEquals(listOf("P1", "P2"), dup.ranking)
    }

    @Test
    fun aSingleCallNeverAwardsMoreThanOnePosition_acrossTwoToFivePlayers() {
        for (n in 2..5) {
            val s = seats(n)
            for (current in s) {
                val r = RankingRules.resolveCall(s, emptyList(), current, counts(s, default = 5), 21)
                assertEquals("n=$n current=$current", current, r.securedThisCall)
                // before the "last standing" placement only the current player holds a position
                if (!r.finished) assertEquals(listOf(current), r.ranking)
            }
        }
    }

    @Test
    fun fullMatchSimulationForTwoToFivePlayers_everyoneRankedOnceAndOrderFollowsTheTurnRotation() {
        for (n in 2..5) {
            val s = seats(n)
            var ranking = emptyList<String>()
            var current: String? = s.first()
            var call = 21 // all players need the same final number: everybody has 5 lines from call 21 on
            val callers = mutableListOf<String>()
            var finished = false
            while (!finished) {
                callers += current!!
                val r = RankingRules.resolveCall(s, ranking, current, counts(s, default = 5), call++)
                assertTrue("one position per call (n=$n)", r.ranking.size - ranking.size <= if (r.finished) 2 else 1)
                ranking = r.ranking
                current = r.nextTurnId
                finished = r.finished
                assertTrue("never exceeds 25 calls (n=$n)", call <= 27)
            }
            assertEquals("everyone placed exactly once (n=$n)", s.toSet(), ranking.toSet())
            assertEquals("no duplicate positions (n=$n)", n, ranking.size)
            assertEquals("finishing order equals turn order (n=$n)", s, ranking) // P1 called first, then P2, ...
            assertEquals("every player but the last one made exactly one winning call (n=$n)", n - 1, callers.size)
        }
    }

    @Test
    fun disconnectedPlayersAreSkippedForTheTurnButStillRanked() {
        val s = seats(4)
        val r = RankingRules.resolveCall(s, emptyList(), "P1", counts(s, "P1" to 5), 12, skipTurn = setOf("P2"))
        assertEquals("P3", r.nextTurnId)
        // if everyone left is away, the turn still goes somewhere (the timer auto-plays)
        val all = RankingRules.resolveCall(s, emptyList(), "P1", counts(s, "P1" to 5), 12, skipTurn = setOf("P2", "P3", "P4"))
        assertEquals("P2", all.nextTurnId)
    }

    @Test
    fun nextAfterHandlesACurrentPlayerWhoIsNoLongerSeated() {
        val s = seats(3)
        assertEquals("P1", RankingRules.nextAfter(s, listOf("P1", "P3"), "GONE"))
        assertNull(RankingRules.nextAfter(s, emptyList(), "P1"))
    }
}
