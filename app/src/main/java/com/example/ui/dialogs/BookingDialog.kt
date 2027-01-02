package com.example.ui.dialogs

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.ProviderEntity
import com.example.ui.MainViewModel
import com.example.ui.components.InteractiveMapLocationPickerDialog
import com.example.ui.components.ManualCoordinateDialog
import com.example.ui.components.buildFormattedLocationAddress
import com.example.ui.screens.map.LandmarkAddressScreen
import com.example.ui.theme.OnColorDark
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusAccentCyanBright
import com.example.ui.theme.StatusChipDarkContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusNeutralDark
import com.example.ui.theme.StatusSelectedGreenContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBright
import com.example.VoiceManager
import com.example.utils.LandmarkAddress
import com.example.utils.OfflineYemenGazetteer
import com.example.utils.VisualThemePalette

@Composable
fun BookingDialog(
    provider: ProviderEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val currentUserNameState by viewModel.currentUserName.collectAsStateWithLifecycle()
    val currentUserPhoneState by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val currentUserResidenceState by viewModel.currentUserResidence.collectAsStateWithLifecycle()

    var customerNameInput by remember { mutableStateOf(currentUserNameState) }
    var customerPhoneInput by remember { mutableStateOf(currentUserPhoneState) }
    var customerAreaInput by remember { mutableStateOf(currentUserResidenceState) }
    var customerServiceInput by remember { mutableStateOf("") }
    var bookingDateInput by remember { mutableStateOf("") }
    var bookingTimeInput by remember { mutableStateOf("") }
    var bookingCouponCodeInput by remember { mutableStateOf("") }
    var bookingPinCodeInput by remember { mutableStateOf("") }
    var bookingCustomIdInput by remember { mutableStateOf("") }

    val landmarkStore = remember { com.example.utils.LandmarkAddressStore(context.applicationContext) }
    var savedLandmarkAddresses by remember { mutableStateOf<List<com.example.utils.LandmarkAddress>>(emptyList()) }
    var selectedLandmark by remember { mutableStateOf<com.example.utils.LandmarkAddress?>(null) }
    val userLat by viewModel.userLatitude.collectAsStateWithLifecycle()
    val userLng by viewModel.userLongitude.collectAsStateWithLifecycle()
    val isRealLoc by viewModel.isUserLocationReal.collectAsStateWithLifecycle()
    val hasGps = isRealLoc && LandmarkAddress.isValid(userLat, userLng)
    var showMapPicker by remember { mutableStateOf(false) }
    var showCoordDialog by remember { mutableStateOf(false) }
    var showLandmarkWizard by remember { mutableStateOf(false) }
    LaunchedEffect(showLandmarkWizard) {
        savedLandmarkAddresses = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            landmarkStore.getAll()
        }
    }

    var showBookingConfirmDialog by remember { mutableStateOf(false) }
    var bookingFormSubmittedOnce by remember { mutableStateOf(false) }
    var bookingFormMissingFields by remember { mutableStateOf<List<String>>(emptyList()) }

    val currentCalendar = remember { java.util.Calendar.getInstance() }

    val datePickerDialog = remember {
        android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val monthFormatted = String.format(java.util.Locale.US, "%02d", month + 1)
                val dayFormatted = String.format(java.util.Locale.US, "%02d", dayOfMonth)
                bookingDateInput = "$year-$monthFormatted-$dayFormatted"
            },
            currentCalendar.get(java.util.Calendar.YEAR),
            currentCalendar.get(java.util.Calendar.MONTH),
            currentCalendar.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }

    val timePickerDialog = remember {
        android.app.TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                val amPm = if (hourOfDay < 12) "ص" else "م"
                val hour = if (hourOfDay % 12 == 0) 12 else hourOfDay % 12
                val formattedMin = String.format(java.util.Locale.US, "%02d", minute)
                bookingTimeInput = "$hour:$formattedMin $amPm"
            },
            currentCalendar.get(java.util.Calendar.HOUR_OF_DAY),
            currentCalendar.get(java.util.Calendar.MINUTE),
            false
        )
    }

    LaunchedEffect(Unit) {
        val year = currentCalendar.get(java.util.Calendar.YEAR)
        val month = currentCalendar.get(java.util.Calendar.MONTH) + 1
        val day = currentCalendar.get(java.util.Calendar.DAY_OF_MONTH)
        val monthFormatted = String.format(java.util.Locale.US, "%02d", month)
        val dayFormatted = String.format(java.util.Locale.US, "%02d", day)
        bookingDateInput = "$year-$monthFormatted-$dayFormatted"

        val hourOfDay = currentCalendar.get(java.util.Calendar.HOUR_OF_DAY)
        val minute = currentCalendar.get(java.util.Calendar.MINUTE)
        val amPm = if (hourOfDay < 12) "ص" else "م"
        val hour = if (hourOfDay % 12 == 0) 12 else hourOfDay % 12
        val formattedMin = String.format(java.util.Locale.US, "%02d", minute)
        bookingTimeInput = "$hour:$formattedMin $amPm"
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, themeColors.accent),
            modifier = Modifier.padding(12.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.booking_dialog_title, provider.name), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)

                if (bookingFormSubmittedOnce && bookingFormMissingFields.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StatusError.copy(alpha = 0.15f)),
                        border = BorderStroke(1.dp, StatusError),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("⚠️", fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.booking_dialog_missing_header), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusError)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            bookingFormMissingFields.forEach { field ->
                                Text("• $field", fontSize = 10.sp, color = themeColors.textPrimary)
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = StatusWarning.copy(alpha = 0.15f)),
                    border = BorderStroke(0.8.dp, StatusWarning.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(stringResource(R.string.booking_dialog_terms_title), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusWarning)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = settingsState.bookingTerms,
                            fontSize = 10.sp,
                            color = themeColors.textSecondary,
                            lineHeight = 14.sp
                        )
                    }
                }

                OutlinedTextField(
                    value = customerNameInput,
                    onValueChange = { customerNameInput = it },
                    label = { Text(stringResource(R.string.booking_dialog_name_label), color = themeColors.textSecondary, fontSize = 11.sp) },
                    placeholder = { Text(stringResource(R.string.booking_dialog_name_placeholder), fontSize = 10.5.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = bookingFormSubmittedOnce && customerNameInput.trim().isEmpty(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = customerPhoneInput,
                    onValueChange = { customerPhoneInput = it },
                    label = { Text(stringResource(R.string.booking_dialog_phone_label), color = themeColors.textSecondary, fontSize = 11.sp) },
                    placeholder = { Text(stringResource(R.string.booking_dialog_phone_placeholder), fontSize = 10.5.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = bookingFormSubmittedOnce && customerPhoneInput.trim().isEmpty(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = customerAreaInput,
                    onValueChange = { customerAreaInput = it },
                    label = { Text(stringResource(R.string.booking_dialog_area_label), color = themeColors.textSecondary, fontSize = 11.sp) },
                    placeholder = { Text(stringResource(R.string.booking_dialog_area_placeholder), fontSize = 10.5.sp) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    isError = bookingFormSubmittedOnce && customerAreaInput.trim().isEmpty(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showMapPicker = true },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.booking_dialog_pick_map), fontSize = 10.5.sp, color = StatusSuccess, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showCoordDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.booking_dialog_pick_coords), fontSize = 10.5.sp, color = StatusAccentCyanBright, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showLandmarkWizard = true },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.booking_dialog_pick_landmark), fontSize = 10.5.sp, color = StatusWarningBright, maxLines = 1)
                    }
                }

                if (savedLandmarkAddresses.isNotEmpty()) {
                    Text(stringResource(R.string.booking_dialog_saved_landmarks), color = StatusAccentCyanBright, fontSize = 10.5.sp)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(savedLandmarkAddresses.size) { idx ->
                            val addr = savedLandmarkAddresses[idx]
                            SuggestionChip(
                                onClick = {
                                    customerAreaInput = "${addr.describe()} (${OfflineYemenGazetteer.formatCoordinates(addr.pointLat, addr.pointLng)})"
                                    selectedLandmark = addr
                                },
                                label = { Text("🏠 ${addr.label} (${addr.landmarkName})", fontSize = 10.sp) },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = if (selectedLandmark?.id == addr.id) StatusSelectedGreenContainer else StatusChipDarkContainer,
                                    labelColor = OnColorLight
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = com.example.utils.BookingUtils.formatBookingDate(bookingDateInput),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.booking_dialog_date_label), color = themeColors.textSecondary, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).clickable { datePickerDialog.show() },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary),
                        trailingIcon = {
                            IconButton(onClick = { datePickerDialog.show() }) {
                                Text("📅", fontSize = 13.sp)
                            }
                        }
                    )

                    OutlinedTextField(
                        value = bookingTimeInput,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.booking_dialog_time_label), color = themeColors.textSecondary, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).clickable { timePickerDialog.show() },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary),
                        trailingIcon = {
                            IconButton(onClick = { timePickerDialog.show() }) {
                                Text("⏰", fontSize = 13.sp)
                            }
                        }
                    )
                }

                OutlinedTextField(
                    value = customerServiceInput,
                    onValueChange = { customerServiceInput = it },
                    label = { Text(stringResource(R.string.booking_dialog_notes_label), color = themeColors.textSecondary, fontSize = 11.sp) },
                    placeholder = { Text(stringResource(R.string.booking_dialog_notes_placeholder), color = themeColors.textSecondary, fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                var bookingPinVisible by remember { mutableStateOf(false) }
                OutlinedTextField(
                    value = bookingPinCodeInput,
                    onValueChange = { bookingPinCodeInput = it },
                    label = { Text(stringResource(R.string.booking_dialog_pin_label), color = themeColors.textSecondary, fontSize = 11.sp) },
                    placeholder = { Text(stringResource(R.string.booking_dialog_pin_placeholder), fontSize = 10.5.sp) },
                    singleLine = true,
                    visualTransformation = if (bookingPinVisible) {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    } else {
                        androidx.compose.ui.text.input.PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { bookingPinVisible = !bookingPinVisible }) {
                            Text(if (bookingPinVisible) "🙈" else "👁️", fontSize = 14.sp)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isError = bookingFormSubmittedOnce && bookingPinCodeInput.trim().isEmpty(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                val missingName = stringResource(R.string.booking_dialog_missing_name)
                val missingPhone = stringResource(R.string.booking_dialog_missing_phone)
                val missingArea = stringResource(R.string.booking_dialog_missing_area)
                val missingPin = stringResource(R.string.booking_dialog_missing_pin)
                val toastMissing = stringResource(R.string.booking_dialog_toast_missing)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val cleanName = customerNameInput.trim()
                            val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(customerPhoneInput)
                            val cleanArea = customerAreaInput.trim()
                            val cleanPin = bookingPinCodeInput.trim()

                            val isValidYemeniPhone = cleanPhone.length == 9 && (
                                cleanPhone.startsWith("77") || cleanPhone.startsWith("73") || 
                                cleanPhone.startsWith("71") || cleanPhone.startsWith("70") || cleanPhone.startsWith("78")
                            )

                            val missing = mutableListOf<String>()
                            if (cleanName.isEmpty()) missing.add(missingName)
                            if (cleanPhone.isEmpty() || !isValidYemeniPhone) missing.add(missingPhone)
                            if (cleanArea.isEmpty()) missing.add(missingArea)
                            if (cleanPin.isEmpty()) missing.add(missingPin)

                            if (missing.isNotEmpty()) {
                                bookingFormSubmittedOnce = true
                                bookingFormMissingFields = missing
                                Toast.makeText(context, toastMissing, Toast.LENGTH_LONG).show()
                            } else {
                                bookingFormSubmittedOnce = false
                                bookingFormMissingFields = emptyList()
                                showBookingConfirmDialog = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.booking_dialog_confirm), color = OnColorDark, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.booking_dialog_cancel), color = OnColorLight, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    if (showBookingConfirmDialog) {
        val defaultServiceLabel = stringResource(R.string.booking_dialog_default_service)
        val noNotesLabel = stringResource(R.string.booking_dialog_no_notes)
        AlertDialog(
            onDismissRequest = { showBookingConfirmDialog = false },
            containerColor = themeColors.surface,
            title = { Text(stringResource(R.string.booking_dialog_review_title), color = themeColors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.booking_dialog_review_subtitle), fontSize = 11.sp, color = themeColors.accent)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeColors.background.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(stringResource(R.string.booking_dialog_review_name, customerNameInput), color = themeColors.textPrimary, fontSize = 11.sp)
                        Text(stringResource(R.string.booking_dialog_review_phone, customerPhoneInput), color = themeColors.textPrimary, fontSize = 11.sp)
                        Text(stringResource(R.string.booking_dialog_review_area, customerAreaInput), color = themeColors.textPrimary, fontSize = 11.sp)
                        Text(stringResource(R.string.booking_dialog_review_profession, provider.profession.ifEmpty { defaultServiceLabel }), color = StatusWarning, fontSize = 11.sp)
                        Text(stringResource(R.string.booking_dialog_review_date, com.example.utils.BookingUtils.formatBookingDate(bookingDateInput)), color = themeColors.textPrimary, fontSize = 11.sp)
                        Text(stringResource(R.string.booking_dialog_review_time, bookingTimeInput), color = themeColors.textPrimary, fontSize = 11.sp)
                        Text(stringResource(R.string.booking_dialog_review_notes, customerServiceInput.ifBlank { noNotesLabel }), color = themeColors.textSecondary, fontSize = 11.sp)
                    }
                    Text(stringResource(R.string.booking_dialog_review_provider, provider.name), color = themeColors.textPrimary, fontSize = 11.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalServiceType = provider.profession.ifEmpty { defaultServiceLabel } +
                            if (customerServiceInput.trim().isNotEmpty()) " - ${customerServiceInput.trim()}" else ""
                        viewModel.addBooking(
                            name = customerNameInput,
                            phone = customerPhoneInput,
                            area = customerAreaInput,
                            serviceType = finalServiceType,
                            providerId = provider.id,
                            providerName = provider.name,
                            dateString = bookingDateInput,
                            timeString = bookingTimeInput,
                            couponCode = bookingCouponCodeInput,
                            pinCode = bookingPinCodeInput,
                            customBookingId = bookingCustomIdInput,
                            customPassword = bookingPinCodeInput
                        )
                        showBookingConfirmDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.booking_dialog_submit), color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Button(
                    onClick = { showBookingConfirmDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.booking_dialog_edit_form), color = OnColorLight, fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showMapPicker) {
        InteractiveMapLocationPickerDialog(
            initialLat = if (hasGps) userLat else provider.latitude,
            initialLng = if (hasGps) userLng else provider.longitude,
            hasGps = hasGps,
            gpsLat = userLat,
            gpsLng = userLng,
            title = stringResource(R.string.booking_dialog_map_picker_title),
            onDismiss = { showMapPicker = false },
            onLocationPicked = { res ->
                customerAreaInput = res.formattedAddress
                if (res.note.isNotBlank() && customerServiceInput.isBlank()) customerServiceInput = res.note
                showMapPicker = false
            }
        )
    }

    if (showCoordDialog) {
        ManualCoordinateDialog(
            initialLat = if (hasGps) userLat else provider.latitude,
            initialLng = if (hasGps) userLng else provider.longitude,
            gpsLat = userLat,
            gpsLng = userLng,
            hasGps = hasGps,
            title = stringResource(R.string.booking_dialog_coord_picker_title),
            onDismiss = { showCoordDialog = false },
            onConfirm = { lat, lng, summary ->
                customerAreaInput = buildFormattedLocationAddress(lat, lng, nearestSummary = summary)
                showCoordDialog = false
            }
        )
    }

    if (showLandmarkWizard) {
        Dialog(
            onDismissRequest = { showLandmarkWizard = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            LandmarkAddressScreen(
                centerLat = if (hasGps) userLat else provider.latitude,
                centerLng = if (hasGps) userLng else provider.longitude,
                hasRealLocation = hasGps,
                onSaved = { addr ->
                    customerAreaInput = "${addr.describe()} (${OfflineYemenGazetteer.formatCoordinates(addr.pointLat, addr.pointLng)})"
                    selectedLandmark = addr
                },
                onClose = { showLandmarkWizard = false }
            )
        }
    }
}
