package com.android.bingo.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.offline.NearbyService
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.NearbyHost
import com.android.bingo.ui.components.AppHeader
import com.android.bingo.ui.components.BingoButtonVariant
import com.android.bingo.ui.components.BingoField
import com.android.bingo.ui.components.BingoPrimaryButton
import com.android.bingo.ui.components.ErrorBanner
import com.android.bingo.ui.theme.BingoBackground
import com.android.bingo.ui.theme.BingoBorder
import com.android.bingo.ui.theme.BingoMuted
import com.android.bingo.ui.theme.BingoSurface

private enum class PendingAction { HOST, SEARCH }

@Composable
fun NearbyScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onPlayerNameChange: (String) -> Unit,
    onHost: () -> Unit,
    onSearch: () -> Unit,
    onJoin: (NearbyHost) -> Unit,
    onDismissError: () -> Unit
) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<PendingAction?>(null) }

    fun run(action: PendingAction) = when (action) {
        PendingAction.HOST -> onHost()
        PendingAction.SEARCH -> onSearch()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val action = pending
        pending = null
        if (action != null && result.values.all { it }) run(action)
    }

    fun request(action: PendingAction) {
        if (NearbyService.hasPermissions(context)) {
            run(action)
        } else {
            pending = action
            permissionLauncher.launch(NearbyService.requiredPermissions())
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BingoBackground) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader(title = "Play Nearby", onBack = onBack)
            ErrorBanner(message = state.errorMessage, onDismiss = onDismissError)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Play with friends in the same room using Bluetooth / Wi-Fi Direct. No internet needed.",
                    fontSize = 13.sp,
                    color = BingoMuted
                )

                BingoField(
                    label = "PLAYER NAME",
                    value = state.playerName,
                    onValueChange = onPlayerNameChange,
                    placeholder = "Enter your name"
                )

                BingoPrimaryButton(
                    text = "HOST A GAME",
                    onClick = { request(PendingAction.HOST) },
                    icon = Icons.Default.Star
                )
                BingoPrimaryButton(
                    text = "FIND A GAME",
                    onClick = { request(PendingAction.SEARCH) },
                    variant = BingoButtonVariant.SECONDARY,
                    icon = Icons.Default.ChevronRight
                )

                if (state.nearbyStatus.isNotBlank()) {
                    Text(text = state.nearbyStatus, fontSize = 12.sp, color = BingoMuted)
                }

                state.nearbyHosts.forEach { host ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(BingoSurface)
                            .border(1.dp, BingoBorder, RoundedCornerShape(16.dp))
                            .clickable { onJoin(host) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(text = host.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(text = "Tap to join", fontSize = 11.sp, color = BingoMuted)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }
    }
}
