package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.*
import com.example.ui.components.OptionCheckboxCard
import com.example.utils.VisualThemePalette

fun LazyListScope.adminSectionPaymentsAndWallets(
    activeSubTab: String,
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    if (activeSubTab != "PAYMENTS") return

    val settingsState = state.settingsState
    val providersList = state.activatedProviders
    val storesList = state.stores

    item {
        Spacer(modifier = Modifier.height(10.dp))
        Text("💳 نظام الدفع والتحقق والمحافظ الرقمية والمكالمات", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Text("إدارة خيارات الدفع، المحافظ الجوالية والمستندات، تخصيص شروط الحجز والعربون للمزودين والأقسام، والمحافظ الداخلية في الوقت الفعلي:", fontSize = 11.sp, color = themeColors.textSecondary)
        Spacer(modifier = Modifier.height(12.dp))
    }

    // 1. General Payment & Booking Rules Config Form (Checkbox Style)
    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("⚙️ إعدادات الدفع العامة ونظام العمولات (نمط المربعات ☑)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                OptionCheckboxCard(
                    title = "تفعيل نظام الدفع كاملاً بالمنصة",
                    subtitle = "تمكين أو إيقاف كافة خيارات ووظائف الدفع المالي في التطبيق",
                    isChecked = state.isPaymentEnabledInput,
                    onCheckedChange = { state.isPaymentEnabledInput = it },
                    themeColors = themeColors
                )

                if (!com.example.BuildConfig.IS_PAYMENT_ENABLED) {
                    Text(
                        text = "ℹ️ ملاحظة: الدفع الإلكتروني موقوف افتراضياً في هذه النسخة (متوافق مع باقة Spark المجانية دون حاجة لترقية Blaze). يمكن للإدارة تهيئة الإعدادات والربط لاحقاً، ولن يتفعّل الدفع الفعلي للمستخدمين إلا بعد ربط بوابة دفع خادمية وتفعيل IS_PAYMENT_ENABLED في بناء مستقبلي.",
                        fontSize = 11.sp,
                        color = Color(0xFFFBBF24)
                    )
                }

                OptionCheckboxCard(
                    title = "ربط الدفع باستمارة الحجز",
                    subtitle = "إلزام المستخدمين بالمرور بصفحة اختيار وسيلة الدفع عند الحجز",
                    isChecked = state.isBookingPaymentRequiredInput,
                    onCheckedChange = { state.isBookingPaymentRequiredInput = it },
                    themeColors = themeColors
                )

                OptionCheckboxCard(
                    title = "طلب دفع مقدم (عربون) عند الحجز",
                    subtitle = "اشتراط دفع جزء من مبلغ الخدمة مقدماً لتأكيد جدية الطلب",
                    isChecked = state.requireAdvancePaymentInput,
                    onCheckedChange = { state.requireAdvancePaymentInput = it },
                    themeColors = themeColors
                )

                if (state.requireAdvancePaymentInput) {
                    OutlinedTextField(
                        value = state.advancePaymentPercentInput,
                        onValueChange = { state.advancePaymentPercentInput = it },
                        label = { Text("نسبة الدفع المقدم (مثال: 0.30 لـ 30%)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.minAdvanceAmountInput,
                            onValueChange = { state.minAdvanceAmountInput = it },
                            label = { Text("الحد الأدنى للمقدم (ريال)", fontSize = 11.sp) },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.maxAdvanceAmountInput,
                            onValueChange = { state.maxAdvanceAmountInput = it },
                            label = { Text("الحد الأقصى للمقدم (ريال)", fontSize = 11.sp) },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                    }
                }

                OptionCheckboxCard(
                    title = "تفعيل اقتطاع العمولة من مقدم الخدمة",
                    subtitle = "احتساب نسبة عمولة المنصة تلقائياً على كل حجز مكتمل",
                    isChecked = state.isCommissionEnabledInput,
                    onCheckedChange = { state.isCommissionEnabledInput = it },
                    themeColors = themeColors
                )

                if (state.isCommissionEnabledInput) {
                    OutlinedTextField(
                        value = state.paymentCommissionRateInput,
                        onValueChange = { state.paymentCommissionRateInput = it },
                        label = { Text("نسبة عمولة المنصة (مثال: 0.10 لـ 10%)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )
                }

                OptionCheckboxCard(
                    title = "إظهار تبويب المحفظة والدفع بداخل الملفات الشخصية",
                    subtitle = "تمكين قسم المحفظة الرقمية بصفحات المحلات والفنيين والمطاعم والمستخدمين",
                    isChecked = state.showWalletInProfileInput,
                    onCheckedChange = { state.showWalletInProfileInput = it },
                    themeColors = themeColors
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 4.dp))

                Text("🔗 ربط الحجز الفوري والدفع المتقدم وحالات العربون الخاص", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                OutlinedTextField(
                    value = state.linkedCategoriesForInstantBookingInput,
                    onValueChange = { state.linkedCategoriesForInstantBookingInput = it },
                    label = { Text("معرفات الأقسام المربوطة بالحجز الفوري (مفصولة بفارزة)", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = state.linkedProvidersForDepositInput,
                    onValueChange = { state.linkedProvidersForDepositInput = it },
                    label = { Text("معرفات/أرقام الفنيين والمحلات المشترط عليهم دفع عربون فقط", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = state.exemptUsersFromDepositInput,
                    onValueChange = { state.exemptUsersFromDepositInput = it },
                    label = { Text("أرقام هواتف المستخدمين المعفيين من العربون (الحجز المباشر بدون عربون)", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 4.dp))

                Text("📞 نظام المكالمات الصوتية المباشرة داخل التطبيق", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                OptionCheckboxCard(
                    title = "تفعيل نظام المكالمات الصوتية داخل التطبيق",
                    subtitle = "السماح بإجراء مكالمات صوتية مباشرة عبر Agora عند ربط الحزمة والمفتاح لاحقاً",
                    isChecked = state.voiceCallsEnabledInput && !state.disableVoiceCallsInput,
                    onCheckedChange = { enabled ->
                        state.voiceCallsEnabledInput = enabled
                        state.disableVoiceCallsInput = !enabled
                    },
                    themeColors = themeColors
                )

                if (!com.example.utils.AgoraVoiceManager.isEngineLinked()) {
                    Text(
                        text = "ℹ️ ملاحظة: زر المكالمات الصوتية مخفي حالياً عن المستخدمين للحفاظ على حجم التطبيق الخفيف، ولن يظهر إلا بعد ربط مكتبة Agora ومفتاح AGORA_APP_ID وتفعيله من الإدارة.",
                        fontSize = 11.sp,
                        color = Color(0xFFFBBF24)
                    )
                }

                if (state.voiceCallsEnabledInput) {
                    OutlinedTextField(
                        value = state.voiceCallsAllowedCategoriesInput,
                        onValueChange = { state.voiceCallsAllowedCategoriesInput = it },
                        label = { Text("الأقسام المصرح لها بالمكالمات (فارغ = للجميع)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = state.voiceCallsAllowedProvidersInput,
                        onValueChange = { state.voiceCallsAllowedProvidersInput = it },
                        label = { Text("أرقام هواتف الفنيين والمحلات المصرح لهم بالمكالمات", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )

                    Text(
                        text = "☑️ حدد الصح أمام اسم الفني أو المحل لمنحه صلاحية إجراء واستقبال المكالمات:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )

                    val allowedList = remember(state.voiceCallsAllowedProvidersInput) {
                        state.voiceCallsAllowedProvidersInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    }
                    val allowedSet = remember(allowedList) { allowedList.toSet() }
                    var callPermSearch by remember { mutableStateOf("") }

                    OutlinedTextField(
                        value = callPermSearch,
                        onValueChange = { callPermSearch = it },
                        label = { Text("بحث بالاسم أو الهاتف في القائمة...", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    val filteredCallProviders = remember(providersList, callPermSearch) {
                        val q = callPermSearch.trim().lowercase()
                        providersList.asSequence()
                            .filter { !it.isDeleted && (q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) || it.area.lowercase().contains(q)) }
                            .take(40)
                            .toList()
                    }
                    val filteredCallStores = remember(storesList, callPermSearch) {
                        val q = callPermSearch.trim().lowercase()
                        storesList.asSequence()
                            .filter { !it.isDeleted && (q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) || it.localNeighborhood.lowercase().contains(q)) }
                            .take(40)
                            .toList()
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState())
                            .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (filteredCallProviders.isEmpty() && filteredCallStores.isEmpty()) {
                            Text("لا يوجد مقدمو خدمات أو محلات مطابقة حالياً", fontSize = 10.sp, color = Color.Gray)
                        } else {
                            filteredCallProviders.forEach { p ->
                                val identifier = if (p.phone.isNotEmpty()) p.phone else p.id
                                val isChecked = allowedSet.contains(identifier) || allowedSet.contains(p.id) || allowedSet.contains(p.phone)
                                val toggleProv: (Boolean) -> Unit = { checked ->
                                    val current = allowedList.toMutableList()
                                    if (!checked) {
                                        current.remove(p.phone)
                                        current.remove(p.id)
                                    } else {
                                        if (p.phone.isNotEmpty()) current.add(p.phone) else current.add(p.id)
                                    }
                                    state.voiceCallsAllowedProvidersInput = current.distinct().joinToString(",")
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { toggleProv(!isChecked) }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = toggleProv,
                                        colors = CheckboxDefaults.colors(checkedColor = themeColors.accent)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("🛠️ ${p.name} (${p.phone.ifEmpty { "بدون هاتف" }}) - ${p.area}", fontSize = 10.sp, color = Color.White)
                                }
                            }

                            filteredCallStores.forEach { s ->
                                val identifier = if (s.phone.isNotEmpty()) s.phone else s.id
                                val isChecked = allowedSet.contains(identifier) || allowedSet.contains(s.id) || allowedSet.contains(s.phone)
                                val toggleStore: (Boolean) -> Unit = { checked ->
                                    val current = allowedList.toMutableList()
                                    if (!checked) {
                                        current.remove(s.phone)
                                        current.remove(s.id)
                                    } else {
                                        if (s.phone.isNotEmpty()) current.add(s.phone) else current.add(s.id)
                                    }
                                    state.voiceCallsAllowedProvidersInput = current.distinct().joinToString(",")
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { toggleStore(!isChecked) }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = toggleStore,
                                        colors = CheckboxDefaults.colors(checkedColor = themeColors.accent)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("🏪 ${s.name} (${s.phone.ifEmpty { "بدون هاتف" }}) - ${s.localNeighborhood}", fontSize = 10.sp, color = Color.White)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.voiceCallsAllowedUsersInput,
                        onValueChange = { state.voiceCallsAllowedUsersInput = it },
                        label = { Text("أرقام هواتف المستخدمين المصرح لهم بالمكالمات الصوتية", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("🎙️ إعدادات المكالمات الصوتية والمظهر المتقدمة", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                    OptionCheckboxCard(
                        title = "إخفاء المكالمات الصوتية داخل التطبيق بالكامل",
                        subtitle = "عند التفعيل، سيتم إخفاء زر المكالمة الصوتية من بطاقة المزود ومن شاشات المحادثات",
                        isChecked = state.disableVoiceCallsInput,
                        onCheckedChange = { state.disableVoiceCallsInput = it },
                        themeColors = themeColors
                    )

                    OptionCheckboxCard(
                        title = "إخفاء الشريط العلوي بالكامل (الهيدر)",
                        subtitle = "عند التفعيل، سيتم إخفاء شريط العنوان العلوي الذي يحتوي على اسم التطبيق وأيقونة اللغة بالكامل",
                        isChecked = state.hideTopHeaderBarInput,
                        onCheckedChange = { state.hideTopHeaderBarInput = it },
                        themeColors = themeColors
                    )

                    OutlinedTextField(
                        value = state.customAppNameInput,
                        onValueChange = { state.customAppNameInput = it },
                        label = { Text("تخصيص اسم التطبيق (اتركه فارغاً للاسم الافتراضي)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        val isVoiceActive = state.voiceCallsEnabledInput && !state.disableVoiceCallsInput
                        val updatedSettings = settingsState.copy(
                            isPaymentEnabled = state.isPaymentEnabledInput,
                            isBookingPaymentRequired = state.isBookingPaymentRequiredInput,
                            requireAdvancePayment = state.requireAdvancePaymentInput,
                            advancePaymentPercent = state.advancePaymentPercentInput.toFloatOrNull() ?: 0.30f,
                            minAdvanceAmount = state.minAdvanceAmountInput.toDoubleOrNull() ?: 500.0,
                            maxAdvanceAmount = state.maxAdvanceAmountInput.toDoubleOrNull() ?: 50000.0,
                            isCommissionEnabled = state.isCommissionEnabledInput,
                            paymentCommissionRate = state.paymentCommissionRateInput.toFloatOrNull() ?: 0.10f,
                            showWalletInProfile = state.showWalletInProfileInput,
                            linkedCategoriesForInstantBooking = state.linkedCategoriesForInstantBookingInput,
                            linkedProvidersForDeposit = state.linkedProvidersForDepositInput,
                            exemptUsersFromDeposit = state.exemptUsersFromDepositInput,
                            voiceCallsEnabled = isVoiceActive,
                            showVoiceCallButton = isVoiceActive,
                            voiceCallsAllowedCategories = state.voiceCallsAllowedCategoriesInput,
                            voiceCallsAllowedProviders = state.voiceCallsAllowedProvidersInput,
                            voiceCallsAllowedUsers = state.voiceCallsAllowedUsersInput,
                            disableVoiceCalls = !isVoiceActive,
                            hideTopHeaderBar = state.hideTopHeaderBarInput,
                            customAppName = state.customAppNameInput
                        )
                        viewModel.saveCustomSettingsState(updatedSettings)
                        runCatching {
                            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                .collection("settings").document("voice_calls")
                                .set(
                                    mapOf(
                                        "voiceCallsEnabled" to updatedSettings.voiceCallsEnabled,
                                        "disableVoiceCalls" to updatedSettings.disableVoiceCalls,
                                        "showVoiceCallButton" to updatedSettings.showVoiceCallButton,
                                        "updatedAt" to System.currentTimeMillis()
                                    ),
                                    com.google.firebase.firestore.SetOptions.merge()
                                )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                ) {
                    Text("💾 حفظ ومزامنة كافة الإعدادات فورياً في Firestore", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }

    adminPaymentsWalletsListSection(
        state = state,
        viewModel = viewModel,
        themeColors = themeColors
    )

    adminPaymentsTransactionsSection(
        state = state,
        themeColors = themeColors
    )
}
