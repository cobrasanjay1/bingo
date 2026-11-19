package com.android.bingo.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.bingo.ui.theme.BingoDanger
import com.android.bingo.ui.theme.BingoMuted
import com.android.bingo.ui.theme.BingoSuccess

@Composable
fun AppHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(42.dp)
                            .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, shape = RoundedCornerShape(14.dp))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }
            }

            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                action?.invoke()
            }
        }
    }
}

enum class BingoButtonVariant {
    PRIMARY,
    SECONDARY,
    GHOST,
    DANGER
}

@Composable
fun BingoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: BingoButtonVariant = BingoButtonVariant.PRIMARY,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val containerColor = when (variant) {
        BingoButtonVariant.PRIMARY -> MaterialTheme.colorScheme.primary
        BingoButtonVariant.SECONDARY -> MaterialTheme.colorScheme.surface
        BingoButtonVariant.GHOST -> Color.Transparent
        BingoButtonVariant.DANGER -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
    }

    val contentColor = when (variant) {
        BingoButtonVariant.PRIMARY -> MaterialTheme.colorScheme.onPrimary
        BingoButtonVariant.SECONDARY -> Color.White
        BingoButtonVariant.GHOST -> MaterialTheme.colorScheme.primary
        BingoButtonVariant.DANGER -> MaterialTheme.colorScheme.error
    }

    val borderColor = when (variant) {
        BingoButtonVariant.SECONDARY -> MaterialTheme.colorScheme.outline
        BingoButtonVariant.DANGER -> MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
        else -> Color.Transparent
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.35f),
            disabledContentColor = contentColor.copy(alpha = 0.35f)
        ),
        border = if (borderColor != Color.Transparent) androidx.compose.foundation.BorderStroke(1.dp, borderColor) else null
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp
            )
            if (icon != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun BingoField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    isCodeField: Boolean = false,
    maxLength: Int = if (isCodeField) 5 else 20
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF777C8B),
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(start = 3.dp, bottom = 8.dp)
        )

        val height = if (isCodeField) 76.dp else 52.dp

        BasicTextField(
            value = value,
            onValueChange = {
                val input = if (isCodeField) it.uppercase() else it
                if (input.length <= maxLength) onValueChange(input)
            },
            singleLine = true,
            textStyle = TextStyle(
                color = Color.White,
                fontSize = if (isCodeField) 25.sp else 14.sp,
                fontWeight = if (isCodeField) FontWeight.Bold else FontWeight.Normal,
                textAlign = if (isCodeField) TextAlign.Center else TextAlign.Start,
                letterSpacing = if (isCodeField) 8.sp else 0.sp
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height)
                        .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(15.dp))
                        .border(
                            width = if (isCodeField) 1.5.dp else 1.dp,
                            color = if (isCodeField) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(15.dp)
                        )
                        .padding(horizontal = 17.dp),
                    contentAlignment = if (isCodeField) Alignment.Center else Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = BingoMuted,
                            fontSize = if (isCodeField) 20.sp else 14.sp,
                            textAlign = if (isCodeField) TextAlign.Center else TextAlign.Start
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
fun BingoToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val thumbOffset by animateFloatAsState(
        targetValue = if (checked) 20f else 0f,
        label = "toggleThumb"
    )

    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (checked) MaterialTheme.colorScheme.primary else Color(0xFF343744))
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) MaterialTheme.colorScheme.onPrimary else Color(0xFF858997))
        )
    }
}

fun getInitials(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    val parts = trimmed.split("\\s+".toRegex()).filter { it.isNotEmpty() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
        parts.size == 1 -> {
            val word = parts[0]
            if (word.length >= 2) "${word[0]}${word[1]}"
            else word
        }
        else -> "?"
    }
}

@Composable
fun PlayerAvatar(
    name: String = "",
    playerIndex: Int = 0,
    size: Dp = 42.dp,
    showOnlineDot: Boolean = true
) {
    val avatarColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        Color(0xFFFF865B),
        BingoSuccess,
        Color(0xFF38BDF8),
        Color(0xFFF43F5E)
    )
    val color = avatarColors[playerIndex.coerceAtLeast(0) % avatarColors.size]
    val initials = getInitials(name)

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.32f))
            .border(1.dp, color.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = color,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.35f).sp
        )

        if (showOnlineDot && size >= 34.dp) {
            Box(
                modifier = Modifier
                    .size(size * 0.24f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(BingoSuccess)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun WordProgressDisplay(
    completedLineCount: Int = 0,
    isCompact: Boolean = false
) {
    val letters = listOf("B", "I", "N", "G", "O")
    val count = completedLineCount.coerceIn(0, 5)

    Row(
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        letters.forEachIndexed { index, letter ->
            val isDone = index < count
            val size = if (isCompact) 16.dp else 31.dp
            val fontSize = if (isCompact) 7.sp else 13.sp

            Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(if (isCompact) 4.dp else 9.dp))
                    .background(if (isDone) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        1.dp,
                        if (isDone) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(if (isCompact) 4.dp else 9.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = letter,
                    color = if (isDone) MaterialTheme.colorScheme.primary else Color(0xFF666B77),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = fontSize,
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                )
            }
        }
    }
}

@Composable
fun HeroBallGraphic() {
    val infiniteTransition = rememberInfiniteTransition(label = "heroFloat")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ballY"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        contentAlignment = Alignment.Center
    ) {
        // Floating Numbers around
        Box(
            modifier = Modifier
                .offset(x = (-110).dp, y = (-40).dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("8", color = Color(0xFF7D8290), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        Box(
            modifier = Modifier
                .offset(x = 110.dp, y = (-50).dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("21", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        Box(
            modifier = Modifier
                .offset(x = (-125).dp, y = 45.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("3", color = Color(0xFF7D8290), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }

        Box(
            modifier = Modifier
                .offset(x = 120.dp, y = 40.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("17", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }

        // Center Hero 3D Lime/Primary Ball
        Box(
            modifier = Modifier
                .offset(y = floatOffset.dp)
                .size(130.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF5FFDE)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "25",
                    fontSize = 37.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF171A10)
                )
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    if (message.isNullOrBlank()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(BingoDanger.copy(alpha = 0.16f))
            .clickable { onDismiss() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = message, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(text = "DISMISS", color = BingoDanger, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
    }
}
