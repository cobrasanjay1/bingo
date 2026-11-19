package com.android.bingo.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.offline.NearbyService
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.NearbyHost
import com.android.bingo.ui.components.AppHeader
import com.android.bingo.ui.components.BingoField
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.theme.BingoMuted

private enum class JoinTab {
    ONLINE_CODE,
    LOCAL_NETWORK
}

@Composable
fun JoinRoomScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onPlayerNameChange: (String) -> Unit = {},
    onJoinRoom: () -> Unit,
    onSearchNearby: () -> Unit = {},
    onJoinNearbyHost: (NearbyHost) -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(JoinTab.ONLINE_CODE) }
    var pendingSearch by remember { mutableStateOf(false) }

    val btLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {}

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (pendingSearch && result.values.all { it }) {
            pendingSearch = false
            if (!NearbyService.isBluetoothEnabled(context)) {
                runCatching { btLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
            }
            onSearchNearby()
        }
    }

    fun requestSearchNearby() {
        if (!NearbyService.isBluetoothEnabled(context)) {
            runCatching { btLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
        }
        if (NearbyService.hasPermissions(context)) {
            onSearchNearby()
        } else {
            pendingSearch = true
            permissionLauncher.launch(NearbyService.requiredPermissions())
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader(title = "Join a Game", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Mode Tab Selector: ENTER CODE vs LOCAL NETWORK
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedTab == JoinTab.ONLINE_CODE) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { selectedTab = JoinTab.ONLINE_CODE },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ONLINE CODE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedTab == JoinTab.ONLINE_CODE) MaterialTheme.colorScheme.onPrimary else Color(0xFF9296A3)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedTab == JoinTab.LOCAL_NETWORK) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { selectedTab = JoinTab.LOCAL_NETWORK },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "LOCAL NETWORK",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedTab == JoinTab.LOCAL_NETWORK) MaterialTheme.colorScheme.onPrimary else Color(0xFF9296A3)
                        )
                    }
                }

                if (selectedTab == JoinTab.ONLINE_CODE) {
                    // Radar Icon
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.07f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Got a room code?",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Enter the 5-character code from your host.",
                            fontSize = 12.sp,
                            color = BingoMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    BingoField(
                        label = "ROOM CODE",
                        value = state.joinRoomInput,
                        onValueChange = onJoinCodeChange,
                        placeholder = "— — — — —",
                        isCodeField = true
                    )

                    BingoPrimaryButton(
                        text = "JOIN ONLINE ROOM",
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
                } else {
                    // Local Network Search
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.07f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Find Local Rooms",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Search for games hosted nearby via Bluetooth / Wi-Fi Direct.",
                            fontSize = 12.sp,
                            color = BingoMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    BingoPrimaryButton(
                        text = "SEARCH LOCAL ROOMS",
                        onClick = { requestSearchNearby() },
                        icon = Icons.Default.Search
                    )

                    if (state.nearbyStatus.isNotBlank()) {
                        Text(text = state.nearbyStatus, fontSize = 12.sp, color = BingoMuted, textAlign = TextAlign.Center)
                    }

                    state.nearbyHosts.forEach { host ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                .clickable { onJoinNearbyHost(host) }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = host.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text(text = "Tap to join local game", fontSize = 11.sp, color = BingoMuted)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}
