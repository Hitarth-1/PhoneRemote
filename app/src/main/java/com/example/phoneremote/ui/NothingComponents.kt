package com.example.phoneremote.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.phoneremote.ConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 1.6.sp,
        color = NothingColors.Secondary,
        modifier = modifier
    )
}

@Composable
fun NothingCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = NothingColors.Surface,
        border = BorderStroke(
            width = if (highlighted) 1.2.dp else 1.dp,
            color = if (highlighted) NothingColors.White else NothingColors.Border
        )
    ) {
        Column(
            modifier = Modifier.padding(padding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun NothingPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(42.dp),
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        border = BorderStroke(
            1.dp,
            when {
                !enabled -> NothingColors.Border
                inverted -> NothingColors.White
                else -> NothingColors.BorderStrong
            }
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (inverted) NothingColors.White else NothingColors.SurfaceRaised,
            contentColor = if (inverted) NothingColors.Black else NothingColors.White,
            disabledContainerColor = NothingColors.Surface,
            disabledContentColor = NothingColors.Dim
        )
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.0.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NothingTileButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    active: Boolean = false,
    locked: Boolean = false,
    subtitle: String? = null,
    height: Dp = 44.dp
) {
    val bg = when {
        active || locked -> NothingColors.White
        else -> NothingColors.SurfaceRaised
    }
    val fg = when {
        active || locked -> NothingColors.Black
        else -> NothingColors.White
    }
    val border = when {
        active || locked -> NothingColors.White
        else -> NothingColors.Border
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (locked) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(NothingColors.Black)
                    )
                }
                Text(
                    text = label,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = if (active || locked) NothingColors.Dim else NothingColors.Secondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun HoldRepeatTileButton(
    label: String,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier,
    initialDelayMs: Long = 260L,
    repeatIntervalMs: Long = 85L,
    height: Dp = 54.dp
) {
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) NothingColors.White else NothingColors.SurfaceRaised)
            .border(
                1.dp,
                if (pressed) NothingColors.White else NothingColors.Border,
                RoundedCornerShape(14.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onTrigger()
                    val job = scope.launch {
                        delay(initialDelayMs)
                        while (isActive) {
                            onTrigger()
                            delay(repeatIntervalMs)
                        }
                    }
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        job.cancel()
                        pressed = false
                    }
                }
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = if (pressed) NothingColors.Black else NothingColors.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NothingToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = NothingColors.White
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = NothingColors.Secondary
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NothingColors.Black,
                checkedTrackColor = NothingColors.White,
                checkedBorderColor = NothingColors.White,
                uncheckedThumbColor = NothingColors.Secondary,
                uncheckedTrackColor = NothingColors.SurfaceRaised,
                uncheckedBorderColor = NothingColors.BorderStrong
            )
        )
    }
}

@Composable
fun DotGridCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val spacing = 22.dp.toPx()
        val radius = 1.25.dp.toPx()
        var y = spacing
        while (y < size.height - spacing / 2) {
            var x = spacing
            while (x < size.width - spacing / 2) {
                drawCircle(
                    color = NothingColors.DotGrid,
                    radius = radius,
                    center = Offset(x, y)
                )
                x += spacing
            }
            y += spacing
        }
    }
}

@Composable
fun NothingTopBar(
    connectionState: ConnectionState,
    statusText: String,
    onStatusClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val isConnected = connectionState == ConnectionState.CONNECTED
    val isConnecting = connectionState == ConnectionState.CONNECTING ||
        connectionState == ConnectionState.INITIALIZING

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "PHONE REMOTE",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 2.2.sp,
                color = NothingColors.White
            )
            Text(
                text = "BT · HID",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 1.4.sp,
                color = NothingColors.Dim
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isConnected) NothingColors.White else NothingColors.SurfaceRaised)
                .border(
                    width = 1.dp,
                    color = if (isConnected) NothingColors.White else NothingColors.BorderStrong,
                    shape = CircleShape
                )
                .clickable(onClick = onStatusClick)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isConnected -> NothingColors.Black
                            isConnecting -> NothingColors.White.copy(alpha = pulse)
                            connectionState == ConnectionState.READY -> NothingColors.White
                            else -> NothingColors.Dim
                        }
                    )
            )
            Text(
                text = statusText.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.9.sp,
                color = if (isConnected) NothingColors.Black else NothingColors.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(136.dp)
            )
        }
    }
}

@Composable
fun NothingBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit
) {
    val tabs = listOf("LINK", "MOUSE", "KEYS", "MEDIA", "SLIDES")
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = CircleShape,
        color = NothingColors.Surface,
        border = BorderStroke(1.dp, NothingColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = selectedTab == index
                val fg = if (selected) NothingColors.Black else NothingColors.Secondary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (selected) NothingColors.White else Color.Transparent)
                        .clickable { onSelect(index) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        drawNavIcon(index, fg)
                    }
                    Text(
                        text = label,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawNavIcon(index: Int, color: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (index) {
        0 -> {
            // Link / Bluetooth-inspired glyph
            val path = Path().apply {
                moveTo(w * 0.35f, h * 0.25f)
                lineTo(w * 0.72f, h * 0.55f)
                lineTo(w * 0.5f, h * 0.85f)
                lineTo(w * 0.5f, h * 0.15f)
                lineTo(w * 0.72f, h * 0.42f)
                lineTo(w * 0.35f, h * 0.72f)
            }
            drawPath(path, color = color, style = stroke)
        }
        1 -> {
            // Mouse / Touchpad glyph
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.22f, h * 0.12f),
                size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.76f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.28f, w * 0.28f),
                style = stroke
            )
            drawLine(
                color = color,
                start = Offset(w * 0.5f, h * 0.26f),
                end = Offset(w * 0.5f, h * 0.44f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        2 -> {
            // Keyboard grid glyph
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.12f, h * 0.24f),
                size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.52f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f, w * 0.12f),
                style = stroke
            )
            drawLine(
                color = color,
                start = Offset(w * 0.3f, h * 0.6f),
                end = Offset(w * 0.7f, h * 0.6f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = color, radius = 1.1.dp.toPx(), center = Offset(w * 0.32f, h * 0.42f))
            drawCircle(color = color, radius = 1.1.dp.toPx(), center = Offset(w * 0.5f, h * 0.42f))
            drawCircle(color = color, radius = 1.1.dp.toPx(), center = Offset(w * 0.68f, h * 0.42f))
        }
        3 -> {
            // Media play triangle
            val path = Path().apply {
                moveTo(w * 0.28f, h * 0.2f)
                lineTo(w * 0.78f, h * 0.5f)
                lineTo(w * 0.28f, h * 0.8f)
                close()
            }
            drawPath(path, color = color, style = stroke)
        }
        else -> {
            // Slides / Presenter frame
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.14f, h * 0.18f),
                size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.5f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.1f, w * 0.1f),
                style = stroke
            )
            drawLine(
                color = color,
                start = Offset(w * 0.5f, h * 0.68f),
                end = Offset(w * 0.5f, h * 0.86f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(w * 0.32f, h * 0.86f),
                end = Offset(w * 0.68f, h * 0.86f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
