package com.android.bingo.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.engine.allLines
import com.android.bingo.ui.GameMode
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.components.ErrorBanner
import com.android.bingo.ui.components.PlayerAvatar
import com.android.bingo.ui.components.WordProgressDisplay
import com.android.bingo.ui.theme.BingoDanger

@Composable
fun GameScreen(
    state: GameUiState,
    onCallNumber: (Int) -> Unit,
    onLeave: () -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    val humanPlayer = state.me
    var showLeaveDialog by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler { showLeaveDialog = true }

    if (showLeaveDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Leave game?") },
            text = { Text("You will leave the current match.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showLeaveDialog = false; onLeave() }) { Text("Leave") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showLeaveDialog = false }) { Text("Stay") }
            }
        )
    }

    val opponents = state.players.filter { it.id != humanPlayer?.id }
    val currentPlayer = state.currentPlayer

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            ErrorBanner(message = state.errorMessage, onDismiss = onDismissError)

            // Game Top Header: Back Arrow on Left, Title centered
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { showLeaveDialog = true }, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Leave game",
                        tint = Color.White
                    )
                }

                Text(
                    text = when (state.gameMode) {
                        GameMode.LOCAL_BOTS -> "VS BOTS"
                        GameMode.NEARBY -> "NEARBY"
                        GameMode.ONLINE_MULTIPLAYER -> "ROOM ${state.roomCode}"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 1.sp
                )

                Spacer(modifier = Modifier.size(38.dp))
            }

            // Turn Banner
            val isMyTurn = state.isHumanTurn
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            if (isMyTurn) listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), MaterialTheme.colorScheme.primary.copy(alpha = 0.025f))
                            else listOf(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.02f))
                        )
                    )
                    .border(
                        1.dp,
                        if (isMyTurn) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                    )
                    .padding(horizontal = 15.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PlayerAvatar(name = currentPlayer?.name ?: "", playerIndex = state.currentTurnIndex, size = 36.dp, showOnlineDot = false)

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMyTurn) "YOUR TURN" else "${currentPlayer?.name?.uppercase() ?: "OPPONENT"}'S TURN",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isMyTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (isMyTurn) "Tap any uncalled number to call" else "${currentPlayer?.name ?: "Opponent"} is thinking...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // Countdown Timer Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isMyTurn) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f))
                            .border(
                                1.dp,
                                if (isMyTurn) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⏱ ${state.turnSecondsRemaining}s",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isMyTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Main Content Area
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(15.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Progress Head
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "YOUR PROGRESS", fontSize = 10.sp, color = Color(0xFF686D79), letterSpacing = 1.sp)
                        Text(text = "${humanPlayer?.completedLineCount ?: 0} of 5 lines", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    WordProgressDisplay(completedLineCount = humanPlayer?.completedLineCount ?: 0)
                }

                // 5x5 Main Interactive Card Grid
                if (humanPlayer != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                width = if (isMyTurn) 1.5.dp else 1.dp,
                                color = if (isMyTurn) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Column {
                            // Labels B I N G O
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 5.dp),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                listOf("B", "I", "N", "G", "O").forEach { l ->
                                    Text(
                                        text = l,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            val allPatterns = allLines(state.includeDiagonals)
                            val completedCellIndices = humanPlayer.completedLines.flatMap { lineId ->
                                allPatterns.find { it.id == lineId }?.cellIndices ?: emptyList()
                            }.toSet()

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(5),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                gridItemsIndexed(humanPlayer.card.cells) { index, num ->
                                    val isMarked = num in humanPlayer.markedNumbers
                                    val isLineCell = index in completedCellIndices
                                    val isClickable = isMyTurn && !isMarked

                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    isLineCell -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                                    isMarked -> Color(0xFF1A1C23)
                                                    isClickable -> Color(0xFF282B35)
                                                    else -> Color(0xFF1E2028)
                                                }
                                            )
                                            .border(
                                                width = if (isLineCell || isClickable) 1.5.dp else 1.dp,
                                                color = when {
                                                    isLineCell -> MaterialTheme.colorScheme.primary
                                                    isClickable -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                                    else -> Color.White.copy(alpha = 0.07f)
                                                },
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .then(
                                                if (isClickable) Modifier.clickable { onCallNumber(num) }
                                                else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$num",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isLineCell -> MaterialTheme.colorScheme.primary
                                                isMarked -> Color(0xFF717583)
                                                isClickable -> Color.White
                                                else -> Color.White.copy(alpha = 0.4f)
                                            },
                                            textDecoration = if (isMarked) TextDecoration.LineThrough else TextDecoration.None
                                        )

                                        if (isMarked) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                drawLine(
                                                    color = BingoDanger.copy(alpha = 0.8f),
                                                    start = Offset(6.dp.toPx(), 6.dp.toPx()),
                                                    end = Offset(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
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
                }

                // Opponents Strip
                if (opponents.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(opponents) { index, opp ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(13.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        PlayerAvatar(name = opp.name, playerIndex = index + 1, size = 26.dp)
                                        Text(text = opp.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        if (opp.isBot) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                        ) {
                                                Text(text = "BOT", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.secondary)
                                            }
                                        }
                                    }
                                    WordProgressDisplay(completedLineCount = opp.completedLineCount, isCompact = true)
                                }
                            }
                        }
                    }
                }

                // Call History
                if (state.callHistory.isNotEmpty()) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Call history", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(text = "Latest", fontSize = 10.sp, color = Color(0xFF737886))
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(state.callHistory.reversed()) { num ->
                                val isLatest = num == state.callHistory.last()
                                Box(
                                    modifier = Modifier
                                        .size(33.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isLatest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                        .border(1.dp, if (isLatest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$num",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isLatest) MaterialTheme.colorScheme.onPrimary else Color(0xFF777B88)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
