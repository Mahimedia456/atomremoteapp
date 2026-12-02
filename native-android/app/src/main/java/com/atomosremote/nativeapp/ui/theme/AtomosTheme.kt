package com.atomosremote.nativeapp.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val AtomosCyan = Color(0xFF49D5E1)
val AtomosBg = Color(0xFF080B0D)
val AtomosSurface = Color(0xFF11171A)
val AtomosSurface2 = Color(0xFF182125)
val AtomosRed = Color(0xFFFF3B3B)

private val DarkScheme = darkColorScheme(
    primary = AtomosCyan,
    background = AtomosBg,
    surface = AtomosSurface,
    surfaceVariant = AtomosSurface2,
    error = AtomosRed,
    onPrimary = Color.Black,
    onBackground = Color(0xFFF4F8F8),
    onSurface = Color(0xFFF4F8F8)
)

@Composable
fun AtomosTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkScheme, typography = Typography(), content = content)
}


// B48.173 presentation only. All modal sheets share the proven Output palette.
// Legacy arguments are accepted to preserve call sites; presentation is unified.
@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedRecorderSheet(
    onDismissRequest: () -> Unit,
    containerColor: Color = Color(0xFF071216),
    contentColor: Color = Color.White,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    dragHandle: (@Composable () -> Unit)? = null,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Color(0xFF071216),
        contentColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFF91A2A6)) },
        content = content
    )
}
