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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.components.BingoButtonVariant
import com.android.bingo.ui.components.BingoField
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.components.HeroBallGraphic
import com.android.bingo.ui.theme.BingoBackground
import com.android.bingo.ui.theme.BingoBorder
import com.android.bingo.ui.theme.BingoLime
import com.android.bingo.ui.theme.BingoMuted
import com.android.bingo.ui.theme.BingoPurple
import com.android.bingo.ui.theme.BingoSurface

@Composable
fun HomeScreen(
    state: GameUiState,
    onPlayerNameChange: (String) -> Unit,
    onBotCountChange: (Int) -> Unit,
    onGoToCreateRoom: () -> Unit,
    onGoToJoinRoom: () -> Unit,
    onGoToSettings: () -> Unit,
    onPlayLocal: () -> Unit,
    onPlayNearby: () -> Unit = {}
) {
    var showBotDialog by remember { mutableStateOf(false) }

    if (showBotDialog) {
        AlertDialog(
            onDismissRequest = { showBotDialog = false },
            title = {
                Text(
                    text = "Play vs Bingo Bots",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color.White
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = "Select how many bot opponents to play against:",
                        fontSize = 13.sp,
                        color = BingoMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 2, 3, 4).forEach { count ->
                            val isSelected = state.botCount == count
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) BingoPurple else BingoSurface)
                                    .border(1.dp, if (isSelected) BingoPurple else BingoBorder, RoundedCornerShape(12.dp))
                                    .clickable { onBotCountChange(count) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$count ${if (count == 1) "Bot" else "Bots"}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = if (isSelected) Color.White else Color(0xFFA4A8B4)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                BingoPrimaryButton(
                    text = "START MATCH",
                    onClick = {
                        showBotDialog = false
                        onPlayLocal()
                    }
                )
            },
            dismissButton = {
                Text(
                    text = "Cancel",
                    color = BingoMuted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable { showBotDialog = false }
                        .padding(12.dp)
                )
            },
            containerColor = BingoBackground,
            shape = RoundedCornerShape(20.dp)
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BingoBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header: Logo + Settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 5.dp))
                            .background(BingoLime),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "B",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF111111)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(
                            text = "BINGO",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = Color.White
                        )
                        Text(
                            text = "CALL • PLAY • WIN",
                            fontSize = 10.sp,
                            letterSpacing = 1.5.sp,
                            color = Color(0xFF656A78),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onGoToSettings,
                    modifier = Modifier
                        .size(42.dp)
                        .background(BingoSurface, shape = RoundedCornerShape(14.dp))
                        .border(1.dp, BingoBorder, shape = RoundedCornerShape(14.dp))
                ) {
                    Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                }
            }

            // Hero Ball 3D graphic
            HeroBallGraphic()

            // Hero Copy
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(BingoLime)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PLAY WITH FRIENDS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BingoLime,
                        letterSpacing = 1.sp
                    )
                }

                Text(
                    text = buildAnnotatedString {
                        append("Ready to ")
                        withStyle(SpanStyle(color = BingoLime)) {
                            append("play?")
                        }
                    },
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.2).sp,
                    color = Color.White
                )

                Text(
                    text = "Challenge your friends. Complete your lines.\nCall BINGO!",
                    fontSize = 12.sp,
                    color = BingoMuted,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Actions Block
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BingoField(
                    label = "PLAYER NAME",
                    value = state.playerName,
                    onValueChange = onPlayerNameChange,
                    placeholder = "Enter your name"
                )

                BingoPrimaryButton(
                    text = "CREATE ROOM",
                    onClick = onGoToCreateRoom,
                    icon = Icons.Default.Star
                )

                BingoPrimaryButton(
                    text = "JOIN ROOM",
                    onClick = onGoToJoinRoom,
                    variant = BingoButtonVariant.SECONDARY,
                    icon = Icons.AutoMirrored.Filled.ArrowForward
                )

                // Play nearby over Bluetooth / Wi-Fi Direct: no internet needed
                BingoPrimaryButton(
                    text = "PLAY NEARBY (NO INTERNET)",
                    onClick = onPlayNearby,
                    variant = BingoButtonVariant.SECONDARY,
                    icon = Icons.Default.Person
                )

                // Play Local (Bot) option card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(57.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(BingoPurple.copy(alpha = 0.18f), BingoSurface)
                            )
                        )
                        .border(1.dp, BingoPurple.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .clickable { showBotDialog = true }
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(BingoPurple.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = Color(0xFFB5A5FF), modifier = Modifier.size(18.dp))
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "PLAY LOCAL (${state.botCount} ${if (state.botCount == 1) "BOT" else "BOTS"})", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, color = Color.White)
                        Text(text = "Quick match against Bingo Bots", fontSize = 10.sp, color = Color(0xFF898D9B))
                    }

                    Box(
                        modifier = Modifier
                            .background(BingoPurple.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(text = "${state.botCount} BOT", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB9AAFF))
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.6f))
                }
            }
        }
    }
}
