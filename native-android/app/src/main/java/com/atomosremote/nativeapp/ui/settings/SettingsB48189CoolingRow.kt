package com.atomosremote.nativeapp.ui.settings

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsB48189CoolingRow(
    currentValue: MutableState<Int?>,
    currentBusy: MutableState<Boolean>,
    generalBusy: Boolean,
    canRead: () -> Boolean,
    requestGet: () -> Boolean,
    applySet: suspend (Int, Int) -> Int?,
    readEvents: () -> List<String>,
    freshEvents: (List<String>) -> List<String>,
    rowContent: @Composable (
        String,
        () -> Unit
    ) -> Unit
) {
    var opened by remember { mutableStateOf(false) }
    var nonce by remember { mutableIntStateOf(0) }
    var busy by currentBusy
    var value by currentValue
    var b481902Pending by remember {
        mutableStateOf<Pair<Int, Int>?>(null)
    }

    var status by remember {
        mutableStateOf("Awaiting recorder GET")
    }

    val cyan = Color(0xFF49D5E1)

    val display = when (value) {
        0 -> "Auto"
        1 -> "Low"
        2 -> "Medium"
        else -> "Not reported"
    }

    rowContent(display) {
        opened = true
    }

    LaunchedEffect(nonce) {
        if (!opened || nonce == 0 || generalBusy) return@LaunchedEffect

        value = null
        busy = true

        try {
            if (!canRead()) {
                status = "Recorder busy or disconnected"
                return@LaunchedEffect
            }

            val selection = b481902Pending
            b481902Pending = null

            if (selection != null) {
                status = "Applying Cooling Mode..."

                val actual = applySet(
                    selection.first,
                    selection.second
                )

                value = actual

                status = if (actual == selection.second)
                    "Recorder readback confirmed"
                else
                    "SET unconfirmed or blocked. Refresh before retry."

                return@LaunchedEffect
            }

            val before = readEvents()

            if (before.isEmpty()) {
                status = "Recorder evidence unavailable"
                return@LaunchedEffect
            }

            status = "Reading Cooling Mode..."

            val accepted = requestGet()

            Log.i(
                "AtomRemoteB48189",
                "COOLING_GET queued=$accepted"
            )

            if (!accepted) {
                status = "Transport busy. Tap Refresh."
                return@LaunchedEffect
            }

            val rxPattern = Regex(
                """REMOTE PAYLOAD local=true packetId=\d+ payloadLen=2 messageType=33990 data=(080[012])\b""",
                RegexOption.IGNORE_CASE
            )

            for (attempt in 1..30) {
                delay(100)

                if (!canRead()) {
                    status = "Recorder connection or state changed"
                    return@LaunchedEffect
                }

                val events = freshEvents(before)

                val delivered = events.any {
                    it.contains(
                        "TRANSPORT DELIVERED label=B12.B48188CCoolingGetCandidate"
                    )
                }

                val replies = events.mapNotNull {
                    rxPattern.find(it)?.groupValues?.get(1)
                }

                if (delivered && replies.size == 1) {
                    val raw = replies.single()

                    value = raw.takeLast(2).toInt(16)

                    status = "Current value confirmed"

                    Log.i(
                        "AtomRemoteB48189",
                        "COOLING_RX type=0x84C6 raw=$raw value=$value"
                    )

                    return@LaunchedEffect
                }
            }

            status = "No fresh typed Cooling response. Tap Refresh."

        } finally {
            busy = false
        }
    }

    if (opened) {
        ModalBottomSheet(
            onDismissRequest = { if (!busy) opened = false },
            containerColor = Color(0xFF071216),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(20.dp),
                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    Text(
                        "Cooling Mode",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )

                    TextButton(
                        enabled = !generalBusy && !busy,
                        onClick = { nonce++ }
                    ) {
                        Text("Refresh", color = cyan)
                    }
                }

                if (busy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = cyan
                    )
                }

                Text("Current: ${when (value) {
                    0 -> "Auto"; 1 -> "Low"; 2 -> "Medium"; else -> "Not reported"
                }}", color = cyan)
                listOf("Auto", "Low", "Medium").forEachIndexed { index, name ->
                    B48179SettingsOption(
                        label = name,
                        selected = value == index,
                        enabled = !generalBusy && !busy && value != null && value != index,
                        busy = false,
                        onClick = {
                            val before = value
                            if (!busy && before != null && before != index) {
                                busy = true
                                b481902Pending = before to index
                                nonce++
                            }
                        }
                    )
                }
                if (generalBusy) Text("Reading recorder...", color = Color(0xFF91A2A6))
                else if (busy || value == null) Text(status, color = Color(0xFF91A2A6))
            }
        }
    }
}
