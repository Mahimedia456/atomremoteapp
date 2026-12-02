package com.atomosremote.nativeapp.ui.settings

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsB481922PriorityCapture(
    canRead: () -> Boolean,
    requestGet: (Int) -> Boolean,
    readEvents: () -> List<String>,
    freshEvents: (List<String>) -> List<String>,
    rowContent: @Composable (String, () -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val ready by rememberUpdatedState(canRead)
    val request by rememberUpdatedState(requestGet)
    val events by rememberUpdatedState(readEvents)
    val delta by rememberUpdatedState(freshEvents)
    val sequence = listOf("DC", "Battery", "Manual", "DC")
    val cyan = Color(0xFF49D5E1)
    var opened by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var stage by remember { mutableIntStateOf(0) }
    var diagnostics by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Priority mapping not verified") }

    suspend fun captureQuery(mode: String, opcode: Int, label: String): Boolean {
        val before = events().toList()
        if (before.isEmpty()) return false
        // Retry only rejected admission, never a queued request.
        var accepted = false
        for (i in 1..30) {
            if (!ready()) return false
            if (request(opcode)) {
                accepted = true
                break
            }
            delay(100L)
        }
        Log.i("AtomRemoteB481922", "QUERY mode=$mode opcode=${opcode.toString(16)} accepted=$accepted")
        if (!accepted) return false

        var delivered = false
        for (i in 1..40) {
            delay(100L)
            if (!ready()) return false
            val fresh = delta(before)
            if (fresh.any { it.contains("TRANSPORT DELIVERED label=B12.$label") }) {
                delivered = true
                break
            }
        }
        if (!delivered) {
            Log.i("AtomRemoteB481922", "QUERY_TIMEOUT mode=$mode label=$label")
            return false
        }
        delay(350L)
        val fresh = delta(before)
        // Preserve raw evidence, not a decoded or claimed priority value.
        val payloads = fresh.filter { it.contains("REMOTE PAYLOAD") }
        Log.i("AtomRemoteB481922", "QUERY_DONE mode=$mode label=$label rxCount=${payloads.size}")
        payloads.forEach { Log.i("AtomRemoteB481922", "SAMPLE mode=$mode query=$label $it") }
        return true
    }

    rowContent("Not verified") { opened = true }
    if (opened) {
        ModalBottomSheet(
            onDismissRequest = { if (!busy) opened = false },
            containerColor = Color(0xFF071216),
            contentColor = Color.White
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Power Priority Mode", style = MaterialTheme.typography.titleLarge)
                listOf("DC", "Battery", "Manual").forEach { name ->
                    B48179SettingsOption(
                        label = name, selected = false, enabled = false,
                        busy = false, onClick = {}
                    )
                }
                Text("Current: Not reported", color = cyan)
                Text("Power Priority mapping is still being investigated.", color = Color(0xFF91A2A6))
                TextButton(enabled = !busy, onClick = { diagnostics = !diagnostics }) {
                    Text(if (diagnostics) "Hide diagnostics" else "Capture diagnostics", color = cyan)
                }
                if (diagnostics) {
                if (stage < sequence.size) {
                    val mode = sequence[stage]
                    Text("Set physical recorder to $mode, then capture.")
                    Button(
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (!busy && ready()) {
                                busy = true
                                scope.launch {
                                    try {
                                        Log.i("AtomRemoteB481922", "PHYSICAL mode=$mode stage=$stage")
                                        val a = captureQuery(mode, 0x04B0, "DeviceInfoGet")
                                        val b = if (a) captureQuery(mode, 0x0640, "B481922ApplicationStateGet") else false
                                        if (a && b) {
                                            stage++
                                            status = if (stage == sequence.size)
                                                "Capture complete. Protocol review required."
                                            else "Capture recorded. Change physical mode."
                                            Log.i("AtomRemoteB481922", "STAGE_DONE mode=$mode count=$stage")
                                        } else {
                                            status = "GET admission or delivery incomplete. Check connection."
                                        }
                                    } finally {
                                        busy = false
                                    }
                                }
                            } else {
                                status = "Recorder busy or disconnected"
                            }
                        }
                    ) { Text("Capture $mode (${stage + 1}/4)") }
                } else {
                    TextButton(onClick = {
                        stage = 0
                        status = "Ready for new capture"
                    }) { Text("Reset capture", color = cyan) }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(status, color = Color(0xFF90A4AE))
                Text("Evidence only. SET locked until exact priority mapping is proven.")
                }
            }
        }
    }
}
