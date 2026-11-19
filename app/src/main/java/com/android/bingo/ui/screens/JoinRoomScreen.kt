package com.android.bingo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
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
import com.android.bingo.ui.components.AppHeader
import com.android.bingo.ui.components.BingoField
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.theme.BingoBackground
import com.android.bingo.ui.theme.BingoLime
import com.android.bingo.ui.theme.BingoMuted

@Composable
fun JoinRoomScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onPlayerNameChange: (String) -> Unit,
    onJoinRoom: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BingoBackground
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader(title = "Join a Game", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Radar Art
                Box(
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(BingoLime.copy(alpha = 0.07f))
                        .border(1.dp, BingoLime.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = BingoLime,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Got a room code?",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Enter the 5-character code from your host.",
                        fontSize = 13.sp,
                        color = BingoMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                }

                BingoField(
                    label = "ROOM CODE",
                    value = state.joinRoomInput,
                    onValueChange = onJoinCodeChange,
                    placeholder = "— — — — —",
                    isCodeField = true
                )

                BingoField(
                    label = "PLAYER NAME",
                    value = state.playerName,
                    onValueChange = onPlayerNameChange
                )

                BingoPrimaryButton(
                    text = "JOIN ROOM",
                    onClick = onJoinRoom,
                    enabled = state.joinRoomInput.length >= 5,
                    icon = Icons.Default.ChevronRight
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = Color(0xFF686D7B), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Games are private and invite-only", fontSize = 10.sp, color = Color(0xFF686D7B))
                }
            }
        }
    }
}
