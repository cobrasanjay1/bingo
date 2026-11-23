package com.android.bingo.engine

/** A line that was completed at a given call (1-based position in the call order). */
data class LineCompletion(
    val line: LineId,
    val cellIndices: List<Int>,
    val atCall: Int
)

/** Post-match view of one card: when every number was cut and when every line was completed. */
data class CardReview(
    /** number -> position in the call order (1 = the first number called). Numbers never called are absent. */
    val cutOrder: Map<Int, Int>,
    /** Lines in the order they were completed (several can share the same call). */
    val lineCompletions: List<LineCompletion>
) {
    /** The call on which the 5th line (the full B-I-N-G-O) was completed, if it ever was. */
    val bingoAtCall: Int? get() = lineCompletions.getOrNull(4)?.atCall

    /** Cell indices that belong to at least one completed line. */
    val completedCells: Set<Int> get() = lineCompletions.flatMap { it.cellIndices }.toSet()
}

/**
 * Replays the match on [card]: every called number is cut on every card, so [callHistory] is the cutting
 * order for all players. Used by the result screen in every game mode to compare cards.
 */
fun reviewCard(card: Card, callHistory: List<Int>, includeDiagonals: Boolean): CardReview {
    val cutOrder = LinkedHashMap<Int, Int>()
    val completions = mutableListOf<LineCompletion>()
    val done = mutableSetOf<LineId>()
    val lines = allLines(includeDiagonals)
    val marked = mutableSetOf<Int>()

    callHistory.forEachIndexed { i, number ->
        val call = i + 1
        if (number in card.cells && number !in cutOrder) cutOrder[number] = call
        marked += number
        for (line in lines) {
            if (line.id in done) continue
            if (line.cellIndices.all { card.cells[it] in marked }) {
                done += line.id
                completions += LineCompletion(line.id, line.cellIndices, call)
            }
        }
    }
    return CardReview(cutOrder, completions)
}

/** Short label for a completed line, e.g. "Row 2", "Column 5", "Diagonal \". */
fun lineLabel(id: LineId): String = when (id.type) {
    LineType.ROW -> "Row ${id.index + 1}"
    LineType.COLUMN -> "Column ${id.index + 1}"
    LineType.MAIN_DIAGONAL -> "Diagonal ↘"
    LineType.ANTI_DIAGONAL -> "Diagonal ↙"
}
