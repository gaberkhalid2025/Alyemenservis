package com.example.ui.screens.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.map.utils.MapCustomLayerPrefs

/**
 * 🛠️ حوار إعداد خادم الخرائط الخاص (Protomaps / TileServer GL / XYZ).
 */
@Composable
fun CustomTileServerDialog(
    onSaved: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var customUrl by remember { mutableStateOf(MapCustomLayerPrefs.getCustomTileUrl(context)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        shape = RoundedCornerShape(20.dp),
        title = {
            Text("إعداد خادم خرائط خاص", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "للاستضافة الذاتية لخرائطك، أدخل رابط XYZ لخادم TileServer GL أو Protomaps الخاص بك.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = customUrl,
                    onValueChange = { customUrl = it; errorMsg = null },
                    label = { Text("رابط خادم Protomaps / TileServer GL", color = Color(0xFF94A3B8), fontSize = 12.sp) },
                    placeholder = { Text("https://example.com/tiles/{z}/{x}/{y}.png", color = Color(0xFF64748B), fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF10B981),
                        unfocusedBorderColor = Color(0xFF334155)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("custom_tile_url_input")
                )
                errorMsg?.let { err ->
                    Text(err, color = Color(0xFFFCA5A5), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedUrl = customUrl.trim()
                    if (trimmedUrl.isNotBlank() && MapCustomLayerPrefs.sanitizeTileTemplateUrl(trimmedUrl).isBlank()) {
                        errorMsg = "رابط الخادم المخصص يجب أن يبدأ بـ http:// أو https:// ويحتوي {z} و {x} و {y}"
                        return@Button
                    }
                    MapCustomLayerPrefs.setCustomTileUrl(context, trimmedUrl)
                    onSaved()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_custom_tile_server_btn")
            ) {
                Text("حفظ وتطبيق", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, Color(0xFF475569)),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("إلغاء", color = Color(0xFFCBD5E1))
            }
        }
    )
}
