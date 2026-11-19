package com.android.bingo.engine

import kotlin.random.Random

fun generateCard(random: Random = Random.Default): Card {
    val numbers = (1..25).shuffled(random)
    return Card(numbers)
}

fun isValidCard(card: Card): Boolean {
    return card.cells.size == 25 && card.cells.toSet() == (1..25).toSet()
}

fun validateCard(card: Card) {
    require(isValidCard(card)) {
        "Invalid card: Card must contain exactly 25 numbers from 1 to 25 without duplicates."
    }
}

fun allLines(includeDiagonals: Boolean = true): List<LinePattern> {
    val lines = mutableListOf<LinePattern>()

    // 5 Rows
    for (row in 0 until 5) {
        val indices = (0 until 5).map { col -> row * 5 + col }
        lines.add(LinePattern(LineId(LineType.ROW, row), indices))
    }

    // 5 Columns
    for (col in 0 until 5) {
        val indices = (0 until 5).map { row -> row * 5 + col }
        lines.add(LinePattern(LineId(LineType.COLUMN, col), indices))
    }

    if (includeDiagonals) {
        // Main diagonal: (0,0), (1,1), (2,2), (3,3), (4,4)
        val mainDiagIndices = (0 until 5).map { i -> i * 5 + i }
        lines.add(LinePattern(LineId(LineType.MAIN_DIAGONAL, 0), mainDiagIndices))

        // Anti diagonal: (0,4), (1,3), (2,2), (3,1), (4,0)
        val antiDiagIndices = (0 until 5).map { i -> i * 5 + (4 - i) }
        lines.add(LinePattern(LineId(LineType.ANTI_DIAGONAL, 0), antiDiagIndices))
    }

    return lines
}

fun applyCall(
    card: Card,
    markedNumbers: Set<Int>,
    number: Int,
    alreadyCompleted: Set<LineId> = emptySet(),
    includeDiagonals: Boolean = true
): CallResult {
    validateCard(card)

    require(number in 1..25) {
        "Invalid call: Number $number must be between 1 and 25."
    }

    require(number !in markedNumbers) {
        "Invalid call: Number $number has already been marked."
    }

    val newMarkedNumbers = markedNumbers + number
    val availableLines = allLines(includeDiagonals)

    val newlyCompletedLines = availableLines
        .filter { line -> line.id !in alreadyCompleted }
        .filter { line -> line.cellIndices.all { idx -> card.cells[idx] in newMarkedNumbers } }
        .map { line -> line.id }

    val totalCompletedLines = alreadyCompleted + newlyCompletedLines

    return CallResult(
        markedNumbers = newMarkedNumbers,
        newlyCompletedLines = newlyCompletedLines,
        completedLines = totalCompletedLines
    )
}

fun lettersCrossed(completedLineCount: Int): String {
    val count = completedLineCount.coerceIn(0, 5)
    return "BINGO".take(count)
}

fun isWinner(completedLineCount: Int): Boolean {
    return completedLineCount >= 5
}
