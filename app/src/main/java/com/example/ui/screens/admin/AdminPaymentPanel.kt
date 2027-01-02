@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.*

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.PaymentAdminSettingsEntity
import com.example.ui.MainViewModel
import com.example.utils.PermissionGuard
import com.example.utils.RoleManager
import com.example.utils.VisualThemePalette

/**
 * 💳 لوحة تحكم المدفوعات والاشتراكات وصلاحيات الأدمن (Admin Payment & Billing Panel)
 * تتيح التحكم بالنظام المالي، ربط أو إلغاء ربط القطاعات، وتعديل أرصدة المحافظ والمدفوعات
 */
@Composable
fun AdminPaymentPanel(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onToggleSystem: ((Boolean) -> Unit)? = null,
    onUnlinkAll: (() -> Unit)? = null,
    onAdminOverride: ((String, Double) -> Unit)? = null
) {
    val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
    val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
    if (!PermissionGuard.hasPermission(
            role = RoleManager.fromRoleString(adminRoleStr),
            permission = "ADMIN_PAYMENT_PANEL",
            supervisorGrantedPermissions = supervisorPermissions
        )
    ) {
        PermissionGuard.UnauthorizedView()
        return
    }

    val canConfigGateways = PermissionGuard.canPerformAction(adminRoleStr, "ADMPAY", "GATEWAYS_CONFIG", supervisorPermissions)
    val canAdminOverride = PermissionGuard.canPerformAction(adminRoleStr, "ADMPAY", "WALLET_FREEZE", supervisorPermissions) ||
        PermissionGuard.canPerformAction(adminRoleStr, "ADMPAY", "TOPUPS_APPROVE", supervisorPermissions)

    val context = LocalContext.current
    val primaryColor = themeColors.primary
    val cardBg = themeColors.surface
    val textColor = themeColors.textPrimary

    var systemEnabled by remember { mutableStateOf(true) }
    var linkBookings by remember { mutableStateOf(true) }
    var linkStores by remember { mutableStateOf(true) }
    var linkRestaurants by remember { mutableStateOf(true) }
    var linkMedical by remember { mutableStateOf(true) }
    var linkProperties by remember { mutableStateOf(true) }
    var linkJobs by remember { mutableStateOf(true) }

    var overrideTargetId by remember { mutableStateOf("") }
    var overrideAmount by remember { mutableStateOf("") }
    var showOverrideDialog by remember { mutableStateOf(false) }

    val gatewayIntegration = remember { com.example.utils.PaymentGatewayIntegration(context) }
    var gatewaysList by remember { mutableStateOf(gatewayIntegration.getGateways(context)) }
    var editingGateway by remember { mutableStateOf<com.example.utils.GatewayConfig?>(null) }
    var showEditGatewayDialog by remember { mutableStateOf(false) }

    var editApiKey by remember { mutableStateOf("") }
    var editMerchantId by remember { mutableStateOf("") }
    var editSecret by remember { mutableStateOf("") }
    var editEndpoint by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel?.db?.collection("settings")?.document("payment_config")?.get()
            ?.addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    systemEnabled = doc.getBoolean("systemEnabled") ?: true
                    linkBookings = doc.getBoolean("linkBookings") ?: true
                    linkStores = doc.getBoolean("linkStores") ?: true
                    linkRestaurants = doc.getBoolean("linkRestaurants") ?: true
                    linkMedical = doc.getBoolean("linkMedical") ?: true
                    linkProperties = doc.getBoolean("linkProperties") ?: true
                    linkJobs = doc.getBoolean("linkJobs") ?: true
                }
            }
    }

    fun savePaymentConfig(
        newSystemEnabled: Boolean = systemEnabled,
        newLinkBookings: Boolean = linkBookings,
        newLinkStores: Boolean = linkStores,
        newLinkRestaurants: Boolean = linkRestaurants,
        newLinkMedical: Boolean = linkMedical,
        newLinkProperties: Boolean = linkProperties,
        newLinkJobs: Boolean = linkJobs
    ) {
        val data = mapOf<String, Any>(
            "systemEnabled" to newSystemEnabled,
            "linkBookings" to newLinkBookings,
            "linkStores" to newLinkStores,
            "linkRestaurants" to newLinkRestaurants,
            "linkMedical" to newLinkMedical,
            "linkProperties" to newLinkProperties,
            "linkJobs" to newLinkJobs,
            "updatedAt" to System.currentTimeMillis()
        )
        viewModel.db.collection("settings").document("payment_config").set(data)
            .addOnFailureListener { err ->
                Toast.makeText(context, "فشل حفظ إعدادات الدفع: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF78350F).copy(alpha = 0.25f)),
            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "⚠️ ملاحظة: إعدادات تفعيل الدفع لكل قطاع تُحفظ حالياً كمسودة ولم تُربط بعد بشاشات الدفع الفعلية.",
                fontSize = 11.5.sp,
                color = Color(0xFFFCD34D),
                modifier = Modifier.padding(10.dp)
            )
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(primaryColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = primaryColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "لوحة تحكم المدفوعات والاشتراكات",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = "إدارة بوابات الدفع، ربط القطاعات، وتجاوزات الإدارة المالية",
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.7f)
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = textColor.copy(alpha = 0.1f)
                    )

                    // Master Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (systemEnabled) primaryColor.copy(alpha = 0.1f) else Color.Red.copy(alpha = 0.1f))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "تفعيل نظام الدفع الكلي",
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                fontSize = 15.sp
                            )
                            Text(
                                if (systemEnabled) "النظام المالي نشط ويعمل بجميع الخدمات" else "النظام المالي معطل مؤقتاً (وضع الدفع المباشر)",
                                fontSize = 12.sp,
                                color = textColor.copy(alpha = 0.7f)
                            )
                        }
                        Switch(
                            checked = systemEnabled,
                            enabled = canConfigGateways,
                            onCheckedChange = {
                                if (!canConfigGateways) {
                                    Toast.makeText(context, "ليس لديك صلاحية تعديل إعدادات الدفع", Toast.LENGTH_SHORT).show()
                                    return@Switch
                                }
                                systemEnabled = it
                                savePaymentConfig(newSystemEnabled = it)
                                onToggleSystem?.invoke(it)
                                Toast.makeText(
                                    context,
                                    if (it) "تم تفعيل نظام الدفع الكلي وحفظ الإعداد" else "تم تعطيل نظام الدفع الكلي وحفظ الإعداد",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                    if (!com.example.BuildConfig.IS_PAYMENT_ENABLED) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ℹ️ وضع الأمان لباقة Spark المجانية: الدفع الإلكتروني الفعلي موقوف في هذا البناء (IS_PAYMENT_ENABLED = false). أي ربط مستقبلي عبر خادم وسيط (مثل Appwrite) يتطلب تحديثاً جديداً قبل ظهوره للمستخدمين.",
                            fontSize = 11.sp,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "🔗 ربط منظومة الدفع بالقطاعات",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    PaymentSectorToggleRow(
                        title = "خدمات الحجوزات والفنيين",
                        subtitle = "حساب العربون والعمولات تلقائياً",
                        icon = Icons.Default.DateRange,
                        checked = linkBookings,
                        enabled = canConfigGateways,
                        onCheckedChange = {
                            linkBookings = it
                            savePaymentConfig(newLinkBookings = it)
                        }
                    )

                    PaymentSectorToggleRow(
                        title = "المتاجر والمنتجات",
                        subtitle = "الدفع عبر المحافظ الإلكترونية",
                        icon = Icons.Default.ShoppingCart,
                        checked = linkStores,
                        enabled = canConfigGateways,
                        onCheckedChange = {
                            linkStores = it
                            savePaymentConfig(newLinkStores = it)
                        }
                    )

                    PaymentSectorToggleRow(
                        title = "المطاعم والطلبات",
                        subtitle = "تسوية الفواتير والتوصيل",
                        icon = Icons.Default.ShoppingCart,
                        checked = linkRestaurants,
                        enabled = canConfigGateways,
                        onCheckedChange = {
                            linkRestaurants = it
                            savePaymentConfig(newLinkRestaurants = it)
                        }
                    )

                    PaymentSectorToggleRow(
                        title = "المراكز الطبية والعيادات",
                        subtitle = "رسوم المعاينة والاستشارات",
                        icon = Icons.Default.Info,
                        checked = linkMedical,
                        enabled = canConfigGateways,
                        onCheckedChange = {
                            linkMedical = it
                            savePaymentConfig(newLinkMedical = it)
                        }
                    )

                    PaymentSectorToggleRow(
                        title = "العقارات والإيجارات",
                        subtitle = "عربون حجز المعاينة أو الإيجار",
                        icon = Icons.Default.Home,
                        checked = linkProperties,
                        enabled = canConfigGateways,
                        onCheckedChange = {
                            linkProperties = it
                            savePaymentConfig(newLinkProperties = it)
                        }
                    )

                    PaymentSectorToggleRow(
                        title = "بوابة الوظائف",
                        subtitle = "رسوم التقديم أو توثيق الحسابات",
                        icon = Icons.Default.Person,
                        checked = linkJobs,
                        enabled = canConfigGateways,
                        onCheckedChange = {
                            linkJobs = it
                            savePaymentConfig(newLinkJobs = it)
                        }
                    )
                }
            }

            // Dynamic Gateways Management Card
            AdminLiveGatewaysCard(
                context = context,
                cardBg = cardBg,
                textColor = textColor,
                primaryColor = primaryColor,
                canConfigGateways = canConfigGateways,
                gatewaysList = gatewaysList,
                gatewayIntegration = gatewayIntegration,
                onGatewaysUpdated = { gatewaysList = it },
                onEditGateway = { gateway, apiKey, merchantId, secret, endpoint ->
                    editingGateway = gateway
                    editApiKey = apiKey
                    editMerchantId = merchantId
                    editSecret = secret
                    editEndpoint = endpoint
                    showEditGatewayDialog = true
                }
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "⚙️ إجراءات وتجاوزات الأدمن (Admin Overrides)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (!canAdminOverride) {
                                Toast.makeText(context, "ليس لديك صلاحية التجاوز المالي وتعديل المحافظ", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            showOverrideDialog = true
                        },
                        enabled = canAdminOverride,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تعديل رصيد محفظة / اعتماد دفع يدوي")
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            if (!canConfigGateways) {
                                Toast.makeText(context, "ليس لديك صلاحية إلغاء ربط القطاعات", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            linkBookings = false
                            linkStores = false
                            linkRestaurants = false
                            linkMedical = false
                            linkProperties = false
                            linkJobs = false
                            savePaymentConfig(
                                newLinkBookings = false,
                                newLinkStores = false,
                                newLinkRestaurants = false,
                                newLinkMedical = false,
                                newLinkProperties = false,
                                newLinkJobs = false
                            )
                            onUnlinkAll?.invoke()
                            Toast.makeText(context, "تم إلغاء الربط الشامل لكل القطاعات وحفظ الحالة", Toast.LENGTH_LONG).show()
                        },
                        enabled = canConfigGateways,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("إلغاء الربط الشامل لكل القطاعات")
                    }
                }
            }
    }

    if (showOverrideDialog) {
        AdminPaymentOverrideDialog(
            context = context,
            overrideTargetId = overrideTargetId,
            overrideAmount = overrideAmount,
            onTargetIdChange = { overrideTargetId = it },
            onAmountChange = { overrideAmount = it },
            onAdminOverride = onAdminOverride,
            onDismiss = { showOverrideDialog = false }
        )
    }

    if (showEditGatewayDialog) {
        editingGateway?.let { gateway ->
            AdminEditGatewayDialog(
                context = context,
                gateway = gateway,
                editApiKey = editApiKey,
                editMerchantId = editMerchantId,
                editSecret = editSecret,
                editEndpoint = editEndpoint,
                onApiKeyChange = { editApiKey = it },
                onMerchantIdChange = { editMerchantId = it },
                onSecretChange = { editSecret = it },
                onEndpointChange = { editEndpoint = it },
                onSave = { updated ->
                    gatewayIntegration.saveGateway(context, updated)
                    gatewaysList = gatewayIntegration.getGateways(context)
                },
                onDismiss = { showEditGatewayDialog = false }
            )
        }
    }
}
