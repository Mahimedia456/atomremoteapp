package com.atomosremote.nativeapp.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsB48191PowerRow(
    control: Int,
    currentValue: MutableState<Int?>,
    currentBusy: MutableState<Boolean>,
    generalBusy: Boolean,
    verifiedUnit: Boolean,
    title: String,
    canRead: () -> Boolean,
    execute: suspend (Int, Int, Int) -> Int?,
    rowContent: @Composable (String, () -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val cyan = Color(0xFF49D5E1)

    var opened by remember { mutableStateOf(false) }
    var busy by currentBusy
    var stage by remember(verifiedUnit) { mutableIntStateOf(if (verifiedUnit) 3 else 0) }
    var value by currentValue
    var confirmTarget by remember { mutableStateOf<Int?>(null) }

    var status by remember {
        mutableStateOf(if (verifiedUnit) "Reading recorder..." else "Physical GET verification required")
    }

    fun run(operation: Int, expected: Int) {
        if (busy || !canRead()) {
            status = "Recorder busy or disconnected"
            return
        }

        busy = true
        if (operation != 0) value = null

        scope.launch {
            try {
                val actual = execute(
                    control, operation, expected
                )

                if (operation == 0) {
                    if (actual == null) {
                        status = "GET verification failed"
                    } else {
                        stage = actual

                        if (stage == 3) {
                            value = 0
                            status = "GET verified. SET available."
                        } else {
                            status = "Physical sample accepted"
                        }
                    }
                } else {
                    value = actual

                    status = if (actual == null)
                        "Unconfirmed. Check recorder."
                    else
                        "Recorder readback confirmed"
                }
            } finally {
                busy = false
            }
        }
    }

    rowContent(
        when (value) {
            0 -> "Off"
            1 -> "On"
            else -> "Not reported"
        }
    ) {
        opened = true
    }

    // Parent General entry owns automatic GET; sheet Refresh is explicit.

    if (opened) {
        ModalBottomSheet(
            onDismissRequest = {
                if (!busy) opened = false
            },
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
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        style =
                            MaterialTheme.typography.titleLarge
                    )

                    TextButton(
                        enabled = !generalBusy && !busy && stage == 3,
                        onClick = { run(1, 0) }
                    ) {
                        Text("Refresh", color = cyan)
                    }
                }

                if (busy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (stage < 3) {
                    val physical =
                        if (stage == 1) "On" else "Off"

                    Text(
                        "Set physical recorder $title to $physical"
                    )

                    Button(
                        enabled = !busy,
                        onClick = {
                            run(
                                0,
                                if (stage == 1) 1 else 0
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Capture $physical (${stage + 1}/3)"
                        )
                    }
                }

                Text("Current: ${when (value) {
                    0 -> "Off"; 1 -> "On"; else -> "Not reported"
                }}", color = cyan)
                listOf("Off", "On").forEachIndexed { id, label ->
                    B48179SettingsOption(
                        label = label,
                        selected = value == id,
                        enabled = !generalBusy && stage == 3 && !busy && value != null && value != id,
                        busy = false,
                        onClick = {
                            if (verifiedUnit) run(2, id)
                            else confirmTarget = id
                        }
                    )
                }
                if (generalBusy) Text("Reading recorder...", color = Color(0xFF91A2A6))
                else if (busy || value == null || stage < 3)
                    Text(status, color = Color(0xFF91A2A6))
            }
        }
    }

    confirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = {
                confirmTarget = null
            },
            title = { Text("Apply $title") },
            text = {
                Text(
                    "Experimental SET. Confirm recorder is idle " +
                    "and check physical result after this change."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmTarget = null
                        run(2, target)
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        confirmTarget = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
