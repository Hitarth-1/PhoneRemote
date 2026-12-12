package com.example.phoneremote.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.phoneremote.Hid

@Composable
fun MediaScreen(hid: Hid) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Transport Controls Card
        NothingCard(padding = 20.dp) {
            SectionLabel("PLAYBACK")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Previous
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(NothingColors.SurfaceRaised)
                        .border(1.dp, NothingColors.BorderStrong, CircleShape)
                        .clickable { hid.vibrateClick(); hid.media(0xB6) },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(22.dp)) {
                        val w = size.width; val h = size.height
                        drawLine(
                            NothingColors.White,
                            Offset(w * 0.24f, h * 0.24f),
                            Offset(w * 0.24f, h * 0.76f),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val p = Path().apply {
                            moveTo(w * 0.76f, h * 0.24f)
                            lineTo(w * 0.36f, h * 0.5f)
                            lineTo(w * 0.76f, h * 0.76f)
                            close()
                        }
                        drawPath(p, NothingColors.White)
                    }
                }

                // Play / Pause (Inverted pure white circle)
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(NothingColors.White)
                        .clickable { hid.vibrateClick(strong = true); hid.media(0xCD) },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(28.dp)) {
                        val w = size.width; val h = size.height
                        val p = Path().apply {
                            moveTo(w * 0.14f, h * 0.2f)
                            lineTo(w * 0.52f, h * 0.5f)
                            lineTo(w * 0.14f, h * 0.8f)
                            close()
                        }
                        drawPath(p, NothingColors.Black)
                        drawLine(
                            NothingColors.Black,
                            Offset(w * 0.68f, h * 0.24f),
                            Offset(w * 0.68f, h * 0.76f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            NothingColors.Black,
                            Offset(w * 0.86f, h * 0.24f),
                            Offset(w * 0.86f, h * 0.76f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Next
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(NothingColors.SurfaceRaised)
                        .border(1.dp, NothingColors.BorderStrong, CircleShape)
                        .clickable { hid.vibrateClick(); hid.media(0xB5) },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(22.dp)) {
                        val w = size.width; val h = size.height
                        val p = Path().apply {
                            moveTo(w * 0.24f, h * 0.24f)
                            lineTo(w * 0.64f, h * 0.5f)
                            lineTo(w * 0.24f, h * 0.76f)
                            close()
                        }
                        drawPath(p, NothingColors.White)
                        drawLine(
                            NothingColors.White,
                            Offset(w * 0.76f, h * 0.24f),
                            Offset(w * 0.76f, h * 0.76f),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        // Volume Card
        NothingCard {
            SectionLabel("VOLUME (HOLD FOR CONTINUOUS)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HoldRepeatTileButton(
                    label = "VOL −",
                    modifier = Modifier.weight(1f),
                    height = 56.dp,
                    onTrigger = { hid.vibrateClick(); hid.media(0xEA) }
                )
                NothingTileButton(
                    label = "MUTE",
                    modifier = Modifier.weight(1f),
                    height = 56.dp,
                    onClick = { hid.vibrateClick(strong = true); hid.media(0xE2) }
                )
                HoldRepeatTileButton(
                    label = "VOL +",
                    modifier = Modifier.weight(1f),
                    height = 56.dp,
                    onTrigger = { hid.vibrateClick(); hid.media(0xE9) }
                )
            }
            Text(
                text = "Tap for 1 step or press & hold to ramp smoothly. Mute is a toggle.",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = NothingColors.Dim
            )
        }

        // Brightness Card
        NothingCard {
            SectionLabel("DISPLAY BRIGHTNESS")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HoldRepeatTileButton(
                    label = "BRI −",
                    modifier = Modifier.weight(1f),
                    height = 50.dp,
                    onTrigger = { hid.vibrateClick(); hid.media(0x70) }
                )
                HoldRepeatTileButton(
                    label = "BRI +",
                    modifier = Modifier.weight(1f),
                    height = 50.dp,
                    onTrigger = { hid.vibrateClick(); hid.media(0x6F) }
                )
            }
            Text(
                text = "Applies to built-in laptop screens; external monitors usually ignore HID brightness.",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = NothingColors.Dim
            )
        }
    }
}
