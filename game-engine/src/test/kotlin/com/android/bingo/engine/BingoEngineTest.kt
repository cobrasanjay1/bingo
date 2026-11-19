package com.android.bingo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BingoEngineTest {

    private val sequentialCard = Card((1..25).toList())

    @Test
    fun testGeneratedCardsContainIntegers1To25ExactlyOnce() {
        val card = generateCard(Random(12345))
        assertEquals(25, card.cells.size)
        assertEquals((1..25).toSet(), card.cells.toSet())
        assertTrue(isValidCard(card))
    }

    @Test
    fun testInvalidCardsAreRejected() {
        val shortCard = Card((1..24).toList())
        assertFalse(isValidCard(shortCard))
        try {
            validateCard(shortCard)
            org.junit.Assert.fail("Expected IllegalArgumentException for short card")
        } catch (e: IllegalArgumentException) {
            // Expected
        }

        val duplicateCard = Card(List(25) { 1 })
        assertFalse(isValidCard(duplicateCard))
        try {
            validateCard(duplicateCard)
            org.junit.Assert.fail("Expected IllegalArgumentException for card with duplicates")
        } catch (e: IllegalArgumentException) {
            // Expected
        }

        val outOfRangeCard = Card((0..24).toList())
        assertFalse(isValidCard(outOfRangeCard))
        try {
            validateCard(outOfRangeCard)
            org.junit.Assert.fail("Expected IllegalArgumentException for out-of-range card")
        } catch (e: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun testEachOfTheFiveRowsCanBeDetected() {
        for (row in 0 until 5) {
            val rowNumbers = (0 until 5).map { col -> sequentialCard.cells[row * 5 + col] }
            val initialMarked = rowNumbers.take(4).toSet()
            val lastNumber = rowNumbers.last()

            val result = applyCall(
                card = sequentialCard,
                markedNumbers = initialMarked,
                number = lastNumber,
                includeDiagonals = false
            )

            val expectedLineId = LineId(LineType.ROW, row)
            assertTrue(
                "Expected Row $row to be in newly completed lines: ${result.newlyCompletedLines}",
                result.newlyCompletedLines.contains(expectedLineId)
            )
        }
    }

    @Test
    fun testEachOfTheFiveColumnsCanBeDetected() {
        for (col in 0 until 5) {
            val colNumbers = (0 until 5).map { row -> sequentialCard.cells[row * 5 + col] }
            val initialMarked = colNumbers.take(4).toSet()
            val lastNumber = colNumbers.last()

            val result = applyCall(
                card = sequentialCard,
                markedNumbers = initialMarked,
                number = lastNumber,
                includeDiagonals = false
            )

            val expectedLineId = LineId(LineType.COLUMN, col)
            assertTrue(
                "Expected Column $col to be in newly completed lines: ${result.newlyCompletedLines}",
                result.newlyCompletedLines.contains(expectedLineId)
            )
        }
    }

    @Test
    fun testBothDiagonalsAreDetectedWhenEnabled() {
        // Main diagonal indices: 0, 6, 12, 18, 24 -> numbers: 1, 7, 13, 19, 25
        val mainDiagNumbers = listOf(1, 7, 13, 19, 25)
        val mainResult = applyCall(
            card = sequentialCard,
            markedNumbers = mainDiagNumbers.take(4).toSet(),
            number = mainDiagNumbers.last(),
            includeDiagonals = true
        )
        assertTrue(
            mainResult.newlyCompletedLines.contains(LineId(LineType.MAIN_DIAGONAL, 0))
        )

        // Anti diagonal indices: 4, 8, 12, 16, 20 -> numbers: 5, 9, 13, 17, 21
        val antiDiagNumbers = listOf(5, 9, 13, 17, 21)
        val antiResult = applyCall(
            card = sequentialCard,
            markedNumbers = antiDiagNumbers.take(4).toSet(),
            number = antiDiagNumbers.last(),
            includeDiagonals = true
        )
        assertTrue(
            antiResult.newlyCompletedLines.contains(LineId(LineType.ANTI_DIAGONAL, 0))
        )
    }

    @Test
    fun testDiagonalsAreIgnoredWhenDisabled() {
        val mainDiagNumbers = listOf(1, 7, 13, 19, 25)
        val mainResult = applyCall(
            card = sequentialCard,
            markedNumbers = mainDiagNumbers.take(4).toSet(),
            number = mainDiagNumbers.last(),
            includeDiagonals = false
        )
        assertFalse(
            mainResult.newlyCompletedLines.contains(LineId(LineType.MAIN_DIAGONAL, 0))
        )

        val antiDiagNumbers = listOf(5, 9, 13, 17, 21)
        val antiResult = applyCall(
            card = sequentialCard,
            markedNumbers = antiDiagNumbers.take(4).toSet(),
            number = antiDiagNumbers.last(),
            includeDiagonals = false
        )
        assertFalse(
            antiResult.newlyCompletedLines.contains(LineId(LineType.ANTI_DIAGONAL, 0))
        )
    }

    @Test
    fun testACallCanCompleteMultipleLinesAtOnce() {
        // Center number 13 (index 12) is at Row 2, Col 2, Main Diag, Anti Diag
        val row2Numbers = listOf(11, 12, 14, 15) // Row 2 excluding 13
        val col2Numbers = listOf(3, 8, 18, 23)   // Col 2 excluding 13
        val mainDiag = listOf(1, 7, 19, 25)     // Main Diag excluding 13
        val antiDiag = listOf(5, 9, 17, 21)     // Anti Diag excluding 13

        val initialMarked = (row2Numbers + col2Numbers + mainDiag + antiDiag).toSet()

        val result = applyCall(
            card = sequentialCard,
            markedNumbers = initialMarked,
            number = 13,
            includeDiagonals = true
        )

        assertEquals(4, result.newlyCompletedLines.size)
        assertTrue(result.newlyCompletedLines.contains(LineId(LineType.ROW, 2)))
        assertTrue(result.newlyCompletedLines.contains(LineId(LineType.COLUMN, 2)))
        assertTrue(result.newlyCompletedLines.contains(LineId(LineType.MAIN_DIAGONAL, 0)))
        assertTrue(result.newlyCompletedLines.contains(LineId(LineType.ANTI_DIAGONAL, 0)))
    }

    @Test
    fun testALineIsNotAwardedTwice() {
        val row0Numbers = listOf(1, 2, 3, 4, 5)
        val firstResult = applyCall(
            card = sequentialCard,
            markedNumbers = row0Numbers.take(4).toSet(),
            number = 5,
            alreadyCompleted = emptySet()
        )

        val expectedRow0 = LineId(LineType.ROW, 0)
        assertTrue(firstResult.newlyCompletedLines.contains(expectedRow0))

        // Next call with alreadyCompleted set
        val secondResult = applyCall(
            card = sequentialCard,
            markedNumbers = firstResult.markedNumbers,
            number = 6,
            alreadyCompleted = firstResult.completedLines
        )

        assertFalse(secondResult.newlyCompletedLines.contains(expectedRow0))
        assertTrue(secondResult.completedLines.contains(expectedRow0))
    }

    @Test
    fun testLettersAreAwardedInOrderAndCappedAtBingo() {
        assertEquals("", lettersCrossed(0))
        assertEquals("B", lettersCrossed(1))
        assertEquals("BI", lettersCrossed(2))
        assertEquals("BIN", lettersCrossed(3))
        assertEquals("BING", lettersCrossed(4))
        assertEquals("BINGO", lettersCrossed(5))
        assertEquals("BINGO", lettersCrossed(6))
        assertEquals("BINGO", lettersCrossed(10))
    }

    @Test
    fun testWinnerDetectionBeginsAtFiveCompletedLines() {
        assertFalse(isWinner(0))
        assertFalse(isWinner(1))
        assertFalse(isWinner(4))
        assertTrue(isWinner(5))
        assertTrue(isWinner(6))
    }

    @Test(expected = IllegalArgumentException::class)
    fun testCallNumberLessThanOneIsRejected() {
        applyCall(
            card = sequentialCard,
            markedNumbers = emptySet(),
            number = 0
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun testCallNumberGreaterThan25IsRejected() {
        applyCall(
            card = sequentialCard,
            markedNumbers = emptySet(),
            number = 26
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun testDuplicateCallIsRejected() {
        applyCall(
            card = sequentialCard,
            markedNumbers = setOf(5),
            number = 5
        )
    }
}
