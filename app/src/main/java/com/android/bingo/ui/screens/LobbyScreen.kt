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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.ui.GameMode
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.components.BingoButtonVariant
import com.android.bingo.ui.components.ErrorBanner
import com.android.bingo.ui.components.AppHeader
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.components.PlayerAvatar
import com.android.bingo.ui.theme.BingoBackground
import com.android.bingo.ui.theme.BingoBorder
import com.android.bingo.ui.theme.BingoDanger
import com.android.bingo.ui.theme.BingoLime
import com.android.bingo.ui.theme.BingoMuted
import com.android.bingo.ui.theme.BingoPurple
import com.android.bingo.ui.theme.BingoSuccess
import com.android.bingo.ui.theme.BingoSurface

@Composable
fun LobbyScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onGoToCardSetup: () -> Unit,
    onStartGame: () -> Unit,
    onLeaveRoom: () -> Unit,
    onDismissError: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isNearby = state.gameMode == GameMode.NEARBY
    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BingoBackground
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader(title = "Game Lobby", onBack = onBack)
            ErrorBanner(message = state.errorMessage, onDismiss = onDismissError)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Room Code Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(BingoPurple.copy(alpha = 0.18f), BingoLime.copy(alpha = 0.06f))
                            )
                        )
                        .border(1.dp, BingoLime.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isNearby) "NEARBY GAME" else "ROOM CODE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF8F94A3),
                            letterSpacing = 1.6.sp
                        )

                        Text(
                            text = if (isNearby) (state.players.firstOrNull { it.isHost }?.name ?: "Hosting") else state.roomCode,
                            fontSize = if (isNearby) 24.sp else 34.sp,
                            fontWeight = FontWeight.Bold,
                            color = BingoLime,
                            letterSpacing = 7.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        if (isNearby) {
                            Text(
                                text = if (state.isHost) "Friends nearby: Play > Nearby > Join" else "Connected over Bluetooth / Wi-Fi",
                                fontSize = 11.sp,
                                color = Color(0xFF8F94A3),
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        } else Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        clipboardManager.setText(AnnotatedString(state.roomCode))
                                        copied = true
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (copied) "COPIED" else "COPY",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_TEXT, "Join my Bingo game! Room code: ${state.roomCode}")
                                        }
                                        context.startActivity(android.content.Intent.createChooser(send, "Share room code"))
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = "SHARE", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                }
                            }
                        }
                    }
                }

                // Players List Section Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Players", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(text = "${state.players.size} / ${state.maxPlayers}", fontSize = 10.sp, color = Color(0xFF777C8B))
                }

                // Players Panel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(19.dp))
                        .background(BingoSurface)
                        .border(1.dp, BingoBorder, RoundedCornerShape(19.dp))
                        .padding(horizontal = 15.dp, vertical = 4.dp)
                ) {
                    Column {
                        state.players.forEachIndexed { index, player ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(65.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                PlayerAvatar(name = player.name, playerIndex = index, size = 42.dp)
                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = player.name + if (player.id == state.myPlayerId) " (You)" else "",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(BingoSuccess)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = when {
                                                player.cardLocked -> "Ready to play"
                                                else -> "Choosing card..."
                                            },
                                            fontSize = 10.sp,
                                            color = BingoMuted
                                        )
                                    }
                                }

                                if (player.isHost) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(BingoLime.copy(alpha = 0.1f))
                                            .padding(horizontal = 7.dp, vertical = 5.dp)
                                    ) {
                                        Text(text = "HOST", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = BingoLime)
                                    }
                                }
                            }
                        }

                        // Open slots placeholders
                        val emptySlots = (state.maxPlayers - state.players.size).coerceAtLeast(0)
                        repeat(emptySlots) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(55.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, Color(0xFF555A69), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = Color(0xFF686D7C), modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(text = "Waiting for player...", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.55f))
                                    Text(text = if (isNearby) "Ask a friend to tap Join nearby" else "Share the room code to invite", fontSize = 10.sp, color = BingoMuted)
                                }
                            }
                        }
                    }
                }

                // Config Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BingoSurface)
                        .border(1.dp, BingoBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 13.dp, horizontal = 5.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = BingoLime, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(7.dp))
                        Column {
                            Text(text = "Up to ${state.maxPlayers}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFA1A5B1))
                            Text(text = "PLAYERS", fontSize = 10.sp, color = Color(0xFF666B79), fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = BingoLime, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(7.dp))
                        Column {
                            Text(text = "${state.turnDurationSeconds} sec", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFA1A5B1))
                            Text(text = "PER TURN", fontSize = 10.sp, color = Color(0xFF666B79), fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = BingoLime, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(7.dp))
                        Column {
                            Text(text = if (state.includeDiagonals) "On" else "Off", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFA1A5B1))
                            Text(text = "DIAGONALS", fontSize = 10.sp, color = Color(0xFF666B79), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Footer Actions
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (state.isHost) "Everyone's here? Start when ready." else "Waiting for the host to start...",
                        fontSize = 11.sp,
                        color = Color(0xFF8A8E9C)
                    )

                    BingoPrimaryButton(
                        text = if (state.isHost) "START GAME" else "CHANGE MY CARD",
                        onClick = onGoToCardSetup,
                        variant = if (state.isHost) BingoButtonVariant.PRIMARY else BingoButtonVariant.SECONDARY,
                        icon = Icons.Default.ChevronRight
                    )

                    Text(
                        text = "Leave room",
                        fontSize = 11.sp,
                        color = BingoDanger,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { onLeaveRoom() }
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}
