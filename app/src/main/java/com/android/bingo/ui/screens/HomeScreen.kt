package com.android.bingo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.ui.GameMode
import com.android.bingo.ui.GameUiState

@Composable
fun HomeScreen(
    state: GameUiState,
    onPlayerNameChange: (String) -> Unit,
    onBotCountChange: (Int) -> Unit,
    onToggleDiagonals: (Boolean) -> Unit,
    onSelectGameMode: (GameMode) -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onServerUrlChange: (String) -> Unit,
    onStartLocalGame: () -> Unit,
    onCreateOnlineRoom: () -> Unit,
    onJoinOnlineRoom: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "B I N G O",
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Multiplayer & Local Play",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.secondary
            )

            // Mode Selector Tabs
            TabRow(selectedTabIndex = if (state.gameMode == GameMode.LOCAL_BOTS) 0 else 1) {
                Tab(
                    selected = state.gameMode == GameMode.LOCAL_BOTS,
                    onClick = { onSelectGameMode(GameMode.LOCAL_BOTS) },
                    text = { Text("Local vs Bots", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = state.gameMode == GameMode.ONLINE_MULTIPLAYER,
                    onClick = { onSelectGameMode(GameMode.ONLINE_MULTIPLAYER) },
                    text = { Text("Online Multiplayer", fontWeight = FontWeight.Bold) }
                )
            }

            // Player Name Input
            OutlinedTextField(
                value = state.playerName,
                onValueChange = onPlayerNameChange,
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (state.gameMode == GameMode.LOCAL_BOTS) {
                // Local Bots Settings Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Local Game Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Number of Bots (1-4)")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = { onBotCountChange(state.botCount - 1) },
                                    enabled = state.botCount > 1
                                ) { Text("-") }

                                Text(
                                    text = "${state.botCount}",
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    fontWeight = FontWeight.Bold
                                )

                                Button(
                                    onClick = { onBotCountChange(state.botCount + 1) },
                                    enabled = state.botCount < 4
                                ) { Text("+") }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = "Include Diagonals")
                                Text(
                                    text = "12 lines vs 10 lines",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.includeDiagonals,
                                onCheckedChange = onToggleDiagonals
                            )
                        }
                    }
                }

                Button(
                    onClick = onStartLocalGame,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(text = "Start Local Play", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                // Online Multiplayer Options
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Online Backend Server",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = state.serverUrl,
                            onValueChange = onServerUrlChange,
                            label = { Text("Server URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = onCreateOnlineRoom,
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Text(text = "Create New Online Room", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Or Join Existing Room",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = state.joinRoomInput,
                            onValueChange = onJoinCodeChange,
                            label = { Text("5-Character Room Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedButton(
                            onClick = onJoinOnlineRoom,
                            enabled = !state.isLoading && state.joinRoomInput.length >= 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(text = "Join Room Code", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
