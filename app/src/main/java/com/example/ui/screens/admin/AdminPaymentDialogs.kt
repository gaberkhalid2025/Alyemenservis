package com.example.ui.screens.admin

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.GatewayConfig
import com.example.utils.PaymentGatewayIntegration
import com.example.utils.SecurityCryptoUtils

@Composable
internal fun AdminPaymentOverrideDialog(
    context: Context,
    overrideTargetId: String,
    overrideAmount: String,
    onTargetIdChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onAdminOverride: ((String, Double) -> Unit)?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل رصيد أو تجاوز دفع إداري") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = overrideTargetId,
                    onValueChange = onTargetIdChange,
                    label = { Text("معرف المستخدم / المحفظة") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = overrideAmount,
                    onValueChange = onAmountChange,
                    label = { Text("المبلغ (ريال يمني)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTarget = overrideTargetId.trim()
                    val amt = overrideAmount.trim().toDoubleOrNull()
                    if (cleanTarget.isBlank() || amt == null || !amt.isFinite() || amt == 0.0) {
                        Toast.makeText(context, "يرجى إدخال معرف المحفظة ومبلغ صالح غير صفري", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onAdminOverride?.invoke(cleanTarget, amt)
                    Toast.makeText(context, "تم تسجيل التعديل الإداري بنجاح: $amt ر.ي", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            ) {
                Text("تنفيذ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
internal fun AdminEditGatewayDialog(
    context: Context,
    gateway: GatewayConfig,
    editApiKey: String,
    editMerchantId: String,
    editSecret: String,
    editEndpoint: String,
    onApiKeyChange: (String) -> Unit,
    onMerchantIdChange: (String) -> Unit,
    onSecretChange: (String) -> Unit,
    onEndpointChange: (String) -> Unit,
    onSave: (GatewayConfig) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل إعدادات بوابة ${gateway.name}") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = editApiKey,
                    onValueChange = onApiKeyChange,
                    label = { Text("مفتاح واجهة التطبيق (API Key)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = editMerchantId,
                    onValueChange = onMerchantIdChange,
                    label = { Text("معرف التاجر (Merchant ID)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = editSecret,
                    onValueChange = onSecretChange,
                    label = { Text("السر الخاص (Secret Key)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = editEndpoint,
                    onValueChange = onEndpointChange,
                    label = { Text("عنوان بوابة الدفع (Endpoint URL)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text(
                    "🔒 ملاحظة أمنية: يتم تشفير وحفظ المفاتيح السرية محلياً وسحابياً بأعلى معايير الحماية (AES-GCM KeyStore).",
                    fontSize = 9.5.sp,
                    color = MaterialTheme.colorScheme.primary,
                    lineHeight = 13.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated = gateway.copy(
                        apiKey = editApiKey,
                        merchantId = editMerchantId,
                        secret = editSecret,
                        endpoint = editEndpoint
                    )
                    onSave(updated)
                    Toast.makeText(context, "تم حفظ الإعدادات المشفرة لـ ${gateway.name} بنجاح ✓", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            ) {
                Text("حفظ مشفر")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun PaymentSectorToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
internal fun AdminLiveGatewaysCard(
    context: Context,
    cardBg: Color,
    textColor: Color,
    primaryColor: Color,
    canConfigGateways: Boolean,
    gatewaysList: List<GatewayConfig>,
    gatewayIntegration: PaymentGatewayIntegration,
    onGatewaysUpdated: (List<GatewayConfig>) -> Unit,
    onEditGateway: (GatewayConfig, String, String, String, String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "🔌 إدارة بوابات الدفع الإلكترونية (Live Gateways)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Spacer(modifier = Modifier.height(10.dp))

            gatewaysList.forEach { gateway ->
                val isGatewayActive = gateway.isEnabled && gateway.apiKey.isNotBlank()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(textColor.copy(alpha = 0.03f))
                        .border(0.5.dp, textColor.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(gateway.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textColor)
                        Text(gateway.description, fontSize = 10.5.sp, color = textColor.copy(alpha = 0.6f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (isGatewayActive) Color(0xFF10B981) else Color(0xFF94A3B8))
                            )
                            Text(
                                text = if (isGatewayActive) "نشط (ربط بوابة حقيقية) ✓" else "غير نشط (وضع محلي تجريبي)",
                                fontSize = 9.sp,
                                color = if (isGatewayActive) Color(0xFF10B981) else textColor.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (!canConfigGateways) {
                                    Toast.makeText(context, "ليس لديك صلاحية تعديل بوابات الدفع", Toast.LENGTH_SHORT).show()
                                    return@IconButton
                                }
                                val apiKey = if (SecurityCryptoUtils.isEncryptedPayload(gateway.apiKey)) SecurityCryptoUtils.decryptCrossDevice(gateway.apiKey) else gateway.apiKey
                                val merchantId = if (SecurityCryptoUtils.isEncryptedPayload(gateway.merchantId)) SecurityCryptoUtils.decryptCrossDevice(gateway.merchantId) else gateway.merchantId
                                val secret = if (SecurityCryptoUtils.isEncryptedPayload(gateway.secret)) SecurityCryptoUtils.decryptCrossDevice(gateway.secret) else gateway.secret
                                onEditGateway(gateway, apiKey, merchantId, secret, gateway.endpoint)
                            },
                            enabled = canConfigGateways,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = primaryColor, modifier = Modifier.size(20.dp))
                        }

                        Switch(
                            checked = gateway.isEnabled,
                            enabled = canConfigGateways,
                            onCheckedChange = { checked ->
                                if (!canConfigGateways) {
                                    Toast.makeText(context, "ليس لديك صلاحية تعديل بوابات الدفع", Toast.LENGTH_SHORT).show()
                                    return@Switch
                                }
                                val updated = gateway.copy(isEnabled = checked)
                                gatewayIntegration.saveGateway(context, updated)
                                onGatewaysUpdated(gatewayIntegration.getGateways(context))
                                Toast.makeText(context, "تم حفظ حالة ${gateway.name}", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }
}
