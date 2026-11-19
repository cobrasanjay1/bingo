package com.android.bingo.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.android.bingo.engine.LineId
import com.android.bingo.engine.allLines
import com.android.bingo.ui.GameMode
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.components.PlayerAvatar
import com.android.bingo.ui.components.WordProgressDisplay
import com.android.bingo.ui.theme.BingoBackground
import com.android.bingo.ui.components.ErrorBanner
import com.android.bingo.ui.theme.BingoBorder
import com.android.bingo.ui.theme.BingoDanger
import com.android.bingo.ui.theme.BingoElevated
import com.android.bingo.ui.theme.BingoLime
import com.android.bingo.ui.theme.BingoMuted
import com.android.bingo.ui.theme.BingoPurple
import com.android.bingo.ui.theme.BingoSuccess
import com.android.bingo.ui.theme.BingoSurface

@Composable
fun GameScreen(
    state: GameUiState,
    onCallNumber: (Int) -> Unit,
    onLeave: () -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    // In networked games every player is non-bot, so "first non-bot" is NOT necessarily me.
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
    var selectedNumberToCall by remember { mutableStateOf<Int?>(null) }
    // A selection made on one turn must not leak into the next.
    androidx.compose.runtime.LaunchedEffect(state.currentTurnIndex, state.callHistory.size) { selectedNumberToCall = null }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BingoBackground
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ErrorBanner(message = state.errorMessage, onDismiss = onDismissError)
            // Game Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (state.gameMode == GameMode.ONLINE_MULTIPLAYER) "ROOM" else "MODE",
                        fontSize = 10.sp,
                        color = Color(0xFF666B78),
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = when (state.gameMode) {
                            GameMode.LOCAL_BOTS -> "VS BOTS"
                            GameMode.NEARBY -> "NEARBY"
                            GameMode.ONLINE_MULTIPLAYER -> state.roomCode
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = 1.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (state.connected) BingoSuccess else BingoDanger)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            state.gameMode == GameMode.LOCAL_BOTS -> "OFFLINE"
                            !state.connected -> "RECONNECTING"
                            state.gameMode == GameMode.NEARBY -> "NEARBY"
                            else -> "LIVE"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (state.connected) BingoSuccess else BingoDanger
                    )
                }

                IconButton(onClick = { showLeaveDialog = true }, modifier = Modifier.size(35.dp)) {
                    Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Leave game", tint = Color.White)
                }
            }

            // Turn Banner
            val isMyTurn = state.isHumanTurn
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .background(
                        Brush.horizontalGradient(
                            if (isMyTurn) listOf(BingoLime.copy(alpha = 0.14f), BingoLime.copy(alpha = 0.025f))
                            else listOf(BingoPurple.copy(alpha = 0.16f), BingoPurple.copy(alpha = 0.02f))
                        )
                    )
                    .border(
                        1.dp,
                        if (isMyTurn) BingoLime.copy(alpha = 0.14f) else BingoPurple.copy(alpha = 0.18f)
                    )
                    .padding(horizontal = 17.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PlayerAvatar(name = currentPlayer?.name ?: "", playerIndex = state.currentTurnIndex, size = 34.dp, showOnlineDot = false)

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMyTurn) "YOUR TURN" else "${currentPlayer?.name?.uppercase() ?: "OPPONENT"}'S TURN",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isMyTurn) BingoLime else Color(0xFFA58CFF),
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (isMyTurn) "Pick a number to call" else "${currentPlayer?.name ?: "Opponent"} is thinking...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // Timer ring
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(BingoSurface)
                            .border(1.5.dp, if (isMyTurn) BingoLime else BingoPurple, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${state.turnSecondsRemaining}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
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

                // 5x5 Card Grid
                if (humanPlayer != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(BingoSurface)
                            .border(1.dp, BingoBorder, RoundedCornerShape(18.dp))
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
                                        color = BingoLime,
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
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                gridItemsIndexed(humanPlayer.card.cells) { index, num ->
                                    val isMarked = num in humanPlayer.markedNumbers
                                    val isLineCell = index in completedCellIndices

                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    isLineCell -> BingoLime.copy(alpha = 0.12f)
                                                    isMarked -> Color(0xFF1A1C23)
                                                    else -> Color(0xFF282B35)
                                                }
                                            )
                                            .border(
                                                width = if (isLineCell) 1.5.dp else 1.dp,
                                                color = when {
                                                    isLineCell -> BingoLime.copy(alpha = 0.3f)
                                                    else -> Color.White.copy(alpha = 0.07f)
                                                },
                                                shape = RoundedCornerShape(8.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$num",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isLineCell -> BingoLime
                                                isMarked -> Color(0xFF717583)
                                                else -> Color.White
                                            },
                                            textDecoration = if (isMarked) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Opponents Strip
                if (opponents.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        itemsIndexed(opponents) { index, opp ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(BingoSurface)
                                    .border(1.dp, BingoBorder, RoundedCornerShape(13.dp))
                                    .padding(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PlayerAvatar(playerIndex = index + 1, size = 30.dp)
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Column {
                                        Text(text = opp.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        WordProgressDisplay(completedLineCount = opp.completedLineCount, isCompact = true)
                                    }
                                    if (opp.isBot) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(BingoPurple.copy(alpha = 0.15f))
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        ) {
                                            Text(text = "BOT", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB6A5FF))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Number Picker
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(BingoSurface)
                        .border(1.dp, BingoBorder, RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Call a number", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(text = "${state.uncalledNumbers.size} available", fontSize = 10.sp, color = Color(0xFF777C8B))
                        }

                        // Plain rows instead of a fixed-height lazy grid: 25 chips need 3 rows and the
                        // old 110.dp box clipped the last row on most screens.
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            (1..25).chunked(9).forEach { rowNumbers ->
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    rowNumbers.forEach { num ->
                                        val isCalled = num in state.callHistory
                                        val isSelected = selectedNumberToCall == num
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(
                                                    when {
                                                        isSelected -> BingoLime
                                                        isCalled -> Color(0xFF1E2028)
                                                        else -> Color(0xFF282B35)
                                                    }
                                                )
                                                .border(1.dp, if (isSelected) BingoLime else Color.White.copy(alpha = 0.08f), RoundedCornerShape(7.dp))
                                                .clickable(enabled = state.isHumanTurn && !isCalled) {
                                                    selectedNumberToCall = num
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$num",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = when {
                                                    isSelected -> Color(0xFF12140F)
                                                    isCalled -> Color.White.copy(alpha = 0.22f)
                                                    else -> Color.White
                                                },
                                                textDecoration = if (isCalled) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                        }
                                    }
                                    repeat(9 - rowNumbers.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        }

                        BingoPrimaryButton(
                            text = if (selectedNumberToCall != null) "CALL NUMBER $selectedNumberToCall" else "SELECT A NUMBER",
                            onClick = {
                                selectedNumberToCall?.let {
                                    onCallNumber(it)
                                    selectedNumberToCall = null
                                }
                            },
                            enabled = state.isHumanTurn && selectedNumberToCall != null,
                            icon = Icons.Default.VolumeUp
                        )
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
                                        .background(if (isLatest) BingoLime else BingoSurface)
                                        .border(1.dp, if (isLatest) BingoLime else BingoBorder, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$num",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isLatest) Color(0xFF111111) else Color(0xFF777B88)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
