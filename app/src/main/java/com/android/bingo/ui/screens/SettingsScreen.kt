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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.components.AppHeader
import com.android.bingo.ui.components.BingoToggle
import com.android.bingo.ui.components.PlayerAvatar
import com.android.bingo.ui.theme.BingoMuted

@Composable
fun SettingsScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onPlayerNameChange: (String) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onThemeChange: (String) -> Unit
) {
    var showHowToPlay by remember { mutableStateOf(false) }
    var showAboutBingo by remember { mutableStateOf(false) }

    if (showHowToPlay) {
        AlertDialog(
            onDismissRequest = { showHowToPlay = false },
            title = {
                Text(
                    text = "How to Play BINGO",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color.White
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "1. Setup Your Card",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Shuffle or swap numbers on your 5x5 card before locking.",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )

                    Text(
                        text = "2. Take Turns Calling Numbers",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Tap any uncalled number on your turn. Every player marks that number on their card.",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )

                    Text(
                        text = "3. Complete 5 Lines to Win",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Complete 5 horizontal, vertical, or diagonal lines to get BINGO!",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHowToPlay = false }) {
                    Text("GOT IT", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showAboutBingo) {
        AlertDialog(
            onDismissRequest = { showAboutBingo = false },
            title = {
                Text(
                    text = "About BINGO",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color.White
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "BINGO Multiplayer Engine",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "A modern multiplayer Bingo game engine built with Pure Kotlin, Jetpack Compose, Ktor, Render WebSockets, Supabase PostgreSQL, and Google Nearby Connections for offline play.",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Text(
                        text = "Designed with Figma UI & Material 3.",
                        fontSize = 11.sp,
                        color = BingoMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutBingo = false }) {
                    Text("CLOSE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp)
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader(title = "Settings", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Profile Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(19.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.11f), MaterialTheme.colorScheme.surface)
                            )
                        )
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(19.dp))
                        .padding(17.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerAvatar(name = state.playerName, playerIndex = 0, size = 64.dp, showOnlineDot = false)
                        Spacer(modifier = Modifier.width(13.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "DISPLAY NAME", fontSize = 10.sp, color = Color(0xFF737886), letterSpacing = 1.sp)
                            OutlinedTextField(
                                value = state.playerName,
                                onValueChange = onPlayerNameChange,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Section: Game Experience
                Text(
                    text = "GAME EXPERIENCE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF777C8B),
                    letterSpacing = 1.3.sp,
                    modifier = Modifier.padding(start = 3.dp, top = 4.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(19.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(19.dp))
                        .padding(horizontal = 15.dp)
                ) {
                    Column {
                        SettingLineItem(
                            icon = Icons.Default.VolumeUp,
                            title = "Sound effects",
                            sub = "Calls, wins and button sounds",
                            action = { BingoToggle(checked = state.soundEnabled, onCheckedChange = onToggleSound) }
                        )

                        SettingLineItem(
                            icon = Icons.Default.Vibration,
                            title = "Haptics",
                            sub = "Tactile feedback while playing",
                            action = { BingoToggle(checked = state.hapticsEnabled, onCheckedChange = onToggleHaptics) }
                        )
                    }
                }

                // Section: Appearance
                Text(
                    text = "APPEARANCE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF777C8B),
                    letterSpacing = 1.3.sp,
                    modifier = Modifier.padding(start = 3.dp, top = 4.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Midnight", "Cosmic", "Deep sea").forEachIndexed { i, themeName ->
                        val isSelected = state.currentTheme == themeName
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .clickable { onThemeChange(themeName) }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            when (i) {
                                                1 -> Color(0xFF161126)
                                                2 -> Color(0xFF0C1A20)
                                                else -> Color(0xFF101116)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (i) {
                                                    1 -> Color(0xFF7657FF)
                                                    2 -> Color(0xFF36D399)
                                                    else -> Color(0xFFA6F000)
                                                }
                                            )
                                    )
                                }

                                Text(
                                    text = themeName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color(0xFF9296A3),
                                    modifier = Modifier.padding(top = 7.dp)
                                )
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }

                // Section: More
                Text(
                    text = "MORE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF777C8B),
                    letterSpacing = 1.3.sp,
                    modifier = Modifier.padding(start = 3.dp, top = 4.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(19.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(19.dp))
                        .padding(horizontal = 14.dp)
                ) {
                    Column {
                        LinkListItem(icon = Icons.Default.Star, title = "How to play", onClick = { showHowToPlay = true })
                        LinkListItem(icon = Icons.Default.Info, title = "About BINGO", onClick = { showAboutBingo = true })
                    }
                }

                // Version Footer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "Version ${androidx.compose.ui.platform.LocalContext.current.let { c -> runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "" }}", fontSize = 10.sp, color = Color(0xFF6D7280))
                    Text(text = "Made for game night.", fontSize = 10.sp, color = Color(0xFF6D7280))
                }
            }
        }
    }
}

@Composable
fun SettingLineItem(
    icon: ImageVector,
    title: String,
    sub: String,
    action: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }

        Spacer(modifier = Modifier.width(11.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(text = sub, fontSize = 10.sp, color = Color(0xFF747986))
        }

        action()
    }
}

@Composable
fun LinkListItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(59.dp)
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
        }

        Spacer(modifier = Modifier.width(11.dp))

        Text(text = title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))

        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFF666B77), modifier = Modifier.size(16.dp))
    }
}
