package com.atomosremote.nativeapp.ui.settings

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsB48185PowerRow(
    control: SettingsB48185PowerGateway.Control,
    title: String,
    rowContent: @Composable (() -> Unit) -> Unit
) {
    var opened by remember(control) {
        mutableStateOf(false)
    }

    rowContent { opened = true }

    if (opened) {
        LaunchedEffect(control) {
            val request =
                SettingsB48185PowerGateway.prepareGet(control)

            Log.i(
                "AtomRemoteB48185",
                "POWER_GET_PREPARED " +
                request.symbolicCommand +
                " transmitted=false " +
                request.reason
            )
        }

        ModalBottomSheet(
            onDismissRequest = { opened = false },
            containerColor = Color(0xFF071311),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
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
                        text = title,
                        fontSize = 20.sp,
                        modifier = Modifier.weight(1f)
                    )

                    TextButton(
                        enabled = false,
                        onClick = {}
                    ) {
                        Text("Refresh")
                    }
                }

                Text(
                    text = "Not reported",
                    color = Color(0xFF90A4AE)
                )

                control.options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {
                        Text(
                            text = option,
                            color = Color(0xFF78909C)
                        )

                        Spacer(Modifier.weight(1f))

                        RadioButton(
                            selected = false,
                            enabled = false,
                            onClick = null
                        )
                    }

                    Divider(
                        color = Color(0xFF233436)
                    )
                }

                Text(
                    text = "Recorder mapping pending",
                    color = Color(0xFF90A4AE),
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
