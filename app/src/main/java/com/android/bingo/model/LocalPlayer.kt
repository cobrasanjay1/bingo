package com.android.bingo.model

import com.android.bingo.engine.Card
import com.android.bingo.engine.LineId
import com.android.bingo.engine.isWinner
import com.android.bingo.engine.lettersCrossed

data class LocalPlayer(
    val id: String,
    val name: String,
    val isBot: Boolean,
    val card: Card,
    val markedNumbers: Set<Int> = emptySet(),
    val completedLines: Set<LineId> = emptySet(),
    /** Online/nearby opponents: the server only tells us how many lines they have, not which. */
    val serverLineCount: Int? = null,
    val isHost: Boolean = false,
    val cardLocked: Boolean = true
) {
    val completedLineCount: Int get() = serverLineCount ?: completedLines.size
    val bingoLetters: String get() = lettersCrossed(completedLineCount)
    val isWinnerPlayer: Boolean get() = isWinner(completedLineCount)
}
