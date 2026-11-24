package com.android.bingo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.engine.Card
import com.android.bingo.engine.CardReview
import com.android.bingo.engine.lineLabel
import com.android.bingo.engine.reviewCard
import com.android.bingo.model.LocalPlayer
import com.android.bingo.ui.GameUiState
import com.android.bingo.ui.components.AppHeader
import com.android.bingo.ui.components.PlayerAvatar
import com.android.bingo.ui.theme.BingoBackground
import com.android.bingo.ui.theme.BingoBorder
import com.android.bingo.ui.theme.BingoLime
import com.android.bingo.ui.theme.BingoMuted
import com.android.bingo.ui.theme.BingoPurple
import com.android.bingo.ui.theme.BingoSurface

private fun placeLabel(index: Int): String = when (index) {
    0 -> "1st"
    1 -> "2nd"
    2 -> "3rd"
    else -> "${index + 1}th"
}

/**
 * Post-match comparison, available in every game mode: each player's card with the order in which
 * its numbers were cut, the lines it completed (and on which call), and the full order of calls.
 */
@Composable
fun CompareCardsScreen(
    state: GameUiState,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    // Same order as the standings: finishing order first, anyone not placed after that.
    val ranked: List<LocalPlayer> = remember(state.winners, state.players) {
        state.winners + state.players.filter { p -> state.winners.none { it.id == p.id } }
    }
    val reviews: List<CardReview?> = remember(ranked, state.callHistory, state.includeDiagonals) {
        ranked.map { p ->
            if (p.card.cells.size == 25) reviewCard(p.card, state.callHistory, state.includeDiagonals) else null
        }
    }

    var selected by remember { mutableStateOf(0) }
    var allCards by remember { mutableStateOf(false) }
    val selectedIndex = selected.coerceIn(0, (ranked.size - 1).coerceAtLeast(0))

    Surface(modifier = Modifier.fillMaxSize(), color = BingoBackground) {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AppHeader(title = "Compare cards", onBack = onClose)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // View switch
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip("ONE BY ONE", selected = !allCards) { allCards = false }
                    ModeChip("ALL CARDS", selected = allCards) { allCards = true }
                }

                if (ranked.isEmpty()) {
                    Text("No players to show.", color = BingoMuted, fontSize = 12.sp)
                } else if (!allCards) {
                    // Player picker
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ranked.forEachIndexed { i, p ->
                            val isSel = i == selectedIndex
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSel) BingoLime.copy(alpha = 0.18f) else BingoSurface)
                                    .border(1.dp, if (isSel) BingoLime else BingoBorder, RoundedCornerShape(12.dp))
                                    .clickable { selected = i }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PlayerAvatar(name = p.name, playerIndex = i, size = 24.dp, showOnlineDot = false)
                                Column {
                                    Text(p.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(placeLabel(i), fontSize = 9.sp, color = if (isSel) BingoLime else BingoMuted)
                                }
                            }
                        }
                    }

                    val player = ranked[selectedIndex]
                    val review = reviews[selectedIndex]
                    PlayerSummary(player, selectedIndex, review)
                    if (review != null) {
                        ReviewGrid(player.card, review, compact = false)
                        LineList(review)
                    } else {
                        CardUnavailable()
                    }
                    CallOrder(state.callHistory, highlightCalls = review?.lineCompletions?.map { it.atCall }?.toSet() ?: emptySet())
                } else {
                    // All cards, two per row, for a direct side-by-side comparison.
                    ranked.indices.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { i ->
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${placeLabel(i)} · ${ranked[i].name}",
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1
                                    )
                                    val review = reviews[i]
                                    Text(
                                        text = review?.let { r ->
                                            r.bingoAtCall?.let { "BINGO at call #$it" } ?: "${r.lineCompletions.size} lines, no BINGO"
                                        } ?: "Card not available",
                                        fontSize = 9.sp, color = BingoMuted
                                    )
                                    if (review != null) ReviewGrid(ranked[i].card, review, compact = true) else CardUnavailable()
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    CallOrder(state.callHistory, highlightCalls = emptySet())
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ModeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) BingoLime else BingoSurface)
            .border(1.dp, if (selected) BingoLime else BingoBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
            color = if (selected) Color(0xFF12140F) else Color.White
        )
    }
}

