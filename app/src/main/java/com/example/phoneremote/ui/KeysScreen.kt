package com.example.phoneremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.phoneremote.Hid

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeysScreen(hid: Hid) {
    val clipboard = LocalClipboardManager.current
    var oneShotMods by remember { mutableIntStateOf(0) }
    var lockedMods by remember { mutableIntStateOf(0) }
    val blank = remember { TextFieldValue("    ", TextRange(4)) }
    var field by remember { mutableStateOf(blank) }
    var editShortcuts by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val activeMods = oneShotMods or lockedMods

    fun press(code: Int, extra: Int = 0) {
        hid.vibrateClick()
        hid.key(code, activeMods or extra)
        oneShotMods = 0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Typing bar + Clipboard Paste
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = field,
                onValueChange = { new ->
                    val old = field.text
                    val same = old.commonPrefixWith(new.text).length
                    repeat(old.length - same) { press(0x2A) }
                    val added = new.text.substring(same)
                    if (activeMods != 0 && added.length == 1) {
                        hid.charKey(added[0])?.let { (code, shiftMod) ->
                            press(code, shiftMod)
                        }
                    } else if (added.isNotEmpty()) {
                        hid.type(added)
                    }
                    field = if (new.text.length < 4 || new.text.length > 100) blank else new
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                placeholder = {
                    Text(
                        "Tap to type on PC...",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = NothingColors.Secondary
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = NothingColors.Surface,
                    unfocusedContainerColor = NothingColors.Surface,
                    focusedBorderColor = NothingColors.White,
                    unfocusedBorderColor = NothingColors.Border,
                    focusedTextColor = NothingColors.White,
                    unfocusedTextColor = NothingColors.White,
                    cursorColor = NothingColors.White
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false
                )
            )
            NothingPillButton(
                label = "Paste",
                onClick = {
                    hid.vibrateClick()
                    val clip = clipboard.getText()?.text
                    if (!clip.isNullOrEmpty()) {
                        hid.type(clip)
                    }
                }
            )
        }

        // Sticky Modifier Strip (tap = one-shot, long-press = lock)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("CTRL" to 1, "SHIFT" to 2, "ALT" to 4, "WIN" to 8).forEach { (name, bit) ->
                    val isLocked = lockedMods and bit != 0
                    val isOneShot = oneShotMods and bit != 0
                    NothingTileButton(
                        label = name,
                        active = isOneShot,
                        locked = isLocked,
                        modifier = Modifier.weight(1f),
                        height = 40.dp,
                        onClick = {
                            hid.vibrateClick()
                            if (isLocked) {
                                lockedMods = lockedMods and bit.inv()
                            } else {
                                oneShotMods = oneShotMods xor bit
                            }
                        },
                        onLongClick = {
                            hid.vibrateClick(strong = true)
                            oneShotMods = oneShotMods and bit.inv()
                            lockedMods = lockedMods xor bit
                        }
                    )
                }
            }
            Text(
                text = "Tap modifier for 1 key · Long-press to lock",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = NothingColors.Dim
            )
        }

        // Scrollable keys + shortcuts
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionLabel("NAVIGATION & SYSTEM")
            val primaryKeys = listOf(
                "ESC" to 0x29, "TAB" to 0x2B, "BKSP" to 0x2A, "DEL" to 0x4C,
                "SPACE" to 0x2C, "ENTER" to 0x28, "HOME" to 0x4A, "END" to 0x4D,
                "PGUP" to 0x4B, "PGDN" to 0x4E
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                primaryKeys.forEach { (label, code) ->
                    NothingTileButton(label = label, height = 38.dp, onClick = { press(code) })
                }
            }

            // Arrow cluster
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("←" to 0x50, "↑" to 0x52, "↓" to 0x51, "→" to 0x4F).forEach { (label, code) ->
                    NothingTileButton(
                        label = label,
                        modifier = Modifier.weight(1f),
                        height = 40.dp,
                        onClick = { press(code) }
                    )
                }
            }

            SectionLabel("FUNCTION KEYS")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..12).forEach { f ->
                    NothingTileButton(
                        label = "F$f",
                        height = 36.dp,
                        onClick = { press(0x39 + f) }
                    )
                }
            }

            // Shortcuts Header + Edit controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("SHORTCUTS")
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (editShortcuts) {
                        Text(
                            text = "+ ADD",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = NothingColors.White,
                            modifier = Modifier.clickable { showAddDialog = true }
                        )
                        Text(
                            text = "RESET",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = NothingColors.Secondary,
                            modifier = Modifier.clickable { hid.resetShortcuts() }
                        )
                    }
                    Text(
                        text = if (editShortcuts) "DONE" else "EDIT",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = NothingColors.White,
                        modifier = Modifier.clickable { editShortcuts = !editShortcuts }
                    )
                }
            }

            val grouped = hid.shortcuts.groupBy { it.group }
            grouped.forEach { (group, items) ->
                NothingCard(padding = 12.dp) {
                    Text(
                        text = group.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        color = NothingColors.Secondary
                    )
                    if (!editShortcuts) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items.forEach { sc ->
                                NothingTileButton(
                                    label = sc.label,
                                    height = 38.dp,
                                    onClick = { press(sc.keyCode, sc.modifiers) }
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items.forEach { sc ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = sc.label,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        color = NothingColors.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NothingTileButton("↑", height = 32.dp, onClick = { hid.moveShortcut(sc.id, -1) })
                                        NothingTileButton("↓", height = 32.dp, onClick = { hid.moveShortcut(sc.id, 1) })
                                        NothingTileButton("✕", height = 32.dp, onClick = { hid.removeShortcut(sc.id) })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }

    if (showAddDialog) {
        AddShortcutDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { group, label, code, mods ->
                hid.addShortcut(group, label, code, mods)
                showAddDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddShortcutDialog(
    onDismiss: () -> Unit,
    onAdd: (group: String, label: String, keyCode: Int, modifiers: Int) -> Unit
) {
    var mods by remember { mutableIntStateOf(1) }
    var selectedKeyIdx by remember { mutableIntStateOf(0) }
    var group by remember { mutableStateOf("Custom") }
    var customLabel by remember { mutableStateOf("") }

    val keyOptions = remember {
        ('A'..'Z').map { it.toString() to (4 + (it - 'A')) } +
            listOf(
                "Esc" to 0x29, "Tab" to 0x2B, "Space" to 0x2C,
                "Enter" to 0x28, "Del" to 0x4C, "F4" to 0x3D, "F5" to 0x3E, "F11" to 0x44
            )
    }

    val chosen = keyOptions[selectedKeyIdx]
    val autoLabel = buildString {
        if (mods and 1 != 0) append("Ctrl+")
        if (mods and 2 != 0) append("Shift+")
        if (mods and 4 != 0) append("Alt+")
        if (mods and 8 != 0) append("Win+")
        append(chosen.first)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NothingColors.Surface,
        titleContentColor = NothingColors.White,
        textContentColor = NothingColors.OffWhite,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text("NEW SHORTCUT", fontFamily = FontFamily.Monospace, fontSize = 14.sp, letterSpacing = 1.4.sp)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionLabel("MODIFIERS")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Ctrl" to 1, "Shift" to 2, "Alt" to 4, "Win" to 8).forEach { (name, bit) ->
                        NothingTileButton(
                            label = name,
                            active = mods and bit != 0,
                            height = 34.dp,
                            modifier = Modifier.weight(1f),
                            onClick = { mods = mods xor bit }
                        )
                    }
                }
                SectionLabel("KEY (${chosen.first})")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    keyOptions.forEachIndexed { idx, (k, _) ->
                        NothingTileButton(
                            label = k,
                            active = idx == selectedKeyIdx,
                            height = 32.dp,
                            onClick = { selectedKeyIdx = idx }
                        )
                    }
                }
                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    singleLine = true,
                    label = { Text("Label (default: $autoLabel)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NothingColors.White,
                        unfocusedBorderColor = NothingColors.BorderStrong,
                        focusedTextColor = NothingColors.White,
                        unfocusedTextColor = NothingColors.White,
                        cursorColor = NothingColors.White
                    )
                )
                OutlinedTextField(
                    value = group,
                    onValueChange = { group = it },
                    singleLine = true,
                    label = { Text("Group") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NothingColors.White,
                        unfocusedBorderColor = NothingColors.BorderStrong,
                        focusedTextColor = NothingColors.White,
                        unfocusedTextColor = NothingColors.White,
                        cursorColor = NothingColors.White
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onAdd(
                    group.trim().ifEmpty { "Custom" },
                    customLabel.trim().ifEmpty { autoLabel },
                    chosen.second,
                    mods
                )
            }) {
                Text("ADD", fontFamily = FontFamily.Monospace, color = NothingColors.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", fontFamily = FontFamily.Monospace, color = NothingColors.Secondary)
            }
        }
    )
}
