package com.android.bingo.engine

import kotlinx.serialization.Serializable

@Serializable
data class Card(
    val cells: List<Int>
)

@Serializable
enum class LineType {
    ROW,
    COLUMN,
    MAIN_DIAGONAL,
    ANTI_DIAGONAL
}

@Serializable
data class LineId(
    val type: LineType,
    val index: Int
)

@Serializable
data class LinePattern(
    val id: LineId,
    val cellIndices: List<Int>
)

@Serializable
data class CallResult(
    val markedNumbers: Set<Int>,
    val newlyCompletedLines: List<LineId>,
    val completedLines: Set<LineId>
)
