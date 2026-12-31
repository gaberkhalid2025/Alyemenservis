package com.example.ui.screens.bookings

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.data.models.InstantRequestEntity
import com.example.data.models.RequestOfferEntity
import com.example.ui.MainViewModel
import com.example.ui.theme.OnColorDark
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.utils.VisualThemePalette

@Composable
fun ReviewOffersDialog(
    request: InstantRequestEntity,
    offers: List<RequestOfferEntity>,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onAcceptOffer: (RequestOfferEntity) -> Unit
) {
    val context = LocalContext.current
    val instantReqViewModel: InstantRequestScreenViewModel = hiltViewModel()
    val uiState by instantReqViewModel.uiState.collectAsStateWithLifecycle()

    val isEn = isEnglish()
    val sortedOffers = instantReqViewModel.sortOffers(offers)
    
    var showComplaintDialog by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.9f)
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, themeColors.accent)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(tr("عروض الأسعار (${offers.size})", "Price Quotes (${offers.size})"), color = themeColors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(tr("قارن واختر الأنسب لك", "Compare and choose the best offer"), color = themeColors.textSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = StatusError)
                    }
                }
                
                HorizontalDivider(color = themeColors.border, modifier = Modifier.padding(vertical = 8.dp))
                
                // Sorting options
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.offerSortType == "PRICE",
                        onClick = { instantReqViewModel.setOfferSortType("PRICE") },
                        label = { Text(tr("الأقل سعراً", "Lowest Price"), fontSize = 10.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = OnColorDark)
                    )
                    FilterChip(
                        selected = uiState.offerSortType == "RATING",
                        onClick = { instantReqViewModel.setOfferSortType("RATING") },
                        label = { Text(tr("الأعلى تقييماً", "Top Rated"), fontSize = 10.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = OnColorDark)
                    )
                    FilterChip(
                        selected = uiState.offerSortType == "TIME",
                        onClick = { instantReqViewModel.setOfferSortType("TIME") },
                        label = { Text(tr("الأسرع وصولاً", "Fastest"), fontSize = 10.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = OnColorDark)
                    )
                }

                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(sortedOffers, key = { it.id }) { offer ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, themeColors.border)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier.size(36.dp).clip(CircleShape).background(StatusInfo),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(offer.technicianName.take(1), color = OnColorLight, fontWeight = FontWeight.Bold)
                                        }
                                        Column {
                                            Text(offer.technicianName, color = themeColors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Default.Star, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(12.dp))
                                                Text(
                                                    text = if (offer.technicianRating > 0) "⭐ ${offer.technicianRating}" else tr("فني جديد", "New Technician"),
                                                    color = StatusWarning,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                    
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(com.example.utils.formatCurrencyYer(offer.price), color = StatusSuccess, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text(tr("الوصول: ${offer.estimatedArrivalTime}", "ETA: ${offer.estimatedArrivalTime}"), color = themeColors.textSecondary, fontSize = 10.sp)
                                    }
                                }
                                
                                if (offer.notes.isNotBlank()) {
                                    Text(
                                        text = offer.notes,
                                        color = themeColors.textPrimary,
                                        fontSize = 12.sp,
                                        modifier = Modifier.fillMaxWidth().background(themeColors.background.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).padding(8.dp)
                                    )
                                }
                                
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            instantReqViewModel.setComplaintTarget(offer.technicianId)
                                            showComplaintDialog = true
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = themeColors.textSecondary, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(tr("تقديم شكوى/تبليغ", "Report Issue"), color = themeColors.textSecondary, fontSize = 10.sp)
                                    }
                                    
                                    Button(
                                        onClick = { onAcceptOffer(offer) },
                                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OnColorDark, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(tr("قبول هذا العرض", "Accept Offer"), color = OnColorDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                    if (sortedOffers.isEmpty()) {
                        item {
                            Text(tr("لا توجد عروض حتى الآن.", "No offers yet."), color = themeColors.textSecondary, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp))
                        }
                    }
                }
            }
        }
    }
    
    if (showComplaintDialog) {
        var complaintText by remember { mutableStateOf("") }
        var isSubmitting by remember { mutableStateOf(false) }
        
        AlertDialog(
            onDismissRequest = { showComplaintDialog = false },
            title = { Text(tr("تقديم شكوى ضد مقدم العرض", "Report Offer Provider"), color = themeColors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(tr("يرجى كتابة تفاصيل الشكوى ليتم مراجعتها من قبل الإدارة:", "Please describe the issue for admin review:"), color = themeColors.textSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = complaintText,
                        onValueChange = { complaintText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        textStyle = LocalTextStyle.current.copy(color = themeColors.textPrimary),
                        placeholder = { Text(tr("تفاصيل الشكوى...", "Complaint details..."), color = themeColors.textSecondary) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (complaintText.isNotBlank()) {
                            isSubmitting = true
                            viewModel.submitReport(
                                report = com.example.data.ReportEntity(
                                    id = com.example.utils.EntityIdGenerator.generate("REP"),
                                    reporterName = viewModel.currentUserName.value,
                                    reporterPhone = viewModel.currentUserPhone.value,
                                    providerId = uiState.complaintTarget ?: "",
                                    reason = complaintText,
                                    status = "PENDING",
                                    timestamp = System.currentTimeMillis()
                                )
                            ) {
                                isSubmitting = false
                                Toast.makeText(context, trText("تم رفع الشكوى للإدارة بنجاح", "Report submitted successfully", isEn), Toast.LENGTH_SHORT).show()
                                showComplaintDialog = false
                            }
                        }
                    },
                    enabled = !isSubmitting && complaintText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    if (isSubmitting) CircularProgressIndicator(color = MaterialTheme.colorScheme.onError, modifier = Modifier.size(16.dp))
                    else Text(tr("إرسال الشكوى", "Submit Report"), color = MaterialTheme.colorScheme.onError, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showComplaintDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إلغاء", "Cancel"), color = themeColors.textSecondary, maxLines = 1, softWrap = false)
                }
            },
            containerColor = themeColors.surface
        )
    }
}
