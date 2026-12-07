package com.duang777.phantomloc.ui.home

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.duang777.phantomloc.geo.CoordSystem
import com.duang777.phantomloc.geo.Wgs84
import com.duang777.phantomloc.geo.parseCoordinate
import com.duang777.phantomloc.ui.components.ConnectedChoice
import com.duang777.phantomloc.ui.components.TonalButton
import com.duang777.phantomloc.ui.theme.NumberStyles

@Composable
fun CoordinateDialog(onDismiss: () -> Unit, onConfirm: (Wgs84) -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var system by remember { mutableStateOf(CoordSystem.GCJ02) }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("输入坐标") },
        text = {
            Column {
                Text(
                    "粘贴「纬度,经度」。高德、腾讯地图拾取的是 GCJ-02，GPS 设备给的是 WGS-84。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                ConnectedChoice(
                    options = CoordSystem.entries.map { it to it.label },
                    selected = system,
                    onSelect = { system = it; error = false },
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = false },
                    singleLine = true,
                    isError = error,
                    placeholder = { Text("39.9087,116.3975") },
                    supportingText = { if (error) Text("格式不对，或超出范围") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    textStyle = NumberStyles.Coordinate,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                TonalButton("粘贴剪贴板", onClick = { text = readClipboard(context); error = false }, icon = Icons.Rounded.ContentPaste)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = parseCoordinate(text, system)
                if (parsed == null) error = true else onConfirm(parsed)
            }) { Text("定位到这里") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun readClipboard(context: Context): String {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
}
