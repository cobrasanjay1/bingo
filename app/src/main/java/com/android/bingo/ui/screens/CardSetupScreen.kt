package com.android.bingo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.engine.Card
import com.android.bingo.ui.components.AppHeader
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.theme.BingoBackground
import com.android.bingo.ui.theme.BingoBorder
import com.android.bingo.ui.theme.BingoLime
import com.android.bingo.ui.theme.BingoMuted
import com.android.bingo.ui.theme.BingoPurple
import com.android.bingo.ui.theme.BingoSurface

@Composable
fun CardSetupScreen(
    card: Card,
    onBack: () -> Unit,
    onShuffle: () -> Unit,
    onLockCard: () -> Unit,
    isLocal: Boolean = true
) {
    var selectedIndices = remember { mutableStateListOf<Int>() }
    var currentCells = remember(card) { card.cells.toMutableList() }

    fun toggleSelect(index: Int) {
        if (selectedIndices.contains(index)) {
            selectedIndices.remove(index)
        } else {
            if (selectedIndices.size < 1) {
                selectedIndices.add(index)
            } else if (selectedIndices.size == 1) {
                // Swap the two numbers!
                val idx1 = selectedIndices[0]
                val idx2 = index
                val temp = currentCells[idx1]
                currentCells[idx1] = currentCells[idx2]
                currentCells[idx2] = temp
                selectedIndices.clear()
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BingoBackground
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader(
                title = "Your Bingo Card",
                onBack = onBack,
                action = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(BingoLime.copy(alpha = 0.09f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isLocal) "VS BOT" else "2 of 2",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BingoLime
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Make it your own",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Shuffle your numbers or tap any two to swap.",
                        fontSize = 13.sp,
                        color = BingoMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Card Stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1E212A), Color(0xFF15171D))
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(22.dp))
                        .padding(15.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // B-I-N-G-O Labels
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 7.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            listOf("B", "I", "N", "G", "O").forEach { letter ->
                                Text(
                                    text = letter,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BingoLime,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // 5x5 Grid
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(currentCells) { index, num ->
                                val isSelected = selectedIndices.contains(index)
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) BingoPurple.copy(alpha = 0.25f) else Color(0xFF282B35))
                                        .border(
                                            1.dp,
                                            if (isSelected) BingoPurple else Color.White.copy(alpha = 0.07f),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { toggleSelect(index) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$num",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color(0xFFCFC6FF) else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Tools row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(BingoLime.copy(alpha = 0.08f))
                            .border(1.dp, BingoLime.copy(alpha = 0.15f), RoundedCornerShape(11.dp))
                            .clickable {
                                onShuffle()
                                selectedIndices.clear()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = BingoLime, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "SHUFFLE", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = BingoLime)
                        }
                    }

                    Text(text = "or tap 2 numbers to swap", fontSize = 9.sp, color = Color(0xFF686C79))
                }

                // Setup Note Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BingoPurple.copy(alpha = 0.08f))
                        .border(1.dp, BingoPurple.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 15.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = Color(0xFFA993FF), modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(text = "Your card stays private", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDDD7FF))
                        Text(text = "Opponents can only see your BINGO progress.", fontSize = 8.sp, color = Color(0xFF817B9B))
                    }
                }

                BingoPrimaryButton(
                    text = "LOCK CARD",
                    onClick = onLockCard,
                    icon = Icons.Default.Lock
                )
            }
        }
    }
}
