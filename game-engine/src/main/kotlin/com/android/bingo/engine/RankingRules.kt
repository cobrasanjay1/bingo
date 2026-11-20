package com.android.bingo.engine

/** Outcome of applying one called number to the sequential-ranking rules. */
data class RankingResult(
    /** Finishing order so far. 1st place first. Persisted as winners_json on the server. */
    val ranking: List<String>,
    /** Whose turn is next, or null when the match is over. */
    val nextTurnId: String?,
    val finished: Boolean,
    /** The one player (if any) who secured a position on THIS call. */
    val securedThisCall: String?
)

/**
 * The single source of truth for who gets which place. The backend, the local bot game and the
 * offline (Nearby) host all call this, so the rules cannot drift apart:
 *
 *  1. Every number is marked on every card.
 *  2. Only the player whose turn it is can secure a position, and only if they have 5 lines
 *     after the call. Other players who also have 5 lines must wait for their own turn.
 *  3. A call secures at most one position. A player never secures a second one.
 *  4. A player with a position leaves the turn rotation; everyone else keeps their original
 *     relative order.
 *  5. The match ends when one player is left (they take the last place) or after 25 calls.
 *     Players still unplaced at that point are placed in turn order, starting after the caller.
 */
object RankingRules {
    const val MAX_CALLS = 25

    /** Next player after [current] in seating order who is in [candidates]. Works when [current] just left the rotation. */
    fun nextAfter(seatOrder: List<String>, candidates: Collection<String>, current: String?): String? {
        if (seatOrder.isEmpty() || candidates.isEmpty()) return null
        val start = seatOrder.indexOf(current) // -1 when current is gone: the scan then begins at seat 0
        for (step in 1..seatOrder.size) {
            val candidate = seatOrder[(start + step) % seatOrder.size]
            if (candidate in candidates) return candidate
        }
        return candidates.first()
    }

    /** [players] sorted in turn order starting after [current]. */
    fun inTurnOrderAfter(seatOrder: List<String>, players: Collection<String>, current: String?): List<String> {
        val start = seatOrder.indexOf(current)
        return (1..seatOrder.size)
            .map { seatOrder[(start + it) % seatOrder.size] }
            .filter { it in players }
    }

    /**
     * @param seatOrder all seated players in their original order (join order)
     * @param ranking positions secured before this call
     * @param currentTurnId the player whose call this is
     * @param lineCounts completed lines per player AFTER the number was marked on every card
     * @param totalCalls how many numbers have been called, including this one
     * @param skipTurn players who are away (disconnected): never handed the turn while others remain
     */
    fun resolveCall(
        seatOrder: List<String>,
        ranking: List<String>,
        currentTurnId: String?,
        lineCounts: Map<String, Int>,
        totalCalls: Int,
        skipTurn: Set<String> = emptySet()
    ): RankingResult {
        val seated = seatOrder.distinct()
        val ranked = ranking.filter { it in seated }.distinct().toMutableList()

        var secured: String? = null
        if (currentTurnId != null &&
            currentTurnId in seated &&
            currentTurnId !in ranked &&
            isWinner(lineCounts[currentTurnId] ?: 0)
        ) {
            ranked.add(currentTurnId)
            secured = currentTurnId
        }

        val active = seated.filter { it !in ranked }
        if (active.size <= 1 || totalCalls >= MAX_CALLS) {
            ranked += inTurnOrderAfter(seated, active, currentTurnId)
            return RankingResult(ranked, null, true, secured)
        }

        val eligible = active.filter { it !in skipTurn }.ifEmpty { active }
        return RankingResult(ranked, nextAfter(seated, eligible, currentTurnId), false, secured)
    }
}
