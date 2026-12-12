package com.example.phoneremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.phoneremote.Hid
import com.example.phoneremote.HidCodec
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun PresenterScreen(hid: Hid) {
    var presetMinutes by remember { mutableIntStateOf(10) }
    var remainingSeconds by remember { mutableIntStateOf(600) }
    var timerRunning by remember { mutableStateOf(false) }
    var alertedOneMinute by remember { mutableStateOf(false) }
    var alertedDone by remember { mutableStateOf(false) }
    var touchingPad by remember { mutableStateOf(false) }
    var drawHoldMode by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        onDispose {
            hid.hold(1, false)
        }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 60 && !alertedOneMinute) {
                alertedOneMinute = true
                hid.vibrateAlert()
            } else if (remainingSeconds == 0 && !alertedDone) {
                alertedDone = true
                timerRunning = false
                hid.vibrateAlert()
            }
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formattedTime = String.format(Locale.US, "%02d:%02d", mins, secs)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Primary Slide Controls (First to appear)
        NothingCard(padding = 12.dp) {
            SectionLabel("SLIDES")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NothingTileButton(
                    label = "← PREV",
                    height = 60.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { hid.vibrateClick(); hid.key(0x50) }
                )
                NothingTileButton(
                    label = "NEXT →",
                    active = true,
                    height = 60.dp,
                    modifier = Modifier.weight(1.3f),
                    onClick = { hid.vibrateClick(strong = true); hid.key(0x4F) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NothingTileButton(
                    label = "START",
                    height = 40.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { hid.vibrateClick(); hid.key(0x3E) }
                )
                NothingTileButton(
                    label = "END",
                    height = 40.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { hid.vibrateClick(); hid.key(0x29) }
                )
                NothingTileButton(
                    label = "BLACK",
                    height = 40.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { hid.vibrateClick(); hid.key(0x05) }
                )
            }
        }

        // 2. Large Spacious Trackpad / Draw Pad (First screen alongside slide buttons)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .testTag("presenter_trackpad")
                .clip(RoundedCornerShape(24.dp))
                .background(NothingColors.Surface)
                .border(
                    width = if (touchingPad) 1.5.dp else 1.dp,
                    color = if (touchingPad) NothingColors.White else NothingColors.Border,
                    shape = RoundedCornerShape(24.dp)
                )
                .pointerInput(drawHoldMode) {
                    awaitEachGesture {
                        awaitFirstDown()
                        touchingPad = true
                        var travel = 0f
                        var x = 0f
                        var y = 0f
                        if (drawHoldMode) {
                            hid.hold(1, true)
                        }
                        try {
                            do {
                                val event = awaitPointerEvent()
                                val delta = event.calculatePan()
                                travel += delta.getDistance()
                                x += delta.x * 1.5f
                                y += delta.y * 1.5f
                                val ix = x.toInt()
                                val iy = y.toInt()
                                if (ix != 0 || iy != 0) {
                                    hid.move(ix, iy)
                                    x -= ix
                                    y -= iy
                                }
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            if (drawHoldMode) {
                                hid.hold(1, false)
                            } else if (travel < 12f) {
                                hid.vibrateClick()
                                hid.click(1)
                            }
                            touchingPad = false
                        }
                    }
                }
        ) {
            DotGridCanvas()

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(true to "DRAW", false to "POINTER").forEach { (isDraw, title) ->
                    val active = drawHoldMode == isDraw
                    Text(
                        text = title,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = if (active) NothingColors.Black else NothingColors.Secondary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) NothingColors.White else NothingColors.SurfaceRaised)
                            .border(
                                1.dp,
                                if (active) NothingColors.White else NothingColors.Border,
                                CircleShape
                            )
                            .clickable {
                                hid.vibrateClick()
                                drawHoldMode = isDraw
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = when {
                        touchingPad && drawHoldMode -> "DRAWING..."
                        touchingPad -> "MOVING POINTER..."
                        drawHoldMode -> "SLIDE TRACKPAD · DRAW MODE"
                        else -> "SLIDE TRACKPAD · POINTER MODE"
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    letterSpacing = 1.1.sp,
                    color = if (touchingPad) NothingColors.White else NothingColors.Secondary
                )
                Text(
                    text = "Scroll down for Circle, Tick, Pen tools & Timer",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = NothingColors.Dim
                )
            }
        }

        // 3. Scroll-down section: Circle, Tick & Pointer Tools
        NothingCard {
            SectionLabel("QUICK SHAPES")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NothingTileButton(
                    label = "✓ DRAW TICK",
                    modifier = Modifier.weight(1f),
                    height = 48.dp,
                    onClick = {
                        hid.vibrateClick()
                        hid.draw(HidCodec.tickPoints())
                    }
                )
                NothingTileButton(
                    label = "○ DRAW CIRCLE",
                    modifier = Modifier.weight(1f),
                    height = 48.dp,
                    onClick = {
                        hid.vibrateClick()
                        hid.draw(HidCodec.circlePoints())
                    }
                )
            }

            SectionLabel("POINTER & PEN TOOLS")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NothingTileButton("LASER", modifier = Modifier.weight(1f), onClick = { hid.vibrateClick(); drawHoldMode = false; hid.key(0x0F, 1) })
                NothingTileButton("PEN", modifier = Modifier.weight(1f), onClick = { hid.vibrateClick(); drawHoldMode = true; hid.key(0x13, 1) })
                NothingTileButton("HILITE", modifier = Modifier.weight(1f), onClick = { hid.vibrateClick(); drawHoldMode = true; hid.key(0x0C, 1) })
                NothingTileButton("ERASE", modifier = Modifier.weight(1f), onClick = { hid.vibrateClick(); hid.key(0x08) })
            }

            NothingToggleRow(
                title = "Volume keys change slides",
                subtitle = "Use phone hardware volume buttons while on this tab",
                checked = hid.volumeSlideEnabled,
                onCheckedChange = { hid.setVolumeSlide(it) }
            )
        }

        // 4. Presenter Timer
        NothingCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    SectionLabel("TIMER")
                    Text(
                        text = formattedTime,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        letterSpacing = 2.sp,
                        color = NothingColors.White
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NothingPillButton(
                        label = if (timerRunning) "Pause" else "Start",
                        inverted = !timerRunning,
                        onClick = {
                            hid.vibrateClick()
                            if (remainingSeconds == 0) {
                                remainingSeconds = presetMinutes * 60
                                alertedOneMinute = false
                                alertedDone = false
                            }
                            timerRunning = !timerRunning
                        }
                    )
                    NothingPillButton(
                        label = "Reset",
                        onClick = {
                            hid.vibrateClick()
                            timerRunning = false
                            remainingSeconds = presetMinutes * 60
                            alertedOneMinute = false
                            alertedDone = false
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(5, 10, 15, 20).forEach { m ->
                    NothingTileButton(
                        label = "${m}M",
                        active = presetMinutes == m && !timerRunning,
                        height = 36.dp,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            hid.vibrateClick()
                            presetMinutes = m
                            timerRunning = false
                            remainingSeconds = m * 60
                            alertedOneMinute = false
                            alertedDone = false
                        }
                    )
                }
            }
        }
    }
}
