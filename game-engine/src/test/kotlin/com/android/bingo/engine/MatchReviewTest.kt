package com.android.bingo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchReviewTest {

    private val card = Card((1..25).toList()) // row-major 1..25

    @Test
    fun cutOrderIsThePositionInTheCallOrderForEveryNumberThatWasCalled() {
        val review = reviewCard(card, listOf(7, 3, 25), includeDiagonals = false)
        assertEquals(1, review.cutOrder[7])
        assertEquals(2, review.cutOrder[3])
        assertEquals(3, review.cutOrder[25])
        assertNull(review.cutOrder[1]) // never called
        assertEquals(3, review.cutOrder.size)
    }

    @Test
    fun linesAreReportedInCompletionOrderWithTheCallTheyCompletedOn() {
        // rows 1-4 (numbers 1..20) then 21 completes column 1
        val review = reviewCard(card, (1..21).toList(), includeDiagonals = false)
        assertEquals(
            listOf(5, 10, 15, 20, 21),
            review.lineCompletions.map { it.atCall }
        )
        assertEquals(listOf("Row 1", "Row 2", "Row 3", "Row 4", "Column 1"), review.lineCompletions.map { lineLabel(it.line) })
        assertEquals(21, review.bingoAtCall)
    }

    @Test
    fun linesCanCompleteOnTheSameCall() {
        // column-major order: columns finish at 5, 10, 15, 20, 25; rows finish at 21..25 -> call 25 completes column 5 AND row 5
        val columnMajor = (0 until 5).flatMap { col -> (0 until 5).map { row -> row * 5 + col + 1 } }
        val review = reviewCard(card, columnMajor, includeDiagonals = false)
        assertEquals(listOf(5, 10, 15, 20, 21), review.lineCompletions.take(5).map { it.atCall })
        assertEquals(2, review.lineCompletions.count { it.atCall == 25 })
        assertEquals(21, review.bingoAtCall)
    }

    @Test
    fun theFifthLineCanBeAsLateAsCall23WhenTheLastUncalledNumbersSitOnTheDiagonal() {
        val diagonal = listOf(1, 7, 13, 19, 25)
        val calls = (1..25).filter { it !in diagonal } + diagonal
        val review = reviewCard(card, calls, includeDiagonals = false)
        assertTrue(review.lineCompletions.none { it.atCall <= 20 })
        assertEquals(23, review.bingoAtCall)
    }

    @Test
    fun noBingoWhenFewerThanFiveLinesWereCompleted() {
        val review = reviewCard(card, (1..15).toList(), includeDiagonals = false)
        assertEquals(3, review.lineCompletions.size)
        assertNull(review.bingoAtCall)
    }

    @Test
    fun diagonalsOnlyCountWhenEnabled() {
        val diagonal = listOf(1, 7, 13, 19, 25)
        val off = reviewCard(card, diagonal, includeDiagonals = false)
        assertTrue(off.lineCompletions.isEmpty())
        val on = reviewCard(card, diagonal, includeDiagonals = true)
        assertEquals(1, on.lineCompletions.size)
        assertEquals(LineType.MAIN_DIAGONAL, on.lineCompletions.first().line.type)
        assertEquals(5, on.lineCompletions.first().atCall)
    }

    @Test
    fun theCutOrderIsSharedButTheLinesDependOnTheCardLayout() {
        // card B has numbers 1..5 on the diagonal, so calling 1..5 completes no line (diagonals off)
        val cells = MutableList(25) { 0 }
        listOf(0, 6, 12, 18, 24).forEachIndexed { i, idx -> cells[idx] = i + 1 }
        var next = 6
        for (i in 0 until 25) if (cells[i] == 0) cells[i] = next++
        val b = Card(cells)

        val calls = listOf(1, 2, 3, 4, 5)
        val reviewA = reviewCard(card, calls, false)
        val reviewB = reviewCard(b, calls, false)
        assertEquals(reviewA.cutOrder, reviewB.cutOrder)
        assertEquals(1, reviewA.lineCompletions.size)
        assertTrue(reviewB.lineCompletions.isEmpty())
    }

    @Test
    fun completedCellsCoverExactlyTheCellsOfCompletedLines() {
        val review = reviewCard(card, (1..5).toList(), includeDiagonals = false)
        assertEquals(setOf(0, 1, 2, 3, 4), review.completedCells)
        assertFalse(5 in review.completedCells)
    }

    @Test
    fun anEmptyCallHistoryProducesAnEmptyReview() {
        val review = reviewCard(card, emptyList(), includeDiagonals = true)
        assertTrue(review.cutOrder.isEmpty())
        assertTrue(review.lineCompletions.isEmpty())
        assertNull(review.bingoAtCall)
    }
}
