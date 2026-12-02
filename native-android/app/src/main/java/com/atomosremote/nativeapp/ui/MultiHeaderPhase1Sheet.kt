package com.atomosremote.nativeapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atomosremote.nativeapp.multi.Mdp1Recorder
import com.atomosremote.nativeapp.multi.MultiHeaderPhase1Manager
import java.util.Locale

private val mdMint = Color(0xFF49D5E1)
private val mdBg = Color(0xFF091316)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MultiHeaderPhase1Sheet(manager: MultiHeaderPhase1Manager, onDismiss: () -> Unit) {
    com.atomosremote.nativeapp.ui.theme.UnifiedRecorderSheet(
        onDismissRequest = { manager.stopScan(); onDismiss() },
        containerColor = mdBg,
        contentColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = mdMint) }
    ) {
        MultiHeaderPhase1Content(manager = manager, embedded = false,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            header = { Text("Recorders", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) })
    }
}

@Composable
internal fun MultiHeaderPhase1Content(
    manager: MultiHeaderPhase1Manager,
    embedded: Boolean,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {}
) {
    val ui by manager.ui.collectAsState()
    // Existing consent remains per recorder and is cleared with this presentation.
    var acceptedCodeFor by remember { mutableStateOf<String?>(null) }
    var discover by remember { mutableStateOf(false) }
    if (embedded) {
        DisposableEffect(manager) { onDispose { manager.stopScan() } }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(false to "Recorders", true to "Discover").forEach { (target, label) ->
                val active = discover == target
                Surface(modifier = Modifier.weight(1f).height(38.dp).clickable { discover = target },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) Color(0xFF0A2B30) else Color(0xFF081115),
                    border = BorderStroke(if (active) 1.5.dp else 1.dp,
                        if (active) mdMint else Color(0xFF1F343A))) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(label.uppercase(Locale.ROOT), color = if (active) Color.White else Color(0xFF91A2A6),
                            fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        header()
        val selectedCount = ui.selected.size
        val readyCount = ui.selected.count { id ->
            (ui.primaryAddress == id && ui.primaryReady) ||
                ui.secondaries.any { it.address == id && it.ready }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Selected" to selectedCount.toString(), "Ready" to readyCount.toString(),
                "Capacity" to MultiHeaderPhase1Manager.MAX_TOTAL.toString()).forEach { (label, value) ->
                Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF071216), border = BorderStroke(1.dp, Color(0xFF254048))) {
                    Column(Modifier.padding(10.dp)) {
                        Text(label, color = Color(0xFF91A2A6), fontSize = 10.sp)
                        Text(value, color = mdMint, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!discover) {
                OutlinedButton(onClick = { manager.selectPrimaryOnly() }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = mdMint)) { Text("Primary", fontSize = 11.sp) }
                OutlinedButton(onClick = { manager.selectAll() }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = mdMint)) { Text("Select all", fontSize = 11.sp) }
            }
            Button(onClick = { discover = true; manager.scan() }, enabled = !ui.scanning,
                modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = mdMint, contentColor = mdBg)) {
                Text(if (ui.scanning) "Scanning" else "Scan", fontSize = 11.sp)
            }
        }
        if (ui.message.isNotBlank() && ui.message != "Select READY recorders for the shared Record / Stop / Play / Pause buttons.") {
            Text(ui.message, fontSize = 10.sp, color = Color(0xFF91A2A6))
        }
            LazyColumn(
                modifier = if (embedded) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().heightIn(max = 340.dp),
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!discover) {
                ui.primaryAddress?.let { primary ->
                    item(key = "primary") {
                        Mdp1Card(
                            title = ui.primaryName, secondary = "Primary",
                            status = if (ui.primaryReady) "Ready" else "Connecting",
                            selected = primary in ui.selected,
                            selectedEnabled = true,
                            ready = ui.primaryReady,
                            onToggle = { manager.toggle(primary) }
                        )
                    }
                }
                val secondarySaved = ui.saved.filterNot { saved ->
                    saved.address.equals(ui.primaryAddress, ignoreCase = true)
                }.distinctBy { it.address.uppercase(Locale.ROOT) }
                items(secondarySaved, key = { "saved-${it.address}" }) { saved ->
                    val id = saved.address.uppercase(Locale.ROOT)
                    val session = ui.secondaries.firstOrNull { it.address == id }
                    Mdp1Card(
                        title = saved.name,
                        secondary = "Saved | ${saved.address}",
                        status = session?.status ?: "Saved / disconnected",
                        selected = id in ui.selected,
                        selectedEnabled = true,
                        ready = session?.ready == true,
                        onToggle = { manager.toggle(id) }
                    ) {
                        if (session == null) {
                            TextButton(onClick = { manager.connectSaved(saved) }) { Text("Connect") }
                        } else {
                            if (!session.ready && !session.canAccept &&
                                (session.status.contains("disconnected", ignoreCase = true) ||
                                 session.status.contains("error", ignoreCase = true) ||
                                 session.status.startsWith("BLE: idle"))) {
                                TextButton(onClick = { manager.reconnectSaved(id) }) {
                                    Text("Reconnect", color = mdMint)
                                }
                            }
                            PairingButtons(manager, session, acceptedCodeFor,
                                onConfirmCode = { acceptedCodeFor = it }, onDisconnect = { manager.disconnectSecondary(id) })
                        }
                    }
                }
                }
                val known = (ui.saved.map { it.address.uppercase(Locale.ROOT) } +
                    listOfNotNull(ui.primaryAddress)).toSet()
                val newDevices = ui.discovered.filterNot { it.address.uppercase(Locale.ROOT) in known }
                if (discover && newDevices.isNotEmpty()) {
                    item(key = "found") {
                        Text("Nearby (${newDevices.size})", fontSize = 11.sp,
                            color = mdMint, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                    items(newDevices, key = { "scan-${it.address}" }) { device ->
                        val id = device.address.uppercase(Locale.ROOT)
                        val session = ui.secondaries.firstOrNull { it.address == id }
                        Mdp1Card(
                            title = device.name ?: "ATOMOS recorder",
                            secondary = device.address,
                            status = session?.status ?: "Not paired",
                            selected = false, selectedEnabled = false,
                            ready = session?.ready == true,
                            onToggle = {}
                        ) {
                            if (session == null) {
                                TextButton(onClick = { manager.pairDiscovered(device) }) { Text("Pair") }
                            } else {
                                PairingButtons(manager, session, acceptedCodeFor,
                                    onConfirmCode = { acceptedCodeFor = it },
                                    onDisconnect = { manager.disconnectSecondary(id) })
                            }
                        }
                    }
                }
                if (discover && newDevices.isEmpty()) {
                    item { Text(if (ui.scanning) "Searching for recorders..." else "No nearby recorders. Tap Scan.", color = Color(0xFF91A2A6)) }
                }
                if (!discover && ui.primaryAddress == null && ui.saved.isEmpty()) {
                    item { Text("No saved recorders", color = Color(0xFF91A2A6)) }
                }
                if (!discover) item {
                    Text("Selected recorders: shared Remote controls only. Other tabs and NDI use the primary.",
                        fontSize = 10.sp, color = Color(0xFF91A2A6))
                }
            }
        }
}

