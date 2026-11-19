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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    val winnersText = when {
        state.winners.size == 1 -> "${state.winners.first().name} wins!"
        state.winners.size > 1 -> "Co-Winners: ${state.winners.joinToString(" & ") { it.name }}"
        else -> "Game Complete!"
    }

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
                    .padding(top = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(BingoLime, BingoPurple, Color(0xFFFF7E55), BingoLime, BingoPurple).forEachIndexed { i, color ->
                    Box(
                        modifier = Modifier
                            .offset(y = (i * 12).dp)
                            .size(width = 6.dp, height = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "WE HAVE A WINNER!",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BingoLime,
                    letterSpacing = 2.sp
                )

                Text(
                    text = "BINGO!",
                    fontSize = 55.sp,
                    fontWeight = FontWeight.Bold,
                    color = BingoLime,
                    letterSpacing = 3.sp
                )

                Text(
                    text = "Five lines. One brilliant game.",
                    fontSize = 11.sp,
                    color = BingoMuted
                )

                // Winner Stack Avatar + Crown
                Box(
                    modifier = Modifier.padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PlayerAvatar(name = state.winners.firstOrNull()?.name ?: state.players.firstOrNull()?.name ?: "", playerIndex = 0, size = 76.dp)
                    Box(
                        modifier = Modifier
                            .offset(x = 28.dp, y = (-28).dp)
                            .size(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = BingoLime, modifier = Modifier.size(22.dp))
                    }
                }

                Text(
                    text = winnersText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                WordProgressDisplay(completedLineCount = 5)

                // Mini Card Preview
                Box(
                    modifier = Modifier
                        .width(218.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BingoSurface)
                        .border(1.dp, BingoLime.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                        .padding(10.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 3.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            listOf("B", "I", "N", "G", "O").forEach { l ->
                                Text(text = l, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BingoLime, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                            }
                        }

                        val sampleCells = (1..25).toList()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            items(sampleCells) { n ->
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(BingoLime.copy(alpha = 0.15f))
                                        .border(0.5.dp, BingoLime.copy(alpha = 0.3f), RoundedCornerShape(5.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = "$n", fontSize = 10.sp, color = BingoLime, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Standings
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(17.dp))
                        .background(BingoSurface)
                        .border(1.dp, BingoBorder, RoundedCornerShape(17.dp))
                        .padding(13.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Final standings", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(text = "${state.players.size} players", fontSize = 10.sp, color = Color(0xFF777C8B))
                        }

                        state.players.sortedByDescending { it.completedLineCount }.forEachIndexed { index, player ->
                            val isWinner = player in state.winners
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(43.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF737784),
                                    modifier = Modifier.width(12.dp)
                                )
                                PlayerAvatar(name = player.name, playerIndex = index, size = 30.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = player.name, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(text = "${player.completedLineCount} lines", fontSize = 10.sp, color = Color(0xFF737784))
                                }
                                if (isWinner) {
                                    Text(text = "WINNER", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = BingoLime)
                                }
                            }
                        }
                    }
                }

                // Actions
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BingoPrimaryButton(
                        text = "PLAY AGAIN",
                        onClick = onPlayAgain,
                        icon = Icons.Default.Refresh
                    )

                    BingoPrimaryButton(
                        text = "BACK TO HOME",
                        onClick = onBackToHome,
                        variant = BingoButtonVariant.SECONDARY
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
