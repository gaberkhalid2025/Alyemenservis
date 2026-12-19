package com.example.ui.screens.bookings

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.NetworkUtils
import com.example.ui.screens.dashboard.components.UnifiedEmptyState
import androidx.compose.ui.unit.sp
import com.example.data.models.InstantRequestEntity
import com.example.data.models.RequestOfferEntity
import com.example.ui.MainViewModel
import com.example.ui.components.InteractiveMapLocationPickerDialog
import com.example.utils.LandmarkAddress
import com.example.utils.OfflineYemenGazetteer
import com.example.utils.VisualThemePalette

@Composable
fun InstantRequestList(
    requests: List<InstantRequestEntity>,
    offers: List<RequestOfferEntity>,
    currentUserId: String,
    themeColors: VisualThemePalette,
    isLoading: Boolean = false,
    onCreateRequestClick: (() -> Unit)? = null,
    onRetryClick: (() -> Unit)? = null,
    onViewOffers: (InstantRequestEntity) -> Unit,
    onSubmitOffer: (InstantRequestEntity) -> Unit
) {
    val context = LocalContext.current
    val isOnline = remember(requests) { NetworkUtils.isNetworkAvailable(context) }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = themeColors.accent)
                Text(
                    text = tr("جاري تحميل الطلبات الفورية... ⏳", "Loading instant requests... ⏳"),
                    fontSize = 13.sp,
                    color = themeColors.textSecondary
                )
            }
        }
    } else if (!isOnline && requests.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            UnifiedEmptyState(
                title = tr("لا يوجد اتصال بالإنترنت", "No Internet Connection"),
                description = tr(
                    "تعذر تحميل الطلبات لعدم توفر اتصال بالشبكة. يرجى التحقق من الاتصال والمحاولة مرة أخرى.",
                    "Could not load requests without a network connection. Check your connection and try again."
                ),
                iconText = "📡",
                actionLabel = tr("إعادة المحاولة 🔄", "Retry 🔄"),
                onActionClick = onRetryClick,
                themeColors = themeColors
            )
        }
    } else if (requests.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            UnifiedEmptyState(
                title = tr("لا توجد طلبات فورية حالياً", "No Instant Requests Yet"),
                description = tr(
                    "يمكنك تقديم طلب جديد وتلقي عروض أسعار تنافسية من الفنيين والمزودين خلال ساعتين.",
                    "Post a new request to receive competitive quotes from providers within 2 hours."
                ),
                iconText = "⚡",
                actionLabel = tr("اطلب خدمتك الآن ⚡", "Request a Service Now ⚡"),
                onActionClick = onCreateRequestClick,
                themeColors = themeColors
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(requests, key = { it.id }) { req ->
                val reqOffers = offers.filter { it.requestId == req.id }
                InstantRequestCard(
                    req = req,
                    offersCount = reqOffers.size,
                    currentUserId = currentUserId,
                    themeColors = themeColors,
                    onViewOffers = { onViewOffers(req) },
                    onSubmitOffer = { onSubmitOffer(req) }
                )
            }
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun InstantRequestCard(
    req: InstantRequestEntity,
    offersCount: Int,
    currentUserId: String,
    themeColors: VisualThemePalette,
    onViewOffers: () -> Unit,
    onSubmitOffer: () -> Unit
) {
    val isEn = isEnglish()
    val statusDisplay = when (req.status.uppercase()) {
        "WAITING_FOR_OFFERS" -> trText("بانتظار العروض", "Waiting for Offers", isEn)
        "REVIEWING_OFFERS" -> trText("مراجعة العروض", "Reviewing Offers", isEn)
        "OFFER_ACCEPTED", "ACCEPTED" -> trText("تم قبول عرض", "Offer Accepted", isEn)
        "IN_PROGRESS" -> trText("قيد التنفيذ", "In Progress", isEn)
        "COMPLETED" -> trText("مكتمل", "Completed", isEn)
        "CANCELLED", "CANCELED" -> trText("ملغي", "Cancelled", isEn)
        "EXPIRED" -> trText("منتهي", "Expired", isEn)
        else -> req.status
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        border = BorderStroke(1.dp, Color.DarkGray)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(req.serviceTitle, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                Text(statusDisplay, color = themeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Text(req.description, color = Color.LightGray, fontSize = 12.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("المدينة: ${localizeCityName(req.userCity, isEn)}", "City: ${localizeCityName(req.userCity, isEn)}"), color = Color.Gray, fontSize = 11.sp)
                Text(tr("العروض: $offersCount", "Offers: $offersCount"), color = Color(0xFFF59E0B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (req.userId == currentUserId) {
                    Button(
                        onClick = onViewOffers,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                    ) {
                        Text(tr("مراجعة العروض", "Review Offers"), color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (req.status == "WAITING_FOR_OFFERS" || req.status == "REVIEWING_OFFERS") {
                    Button(
                        onClick = onSubmitOffer,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                    ) {
                        Text(tr("تقديم عرض سعر", "Submit Quote"), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CreateInstantRequestDialog(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val userLat by viewModel.userLatitude.collectAsStateWithLifecycle()
    val userLng by viewModel.userLongitude.collectAsStateWithLifecycle()
    val isRealLoc by viewModel.isUserLocationReal.collectAsStateWithLifecycle()
    val hasGps = isRealLoc && LandmarkAddress.isValid(userLat, userLng)

    val isEn = isEnglish()
    val sectionOptions = remember(isEn) {
        listOf(
            Triple("SERVICES", "الخدمات والفنيين والصيانة", trText("🔧 الخدمات والفنيين والصيانة", "🔧 Services & Technicians", isEn)),
            Triple("STORES", "المتاجر والسلع والمحلات", trText("🏬 المتاجر والسلع والمحلات", "🏬 Stores & Products", isEn)),
            Triple("RESTAURANTS", "المطاعم والكافيهات والوجبات", trText("🍽️ المطاعم والكافيهات والوجبات", "🍽️ Restaurants & Cafes", isEn)),
            Triple("MEDICAL", "المراكز الطبية والصيدليات", trText("🏥 المراكز الطبية والصيدليات", "🏥 Medical Centers & Pharmacies", isEn)),
            Triple("PROPERTIES", "العقارات والشقق والأراضي", trText("🏢 العقارات والشقق والأراضي", "🏢 Real Estate & Apartments", isEn))
        )
    }

    var selectedSection by rememberSaveable { mutableStateOf("SERVICES") }
    var sectionDropdownExpanded by remember { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("صنعاء") }
    var neighborhood by rememberSaveable { mutableStateOf("") }
    var phoneInput by rememberSaveable(currentUserPhone) { mutableStateOf(currentUserPhone) }
    var pickedLat by rememberSaveable { mutableDoubleStateOf(0.0) }
    var pickedLng by rememberSaveable { mutableDoubleStateOf(0.0) }
    var showMapPicker by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val selectedSectionEntry = sectionOptions.find { it.first == selectedSection }
    val selectedSectionLabel = selectedSectionEntry?.third ?: tr("🔧 الخدمات والفنيين", "🔧 Services & Technicians")
    val selectedSectionCanonical = selectedSectionEntry?.second ?: "الخدمات والفنيين والصيانة"
    val hasPickedCoords = LandmarkAddress.isValid(pickedLat, pickedLng)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("طلب خدمة أو سلعة فورية", "Request Instant Service or Item"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedSectionLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(tr("القسم المختص", "Section")) },
                        trailingIcon = {
                            IconButton(onClick = { sectionDropdownExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = tr("اختيار القسم", "Select section"), tint = Color.White)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = LocalTextStyle.current.copy(color = Color.White)
                    )
                    DropdownMenu(
                        expanded = sectionDropdownExpanded,
                        onDismissRequest = { sectionDropdownExpanded = false }
                    ) {
                        sectionOptions.forEach { (code, _, label) ->
                            DropdownMenuItem(
                                text = { Text(label, fontWeight = FontWeight.Medium) },
                                onClick = {
                                    selectedSection = code
                                    sectionDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(tr("عنوان الطلب / السلعة / الخدمة *", "Request / Item / Service Title *")) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text(tr("التفاصيل والمواصفات المطلوبة", "Details & Specifications")) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text(tr("المدينة / المحافظة *", "City / Governorate *")) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedTextField(
                    value = neighborhood,
                    onValueChange = { neighborhood = it },
                    label = { Text(tr("الحي / المعلم / عنوان التوصيل", "Neighborhood / Landmark / Address")) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text(tr("رقم الهاتف للتواصل *", "Contact Phone Number *")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedButton(
                    onClick = { showMapPicker = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF10B981))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasPickedCoords) {
                            tr(
                                "تم تحديد الموقع: ${OfflineYemenGazetteer.formatCoordinates(pickedLat, pickedLng)}",
                                "Location set: ${OfflineYemenGazetteer.formatCoordinates(pickedLat, pickedLng)}"
                            )
                        } else {
                            tr("📍 تحديد الموقع على خريطة التطبيق", "📍 Pick Location on Map")
                        },
                        color = Color(0xFF10B981),
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank() || city.isBlank()) {
                        Toast.makeText(context, trText("الرجاء تعبئة العنوان والمدينة", "Please fill in the title and city", isEn), Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val cleanPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(phoneInput).trim()
                    if (cleanPhone.length < 9) {
                        Toast.makeText(context, trText("يرجى إدخال رقم هاتف صحيح للتواصل", "Please enter a valid contact phone number", isEn), Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val finalLat = when {
                        hasPickedCoords -> pickedLat
                        hasGps -> userLat
                        else -> 0.0
                    }
                    val finalLng = when {
                        hasPickedCoords -> pickedLng
                        hasGps -> userLng
                        else -> 0.0
                    }
                    isSubmitting = true
                    viewModel.createInstantRequest(
                        userId = viewModel.currentUserId.value.ifBlank { "user_$cleanPhone" },
                        userName = viewModel.currentUserName.value.ifBlank { "عميل ($cleanPhone)" },
                        userPhone = cleanPhone,
                        userCity = city.trim(),
                        userNeighborhood = neighborhood.ifBlank { city.trim() },
                        categoryId = selectedSection,
                        categoryName = selectedSectionCanonical,
                        serviceTitle = title.trim(),
                        description = details.trim(),
                        images = emptyList(),
                        urgencyTime = "فوراً (خلال 30 دقيقة)",
                        latitude = finalLat,
                        longitude = finalLng,
                        sectionType = selectedSection
                    ) { success, reqCode, _ ->
                        isSubmitting = false
                        if (success) {
                            Toast.makeText(
                                context,
                                trText("✅ تم إرسال طلبك ($reqCode) وإشعار المختصين بنجاح", "✅ Request ($reqCode) sent and providers notified", isEn),
                                Toast.LENGTH_SHORT
                            ).show()
                            onDismiss()
                        } else {
                            Toast.makeText(
                                context,
                                trText("❌ تعذر إرسال الطلب، يرجى التأكد من اتصال الإنترنت والمحاولة ثانية", "❌ Could not send request. Check your connection and try again", isEn),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                enabled = !isSubmitting && title.isNotBlank() && city.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                if (isSubmitting) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp))
                else Text(tr("نشر الطلب 🚀", "Post Request 🚀"), color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("إلغاء", "Cancel"), color = Color.Gray) }
        },
        containerColor = Color(0xFF1E293B)
    )

    if (showMapPicker) {
        InteractiveMapLocationPickerDialog(
            initialLat = if (hasPickedCoords) pickedLat else if (hasGps) userLat else 15.3694,
            initialLng = if (hasPickedCoords) pickedLng else if (hasGps) userLng else 44.1910,
            hasGps = hasGps,
            gpsLat = userLat,
            gpsLng = userLng,
            title = tr("📍 تحديد موقع الطلب على الخريطة", "📍 Pick Request Location on Map"),
            onDismiss = { showMapPicker = false },
            onLocationPicked = { res ->
                pickedLat = res.latitude
                pickedLng = res.longitude
                if (res.formattedAddress.isNotBlank()) {
                    neighborhood = res.formattedAddress
                }
                showMapPicker = false
            }
        )
    }
}

@Composable
fun SubmitOfferDialog(
    request: InstantRequestEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    var price by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val isEn = isEnglish()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("تقديم عرض سعر", "Submit Quote"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tr("الطلب: ${request.serviceTitle}", "Request: ${request.serviceTitle}"), color = Color.LightGray, fontSize = 12.sp)
                OutlinedTextField(
                    value = price,
                    onValueChange = { input -> if (input.all { it.isDigit() || it == '.' }) price = input },
                    label = { Text(tr("السعر المقترح (ريال) *", "Proposed Price (YER) *")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text(tr("وقت الوصول / التوصيل المتوقع (دقائق)", "Estimated Arrival / Delivery (minutes)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(tr("ملاحظات إضافية للعميل", "Additional Notes for Customer")) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val priceVal = price.toDoubleOrNull()
                    if (priceVal == null || priceVal <= 0.0) {
                        Toast.makeText(context, trText("الرجاء إدخال سعر صحيح أكبر من صفر", "Please enter a valid price greater than zero", isEn), Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val arrivalText = time.trim().let { raw ->
                        when {
                            raw.isBlank() -> "خلال 30 دقيقة"
                            raw.contains("دقيق") || raw.contains("ساع") || raw.contains("min", true) || raw.contains("hr", true) -> raw
                            else -> "$raw دقيقة"
                        }
                    }
                    isSubmitting = true
                    viewModel.submitOfferForRequest(
                        requestId = request.id,
                        requestCode = request.requestCode,
                        technicianId = viewModel.currentUserId.value,
                        technicianName = viewModel.currentUserName.value,
                        technicianPhone = viewModel.currentUserPhone.value,
                        technicianAvatar = "",
                        technicianRating = 5.0f,
                        price = priceVal,
                        estimatedArrivalTime = arrivalText,
                        estimatedDuration = "ساعتان",
                        notes = notes.trim(),
                        onResult = { ok, msg ->
                            isSubmitting = false
                            if (ok) {
                                Toast.makeText(context, trText("✅ تم تقديم عرضك بنجاح للعميل", "✅ Quote submitted to the customer", isEn), Toast.LENGTH_SHORT).show()
                                onDismiss()
                            } else {
                                Toast.makeText(context, "❌ ${msg.ifBlank { trText("تعذر تقديم العرض", "Could not submit quote", isEn) }}", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                },
                enabled = !isSubmitting && price.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                if (isSubmitting) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp))
                else Text(tr("إرسال العرض 📤", "Send Quote 📤"), color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("إلغاء", "Cancel"), color = Color.Gray) }
        },
        containerColor = Color(0xFF1E293B)
    )
}
