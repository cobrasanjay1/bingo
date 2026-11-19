package com.android.bingo.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.engine.LineId
import com.android.bingo.engine.LineType
import com.android.bingo.engine.allLines
import com.android.bingo.ui.GameUiState

@Composable
fun GameScreen(
    state: GameUiState,
    onCallNumber: (Int) -> Unit
) {
    val humanPlayer = state.players.firstOrNull { !it.isBot }
    val botPlayers = state.players.filter { it.isBot }
    val currentPlayer = state.currentPlayer

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Turn Header & Timer
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (state.isHumanTurn)
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (state.isHumanTurn) "YOUR TURN! Pick a number"
                        else "${currentPlayer?.name ?: "Opponent"}'s turn...",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isHumanTurn)
                            MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Time remaining: ${state.turnSecondsRemaining}s",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    LinearProgressIndicator(
                        progress = { state.turnSecondsRemaining / 30f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                    )
                }
            }

            // B-I-N-G-O Progress Display
            BingoHeader(completedLineCount = humanPlayer?.completedLineCount ?: 0)

            // Player 5x5 Card Grid
            if (humanPlayer != null) {
                Text(
                    text = "${humanPlayer.name}'s Card",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                PlayerCardGrid(
                    cardCells = humanPlayer.card.cells,
                    markedNumbers = humanPlayer.markedNumbers,
                    completedLines = humanPlayer.completedLines,
                    includeDiagonals = state.includeDiagonals
                )
            }

            // Number Selector Grid (1 to 25)
            Text(
                text = "Call a Number (1 - 25)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            NumberSelectorGrid(
                callHistory = state.callHistory,
                isHumanTurn = state.isHumanTurn,
                onCallNumber = onCallNumber
            )

            // Opponents Progress List
            if (botPlayers.isNotEmpty()) {
                Text(
                    text = "Opponents Progress",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    botPlayers.forEach { bot ->
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = bot.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = bot.bingoLetters.ifEmpty { "-" },
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${bot.completedLineCount} lines",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Call History
            if (state.callHistory.isNotEmpty()) {
                Text(
                    text = "Call History (${state.callHistory.size}/25)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.callHistory.reversed()) { number ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$number",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BingoHeader(completedLineCount: Int) {
    val bingo = "BINGO"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        bingo.forEachIndexed { index, letter ->
            val isUnlocked = index < completedLineCount
            val scale by animateFloatAsState(if (isUnlocked) 1.2f else 1.0f, label = "letterScale")
            val bgColor by animateColorAsState(
                if (isUnlocked) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                label = "letterBg"
            )
            val textColor by animateColorAsState(
                if (isUnlocked) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "letterText"
            )

            Box(
                modifier = Modifier
                    .scale(scale)
                    .size(52.dp)
                    .background(bgColor, shape = RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$letter",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
            }
        }
    }
}

@Composable
fun PlayerCardGrid(
    cardCells: List<Int>,
    markedNumbers: Set<Int>,
    completedLines: Set<LineId>,
    includeDiagonals: Boolean
) {
    val allPatterns = allLines(includeDiagonals)
    val completedCellIndices = completedLines.flatMap { lineId ->
        allPatterns.find { it.id == lineId }?.cellIndices ?: emptyList()
    }.toSet()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(cardCells) { index, number ->
                val isMarked = number in markedNumbers
                val isLineCompletedCell = index in completedCellIndices

                val bgColor by animateColorAsState(
                    targetValue = when {
                        isLineCompletedCell -> MaterialTheme.colorScheme.primaryContainer
                        isMarked -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    label = "cellBg"
                )

                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .background(bgColor, shape = RoundedCornerShape(8.dp))
                        .border(
                            width = if (isLineCompletedCell) 2.dp else 1.dp,
                            color = if (isLineCompletedCell) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$number",
                        fontSize = 18.sp,
                        fontWeight = if (isMarked) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            isLineCompletedCell -> MaterialTheme.colorScheme.onPrimaryContainer
                            isMarked -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    // Strike-out animation overlay
                    if (isMarked) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawLine(
                                color = Color.Red.copy(alpha = 0.8f),
                                start = Offset(8.dp.toPx(), 8.dp.toPx()),
                                end = Offset(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NumberSelectorGrid(
    callHistory: List<Int>,
    isHumanTurn: Boolean,
    onCallNumber: (Int) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(items = (1..25).toList()) { number ->
            val isCalled = number in callHistory
            val isClickable = isHumanTurn && !isCalled

            val bgColor by animateColorAsState(
                targetValue = when {
                    isCalled -> MaterialTheme.colorScheme.outlineVariant
                    isClickable -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                label = "btnBg"
            )

            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .background(bgColor, shape = RoundedCornerShape(8.dp))
                    .clickable(enabled = isClickable) { onCallNumber(number) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$number",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isCalled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        isClickable -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
