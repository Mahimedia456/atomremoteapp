package com.atomosremote.nativeapp.ui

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * B48.40 / Phase 1: a presentational codec configuration bottom sheet.
 * No BLE/GATT/PacketLink references. No recorder GET or SET. No optimistic recorder state.
 * The choices and switches below change ONLY the local preview displayed in this sheet.
 * Future phases must bind hardware-confirmed GET values and then individually verified SETs.
 */
internal enum class CodecUiFamily(
    val caption: String,
    val profiles: List<String>,
    val evidence: String,
    val profileTitle: String = "Compression / profile"
) {
    H265("H.265", listOf("XQ", "HQ", "MQ", "LQ"), "Screenshot + binary"),
    PRORES_RAW("ProRes RAW", listOf("Standard", "HQ"), "Screenshot + binary"),
    DNXHD("DNxHD", listOf("36", "145", "220", "220x"), "Picker + binary", "DNxHD profile"),
    PRORES("ProRes", listOf("422", "422 HQ", "422 LT", "422 Proxy", "4444"), "Binary only"),
    H264("H.264", listOf("HQ", "MQ", "LQ"), "Binary only")
}

private val CodecBg = Color(0xFF071216)
private val CodecCard = Color(0xFF071216)
private val CodecBorder = Color(0xFF254048)
private val CodecText = Color(0xFFF2F3F4)
private val CodecMuted = Color(0xFF91A2A6)
private val CodecAccent = Color(0xFF49D5E1)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodecPhase1BottomSheet(onDismiss: () -> Unit) {
    var family by remember { mutableStateOf<CodecUiFamily?>(null) }
    var profile by remember { mutableStateOf<String?>(null) }
    var pixelFormat by remember { mutableStateOf<String?>(null) }
    var pulldown by remember { mutableStateOf<String?>(null) }
    var preRollPreview by remember { mutableStateOf(false) }
    var triggerPreview by remember { mutableStateOf(false) }
    var triggerSourcePreview by remember { mutableStateOf<String?>(null) }

    com.atomosremote.nativeapp.ui.theme.UnifiedRecorderSheet(
        onDismissRequest = onDismiss,
        containerColor = CodecBg,
        contentColor = CodecText,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Codec settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("MONITOR / Record", color = CodecMuted, fontSize = 12.sp)
                }
                TextButton(onClick = onDismiss) { Text("Close", color = CodecAccent) }
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(CodecCard).border(1.dp, CodecBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("PHASE 1  •  UI ONLY", color = CodecAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Choices are a local preview. No recorder GET/SET is active and no selection is a hardware readback.", color = CodecMuted, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CodecReadOnlyTile("Record format", "Not read", Modifier.weight(1f))
                CodecReadOnlyTile("Time remaining", "Not read", Modifier.weight(1f))
            }

            CodecSection("Codec") {
                val values = CodecUiFamily.values().toList()
                CodecChoiceGrid(
                    values = values.map { it.caption },
                    selected = family?.caption,
                    columns = 2,
                    onChoose = { chosen ->
                        family = values.first { it.caption == chosen }
                        profile = null
                        pixelFormat = null
                    }
                )
                Text("Available codec families must be confirmed by a live profile-list GET.", color = CodecMuted, fontSize = 11.sp)
            }

            CodecSection(family?.profileTitle ?: "Compression / profile") {
                if (family == null) {
                    CodecPlaceholder("Select a codec to show its own profiles")
                } else {
                    CodecChoiceGrid(
                        values = family!!.profiles,
                        selected = profile,
                        columns = 2,
                        onChoose = { profile = it }
                    )
                    Text("Evidence: ${family!!.evidence}. Profile availability on this recorder is GET-pending.", color = CodecMuted, fontSize = 11.sp)
                }
            }

            if (family == CodecUiFamily.H265) {
                CodecSection("Color format") {
                    CodecChoiceGrid(
                        values = listOf("10-bit 4:2:2", "8-bit 4:2:2", "8-bit 4:2:0"),
                        selected = pixelFormat,
                        columns = 1,
                        onChoose = { pixelFormat = it }
                    )
                    Text("H.265 choices were visible in Mac screenshots. Actual pixel-format values are GET-pending.", color = CodecMuted, fontSize = 11.sp)
                }
            } else {
                CodecSection("Color format") {
                    CodecPlaceholder("Codec-dependent values require hardware GET")
                }
            }

            CodecSection("Pulldown format") {
                CodecChoiceGrid(
                    values = listOf("None", "2:2", "3:2"),
                    selected = pulldown,
                    columns = 3,
                    onChoose = { pulldown = it }
                )
            }

            CodecSection("Pre-roll") {
                CodecSwitchRow("Pre-roll", preRollPreview) { preRollPreview = it }
            }
            CodecSection("Trigger") {
                CodecSwitchRow("Trigger", triggerPreview) { triggerPreview = it }
                Spacer(Modifier.height(8.dp))
                Text("Source", color = CodecMuted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                CodecChoiceGrid(
                    values = listOf("None", "Timecode"),
                    selected = triggerSourcePreview,
                    columns = 2,
                    onChoose = { triggerSourcePreview = it }
                )
            }
            Divider(color = CodecBorder)
            Text(
                "No Apply, no automatic SET, no inferred recorder state. Phase 2: verified GET for every field; Phase 3: one SET at a time.",
                color = CodecMuted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun CodecReadOnlyTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(CodecCard).border(1.dp, CodecBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, color = CodecMuted, fontSize = 11.sp)
        Text(value, color = CodecText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun CodecSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(title, color = CodecText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        content()
    }
}

@Composable
private fun CodecPlaceholder(message: String) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(CodecCard).padding(14.dp)
    ) { Text(message, color = CodecMuted, fontSize = 12.sp) }
}

@Composable
private fun CodecChoiceGrid(
    values: List<String>,
    selected: String?,
    columns: Int,
    onChoose: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.chunked(columns).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEach { value ->
                    val active = value == selected
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.weight(1f).clip(shape)
                            .background(if (active) CodecAccent else CodecCard)
                            .border(1.dp, if (active) CodecAccent else CodecBorder, shape)
                            .clickable { onChoose(value) }
                            .padding(horizontal = 11.dp, vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            value,
                            color = if (active) CodecBg else CodecText,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CodecSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(CodecCard).padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = CodecText, fontWeight = FontWeight.Medium, fontSize = 13.sp)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CodecBg,
                checkedTrackColor = CodecAccent,
                uncheckedThumbColor = CodecMuted,
                uncheckedTrackColor = CodecBorder
            )
        )
    }
}
