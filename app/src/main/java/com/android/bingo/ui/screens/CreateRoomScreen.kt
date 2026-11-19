package com.android.bingo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.components.AppHeader
import com.android.bingo.ui.components.BingoButtonVariant
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.components.BingoToggle
import com.android.bingo.ui.components.PlayerAvatar
import com.android.bingo.ui.theme.BingoMuted

@Composable
fun CreateRoomScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onMaxPlayersChange: (Int) -> Unit,
    onToggleDiagonals: (Boolean) -> Unit,
    onToggleSimultaneousWinners: (Boolean) -> Unit,
    onTurnDurationChange: (Int) -> Unit,
    onPlayVsBots: () -> Unit,
    onCreateOnlineRoom: () -> Unit,
    onHostNearbyRoom: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader(title = "Create Room", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Page Intro
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(modifier = Modifier.width(13.dp))

                    Column {
                        Text(text = "Set the rules", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(text = "Make it yours, then choose how to play.", fontSize = 13.sp, color = BingoMuted)
                    }
                }

                // Host Panel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(19.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(19.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "HOST", fontSize = 11.sp, color = BingoMuted)
                            Text(text = state.playerName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        PlayerAvatar(name = state.playerName, playerIndex = 0, size = 34.dp)
                    }
                }

                // Max Players + Toggles Panel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(19.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(19.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = "MAXIMUM PLAYERS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF777C8B),
                            letterSpacing = 1.3.sp
                        )

                        // Segment Selector [2, 3, 4, 5]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            listOf(2, 3, 4, 5).forEach { num ->
                                val isSelected = state.maxPlayers == num
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(45.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                        .clickable { onMaxPlayersChange(num) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$num",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color(0xFFA4A8B4)
                                    )
                                }
                            }
                        }

                        // Toggle 1: Diagonals
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = "Diagonal lines", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text(text = "Count corner-to-corner lines", fontSize = 11.sp, color = BingoMuted)
                            }
                            BingoToggle(checked = state.includeDiagonals, onCheckedChange = onToggleDiagonals)
                        }

                        // Toggle 2: Simultaneous winners
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = "Simultaneous winners", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text(text = "Allow a tie on the same call", fontSize = 11.sp, color = BingoMuted)
                            }
                            BingoToggle(checked = state.simultaneousWinners, onCheckedChange = onToggleSimultaneousWinners)
                        }
                    }
                }

                // Turn Duration Panel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(19.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(19.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = "Turn duration", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text(text = "Time to call a number", fontSize = 11.sp, color = BingoMuted)
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${state.turnDurationSeconds}s",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Slider(
                            value = state.turnDurationSeconds.toFloat(),
                            onValueChange = { onTurnDurationChange(it.toInt()) },
                            valueRange = 15f..60f,
                            steps = 2,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.padding(top = 12.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "15 sec", fontSize = 10.sp, color = Color(0xFF676B78))
                            Text(text = "60 sec", fontSize = 10.sp, color = Color(0xFF676B78))
                        }
                    }
                }

                // Section: Choose Game Mode
                Text(
                    text = "CHOOSE GAME MODE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF777C8B),
                    letterSpacing = 1.3.sp,
                    modifier = Modifier.padding(start = 3.dp, top = 4.dp)
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BingoPrimaryButton(
                        text = "PLAY VS BOTS",
                        onClick = onPlayVsBots,
                        variant = BingoButtonVariant.SECONDARY,
                        icon = Icons.Default.Star
                    )

                    BingoPrimaryButton(
                        text = "ONLINE MULTIPLAYER",
                        onClick = onCreateOnlineRoom,
                        variant = BingoButtonVariant.SECONDARY,
                        icon = Icons.AutoMirrored.Filled.ArrowForward
                    )

                    BingoPrimaryButton(
                        text = "LOCAL NETWORK (NEARBY)",
                        onClick = onHostNearbyRoom,
                        variant = BingoButtonVariant.SECONDARY,
                        icon = Icons.Default.Person
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
