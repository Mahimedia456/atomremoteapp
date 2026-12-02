package com.atomosremote.nativeapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/**
 * B48.40.1 - Monitor-only entry into Phase-1 codec preview.
 * No hardware requests and no calls to the existing Remote codec SET callbacks.
 * This launcher takes no space in the Monitor layout: it is a small floating entry.
 */
@Composable
internal fun MonitorCodecPhase1Launcher() {
    var showCodecPhase1 by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)

    Popup(
        alignment = androidx.compose.ui.Alignment.TopEnd,
        offset = IntOffset(-18, 112),
        properties = PopupProperties(focusable = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(Color(0xFF22272D))
                .border(1.dp, Color(0xFF626B75), shape)
                .clickable { showCodecPhase1 = true }
                .padding(horizontal = 15.dp, vertical = 10.dp)
        ) {
            Text(
                text = "CODEC SETTINGS",
                color = Color(0xFFF2F3F4),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
    if (showCodecPhase1) {
        CodecPhase1BottomSheet(onDismiss = { showCodecPhase1 = false })
    }
}
