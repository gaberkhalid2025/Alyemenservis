package com.example.ui.screens.urgent

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import com.example.ui.*
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainViewModel
import com.example.ui.dialogs.MultiDimensionRatingDialog
import com.example.utils.VisualThemePalette
import com.example.utils.resolveThemePalette
import com.example.ui.viewmodels.InstantRequestViewModel
import kotlinx.coroutines.launch

/**
 * 🚨 UrgentRequestDetailsScreen
 * Main scaffold and container for Urgent Request Details with 30-min timer and PIN secure cancellation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrgentRequestDetailsScreen(
    requestId: String,
    viewModel: MainViewModel,
    instantViewModel: InstantRequestViewModel = viewModel.instantRequestViewModel,
    themeColors: VisualThemePalette? = null,
    onNavigateBack: () -> Unit = {},
    onNavigateToOfferSelection: (offerId: String) -> Unit = {},
    onNavigateToUrgentOfferSubmission: (requestId: String) -> Unit = {},
    onNavigateToChat: (phone: String, name: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val activeTheme = themeColors ?: resolveThemePalette(settingsState)

    androidx.activity.compose.BackHandler(enabled = true, onBack = onNavigateBack)

    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val fbUid = remember {
        runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }
            .getOrNull()?.takeIf { !it.isAnonymous }?.uid.orEmpty()
    }
    val cleanUserPhone = remember(currentUserPhone) {
        com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone)
    }
    val isProvider = viewModel.isProviderUser

    val request by instantViewModel.selectedRequest.collectAsStateWithLifecycle()
    val offers by instantViewModel.requestOffers.collectAsStateWithLifecycle()

    var showCancelDialog by remember { mutableStateOf(false) }
    var showRatingDialog by remember { mutableStateOf(false) }
    var enteredPin by remember { mutableStateOf("") }

    LaunchedEffect(requestId) {
        if (requestId.isNotBlank()) {
            instantViewModel.observeRequestDetails(requestId)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = activeTheme.background,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFD32F2F))
                        Text(
                            text = request?.requestCode?.ifBlank { "تفاصيل الطلب العاجل" } ?: "طلب عاجل",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color(0xFF7F1D1D)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color(0xFF7F1D1D))
                    }
                },
                actions = {
                    if (request?.status == "WAITING_FOR_OFFERS" || request?.status == "REVIEWING_OFFERS" || request?.status == "PENDING") {
                        IconButton(onClick = { showCancelDialog = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "إلغاء الطلب", tint = Color(0xFFD32F2F))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFFFEBEE),
                    titleContentColor = Color(0xFF7F1D1D),
                    navigationIconContentColor = Color(0xFF7F1D1D)
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val req = request
            if (req == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFD32F2F))
                }
            } else {
                UrgentRequestDetailsContent(request = req, themeColors = activeTheme)

                val isRequestOwner = (fbUid.isNotBlank() && req.userId == fbUid) ||
                    (currentUserId.isNotBlank() && currentUserId != "guest" && req.userId == currentUserId) ||
                    (cleanUserPhone.isNotBlank() && cleanUserPhone == com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(req.userPhone))
                UrgentOffersList(
                    offers = offers,
                    isOwner = isRequestOwner,
                    themeColors = activeTheme,
                    onAcceptOffer = { offer ->
                        instantViewModel.acceptOffer(req.id, offer.id, offer.technicianPhone) { success, msg ->
                            if (success) {
                                onNavigateToOfferSelection(offer.id)
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(msg ?: "تعذر قبول العرض، يرجى المحاولة مرة أخرى")
                                }
                            }
                        }
                    },
                    onContactProvider = { offer ->
                        onNavigateToChat(offer.technicianId.ifBlank { offer.technicianPhone }, offer.technicianName)
                    }
                )

                if (isProvider && (req.status == "WAITING_FOR_OFFERS" || req.status == "REVIEWING_OFFERS" || req.status == "PENDING")) {
                    Button(
                        onClick = { onNavigateToUrgentOfferSubmission(req.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("تقديم عرض سريع الآن ⚡", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                if (!isProvider && (req.status == "COMPLETED" || req.status == "ACCEPTED")) {
                    Button(
                        onClick = { showRatingDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تقييم الفني / مقدم الخدمة ⭐", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }

    val safeReq = request
    if (showRatingDialog && safeReq != null) {
        val techId = safeReq.acceptedTechnicianId.ifEmpty { safeReq.id }
        val techName = safeReq.acceptedTechnicianName.ifEmpty { "الفني المنفذ" }
        MultiDimensionRatingDialog(
            targetId = techId,
            targetName = techName,
            targetType = "URGENT_PROVIDER",
            bookingId = safeReq.requestCode,
            viewModel = viewModel,
            themeColors = activeTheme,
            onDismiss = { showRatingDialog = false }
        )
    }

    if (showCancelDialog && safeReq != null) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("إلغاء الطلب العاجل", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("أدخل رمز PIN التأكيدي لإلغاء هذا الطلب:")
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { if (it.length <= 6) enteredPin = it },
                        label = { Text("رمز PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        instantViewModel.cancelInstantRequest(safeReq.id, enteredPin, context) { success, msg ->
                            showCancelDialog = false
                            if (success) {
                                onNavigateBack()
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(msg ?: "تعذر إلغاء الطلب، يرجى التحقق من رمز PIN")
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("تأكيد الإلغاء ❌", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCancelDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("تراجع", maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