@Composable
private fun PlayerSummary(player: LocalPlayer, index: Int, review: CardReview?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BingoSurface)
            .border(1.dp, BingoBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(player.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("${placeLabel(index)} place · ${player.completedLineCount} lines", fontSize = 11.sp, color = BingoMuted)
        }
        Text(
            text = review?.bingoAtCall?.let { "BINGO at call #$it" } ?: "No BINGO",
            fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
            color = if (review?.bingoAtCall != null) BingoLime else BingoMuted
        )
    }
}

/** 5x5 card. Each cell shows its number and the call on which it was cut (#n); completed lines are tinted. */
@Composable
private fun ReviewGrid(card: Card, review: CardReview, compact: Boolean) {
    val completed = review.completedCells
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 10.dp else 14.dp))
            .background(BingoSurface)
            .border(1.dp, BingoBorder, RoundedCornerShape(if (compact) 10.dp else 14.dp))
            .padding(if (compact) 6.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
    ) {
        for (row in 0 until 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)) {
                for (col in 0 until 5) {
                    val index = row * 5 + col
                    val number = card.cells[index]
                    val cutAt = review.cutOrder[number]
                    val inLine = index in completed
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(if (compact) 4.dp else 8.dp))
                            .background(
                                when {
                                    inLine -> BingoLime.copy(alpha = 0.22f)
                                    cutAt != null -> BingoPurple.copy(alpha = 0.18f)
                                    else -> Color.White.copy(alpha = 0.04f)
                                }
                            )
                            .border(
                                0.5.dp,
                                when {
                                    inLine -> BingoLime.copy(alpha = 0.7f)
                                    cutAt != null -> BingoPurple.copy(alpha = 0.4f)
                                    else -> BingoBorder
                                },
                                RoundedCornerShape(if (compact) 4.dp else 8.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$number",
                            fontSize = if (compact) 10.sp else 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (cutAt != null) Color.White else Color.White.copy(alpha = 0.35f),
                            textAlign = TextAlign.Center
                        )
                        if (cutAt != null) {
                            Text(
                                text = if (compact) "$cutAt" else "#$cutAt",
                                fontSize = if (compact) 7.sp else 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (inLine) BingoLime else BingoMuted,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 3.dp, bottom = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LineList(review: CardReview) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BingoSurface)
            .border(1.dp, BingoBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("Lines in the order they were completed", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
        if (review.lineCompletions.isEmpty()) {
            Text("No line was completed.", fontSize = 11.sp, color = BingoMuted)
        } else {
            review.lineCompletions.forEachIndexed { i, c ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${i + 1}. ${lineLabel(c.line)}", fontSize = 11.sp, color = Color.White)
                    Text("call #${c.atCall}", fontSize = 11.sp, color = if (i == 4) BingoLime else BingoMuted)
                }
            }
        }
    }
}

/** The numbers in the order they were called (= the order they were cut on every card). */
@Composable
private fun CallOrder(calls: List<Int>, highlightCalls: Set<Int>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BingoSurface)
            .border(1.dp, BingoBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Order of calls (${calls.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
        if (highlightCalls.isNotEmpty()) {
            Text("Outlined = this player completed a line on that call", fontSize = 9.sp, color = BingoMuted)
        }
        calls.withIndex().toList().chunked(9).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (i, number) ->
                    val call = i + 1
                    val hit = call in highlightCalls
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(if (hit) 1.dp else 0.dp, if (hit) BingoLime else Color.Transparent, RoundedCornerShape(6.dp))
                            .padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("#$call", fontSize = 7.sp, color = BingoMuted)
                        Text("$number", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (hit) BingoLime else Color.White)
                    }
                }
                repeat(9 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CardUnavailable() {
    Text(
        text = "This player's card is not available (the server did not send it).",
        fontSize = 11.sp, color = BingoMuted,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}
