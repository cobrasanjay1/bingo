package com.android.bingo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.components.BingoButtonVariant
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.components.PlayerAvatar
import com.android.bingo.ui.components.WordProgressDisplay
import com.android.bingo.ui.theme.BingoBackground
import com.android.bingo.ui.theme.BingoBorder
import com.android.bingo.ui.theme.BingoLime
import com.android.bingo.ui.theme.BingoMuted
import com.android.bingo.ui.theme.BingoPurple
import com.android.bingo.ui.theme.BingoSurface

@Composable
fun ResultScreen(
    state: GameUiState,
    onPlayAgain: () -> Unit,
    onBackToHome: () -> Unit
) {
    // Compare view (cards + order of cutting numbers) replaces this screen while open; system back closes it first.
    var showCompare by remember { mutableStateOf(false) }
    if (showCompare) {
        CompareCardsScreen(state = state, onClose = { showCompare = false })
        return
    }

    val winnerName = state.winners.firstOrNull()?.name ?: state.players.firstOrNull()?.name ?: "Player"
    val winnersText = "$winnerName wins 1st Place!"

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BingoBackground
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Confetti elements
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(BingoLime, BingoPurple, Color(0xFFFF7E55), BingoLime, BingoPurple).forEachIndexed { i, color ->
                    Box(
                        modifier = Modifier
                            .offset(y = (i * 8).dp)
                            .size(width = 5.dp, height = 11.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "WE HAVE A WINNER!",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BingoLime,
                    letterSpacing = 2.sp
                )

                Text(
                    text = "BINGO!",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = BingoLime,
                    letterSpacing = 2.sp
                )

                Text(
                    text = "Five lines. One brilliant game.",
                    fontSize = 10.sp,
                    color = BingoMuted
                )

                // Winner Avatar + Star
                Box(
                    modifier = Modifier.padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PlayerAvatar(name = winnerName, playerIndex = 0, size = 48.dp)
                    Box(
                        modifier = Modifier
                            .offset(x = 18.dp, y = (-18).dp)
                            .size(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = BingoLime, modifier = Modifier.size(16.dp))
                    }
                }

                Text(
                    text = winnersText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                WordProgressDisplay(completedLineCount = 5)

                // Mini Card Preview (Fits 5x5 Grid perfectly without any row clipping)
                Box(
                    modifier = Modifier
                        .width(185.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(BingoSurface)
                        .border(1.dp, BingoLime.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            listOf("B", "I", "N", "G", "O").forEach { l ->
                                Text(text = l, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = BingoLime, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                            }
                        }

                        // The winner's real card when known; the fixed sample only as a fallback.
                        val sampleCells = state.winners.firstOrNull()?.card?.cells?.takeIf { it.size == 25 } ?: (1..25).toList()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            items(sampleCells) { n ->
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(BingoLime.copy(alpha = 0.15f))
                                        .border(0.5.dp, BingoLime.copy(alpha = 0.3f), RoundedCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = "$n", fontSize = 9.sp, color = BingoLime, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Standings Panel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BingoSurface)
                        .border(1.dp, BingoBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Final standings", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(text = "${state.players.size} players", fontSize = 10.sp, color = Color(0xFF777C8B))
                        }

                        val rankedPlayers = state.winners + state.players.filter { it !in state.winners }
                        rankedPlayers.forEachIndexed { index, player ->
                            val rankText = when (index) {
                                0 -> "1st PLACE"
                                1 -> "2nd PLACE"
                                2 -> "3rd PLACE"
                                else -> "${index + 1}th PLACE"
                            }
                            val isFirst = index == 0

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF737784),
                                    modifier = Modifier.width(12.dp)
                                )
                                PlayerAvatar(name = player.name, playerIndex = index, size = 26.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = player.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(text = "${player.completedLineCount} lines", fontSize = 9.sp, color = Color(0xFF737784))
                                }
                                Text(
                                    text = rankText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isFirst) BingoLime else Color(0xFFA58CFF)
                                )
                            }
                        }
                    }
                }

                BingoPrimaryButton(
                    text = "COMPARE CARDS & CALL ORDER",
                    onClick = { showCompare = true },
                    variant = BingoButtonVariant.SECONDARY
                )

                // Side-by-Side Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BingoPrimaryButton(
                        text = "PLAY AGAIN",
                        onClick = onPlayAgain,
                        icon = Icons.Default.Refresh,
                        modifier = Modifier.weight(1f)
                    )

                    BingoPrimaryButton(
                        text = "BACK HOME",
                        onClick = onBackToHome,
                        variant = BingoButtonVariant.SECONDARY,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