@Composable
private fun Mdp1Card(
    title: String,
    secondary: String,
    status: String,
    selected: Boolean,
    selectedEnabled: Boolean,
    ready: Boolean,
    onToggle: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    Surface(
        color = Color(0xFF071216),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, if (ready) mdMint else Color(0xFF254048))
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = selected, onCheckedChange = { onToggle() }, enabled = selectedEnabled,
                    colors = CheckboxDefaults.colors(checkedColor = mdMint, checkmarkColor = mdBg))
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(secondary, fontSize = 9.sp, color = Color.LightGray)
                    Text(status, fontSize = 10.sp, color = if (ready) mdMint else Color(0xFFFFC476))
                }
                if (ready) Text("READY", fontSize = 10.sp, color = mdMint)
            }
            actions()
        }
    }
}

@Composable
private fun PairingButtons(
    manager: MultiHeaderPhase1Manager,
    session: Mdp1Recorder,
    acceptedCodeFor: String?,
    onConfirmCode: (String?) -> Unit,
    onDisconnect: () -> Unit
) {
    val code = session.pairingCode
    if (!code.isNullOrBlank() && !session.ready) {
        Text("9-DIGIT PAIRING CODE: $code", fontSize = 14.sp,
            fontWeight = FontWeight.Bold, color = mdMint)
        Text("Compare with recorder screen. Accept only if both codes match.",
            fontSize = 10.sp, color = Color.LightGray)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = acceptedCodeFor == session.address,
                onCheckedChange = { onConfirmCode(if (it) session.address else null) })
            Text("Codes match", fontSize = 11.sp)
        }
        Button(
            onClick = { manager.acceptPair(session.address); onConfirmCode(null) },
            enabled = session.canAccept && acceptedCodeFor == session.address
        ) { Text("Accept pairing") }
    }
    if (session.error != null) Text(session.error, color = Color(0xFFFF7777), fontSize = 10.sp)
    TextButton(onClick = onDisconnect) { Text("Disconnect") }
}
