package com.example.phoneremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.phoneremote.Hid
import java.util.Locale
import kotlin.math.max

@Composable
fun MouseScreen(hid: Hid) {
    var dragLocked by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.6f) }
    var touching by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            hid.hold(1, false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(26.dp))
                .background(NothingColors.Surface)
                .border(
                    width = if (touching) 1.5.dp else 1.dp,
                    color = if (touching) NothingColors.White else NothingColors.Border,
                    shape = RoundedCornerShape(26.dp)
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        touching = true
                        var fingers = 1
                        var travel = 0f
                        var x = 0f
                        var y = 0f
                        var wheel = 0f
                        try {
                            do {
                                val event = awaitPointerEvent()
                                val activeCount = event.changes.count { it.pressed }
                                fingers = max(fingers, activeCount)
                                val delta = event.calculatePan()
                                travel += delta.getDistance()
                                if (activeCount >= 2) {
                                    wheel += delta.y / 28f
                                    val w = wheel.toInt()
                                    if (w != 0) {
                                        hid.move(0, 0, w)
                                        wheel -= w
                                    }
                                } else if (fingers == 1 && activeCount == 1) {
                                    x += delta.x * speed
                                    y += delta.y * speed
                                    val ix = x.toInt()
                                    val iy = y.toInt()
                                    if (ix != 0 || iy != 0) {
                                        hid.move(ix, iy)
                                        x -= ix
                                        y -= iy
                                    }
                                }
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            touching = false
                        }
                        if (travel < 12f) {
                            hid.vibrateClick()
                            hid.click(if (fingers > 1) 2 else 1)
                        }
                    }
                }
        ) {
            DotGridCanvas()
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (dragLocked) "DRAG LOCKED" else "TOUCHPAD",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    color = if (dragLocked) NothingColors.White else NothingColors.Secondary
                )
                Text(
                    text = "Tap · click   2-finger tap · right click   2-finger drag · scroll",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = NothingColors.Dim
                )
            }
        }

        // Sensitivity Row
        NothingCard(padding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("SENSITIVITY")
                Text(
                    text = String.format(Locale.US, "%.1f×", speed),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = NothingColors.White
                )
            }
            Slider(
                value = speed,
                onValueChange = { speed = it },
                valueRange = 0.5f..4.0f,
                colors = SliderDefaults.colors(
                    thumbColor = NothingColors.White,
                    activeTrackColor = NothingColors.White,
                    inactiveTrackColor = NothingColors.SurfaceMuted
                )
            )
        }

        // Mouse Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NothingTileButton(
                label = "LEFT",
                modifier = Modifier.weight(1f),
                onClick = {
                    hid.vibrateClick()
                    if (dragLocked) {
                        dragLocked = false
                        hid.hold(1, false)
                    } else {
                        hid.click(1)
                    }
                }
            )
            NothingTileButton(
                label = "MID",
                modifier = Modifier.weight(0.75f),
                onClick = {
                    hid.vibrateClick()
                    hid.click(4)
                }
            )
            NothingTileButton(
                label = "RIGHT",
                modifier = Modifier.weight(1f),
                onClick = {
                    hid.vibrateClick()
                    hid.click(2)
                }
            )
            NothingTileButton(
                label = if (dragLocked) "LOCKED" else "DRAG",
                locked = dragLocked,
                modifier = Modifier.weight(1f),
                onClick = {
                    hid.vibrateClick(strong = true)
                    dragLocked = !dragLocked
                    hid.hold(1, dragLocked)
                }
            )
        }
    }
}
