package com.example.ui.screens.register

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.ui.*
import com.example.utils.VisualThemePalette

internal fun submitRegisterFormByType(
    context: Context,
    viewModel: MainViewModel,
    data: Map<String, Any>,
    type: RegistrationType,
    onSubmitComplete: (Boolean) -> Unit
) {
    val phone = (data["phone"] as? String)?.trim() ?: ""
    val password = (data["password"] as? String) ?: ""
    val area = (data["city"] as? String) ?: "صنعاء"
    val address = (data["address"] as? String) ?: ""
    val photoPath = (data["imageUri"] as? String) ?: ""
    val idCardPath = (data["idCardUri"] as? String) ?: ""
    val gpsCoords = (data["gpsCoords"] as? String)?.takeIf { it.isNotBlank() } ?: ""
    val metadataJson = (data["productAttachmentsJson"] as? String) ?: ""

    val (name, catId, customCat) = when (type) {
        RegistrationType.PROVIDER -> {
            val craft = (data["craftType"] as? String) ?: (data["specialization"] as? String) ?: "صيانة عامة"
            Triple((data["fullName"] as? String) ?: "فني جديد", craft, craft)
        }
        RegistrationType.STORE -> Triple(
            (data["entityName"] as? String) ?: "متجر جديد",
            "STORE",
            (data["specialization"] as? String) ?: "محلات ومراكز تجارية"
        )
        RegistrationType.MALL -> Triple(
            (data["entityName"] as? String) ?: "مول تجاري جديد",
            "MALL",
            (data["specialization"] as? String) ?: "مراكز تجارية ومولات"
        )
        RegistrationType.RESTAURANT -> Triple(
            (data["entityName"] as? String) ?: "مطعم جديد",
            "RESTAURANT",
            (data["specialization"] as? String) ?: "مطاعم وكافيهات"
        )
        RegistrationType.MEDICAL -> Triple(
            (data["entityName"] as? String) ?: "مركز طبي / عيادة",
            "MEDICAL",
            (data["specialization"] as? String) ?: "مراكز طبية وعيادات"
        )
        RegistrationType.PROPERTY -> Triple(
            (data["entityName"] as? String) ?: "مكتب عقاري",
            "PROPERTY",
            (data["specialization"] as? String) ?: "عقارات وأراضي"
        )
        RegistrationType.JOB -> Triple(
            (data["entityName"] as? String) ?: "شركة معلنة",
            "JOB",
            (data["specialization"] as? String) ?: "إعلان وظيفة"
        )
        RegistrationType.JOB_SEEKER -> Triple(
            (data["fullName"] as? String) ?: (data["entityName"] as? String) ?: "متقدم للوظيفة",
            "JOB_SEEKER",
            (data["specialization"] as? String) ?: "باحث عن عمل"
        )
        RegistrationType.CLIENT -> Triple(
            (data["fullName"] as? String) ?: (data["entityName"] as? String) ?: "عميل جديد",
            "CLIENT",
            "حساب عميل"
        )
    }

    viewModel.submitJoinForm(
        context = context,
        name = name,
        phone = phone,
        catId = catId,
        area = area,
        neighborhood = address,
        photoPath = photoPath,
        idCardPath = idCardPath,
        gpsCoords = gpsCoords,
        customCategoryName = customCat,
        password = password,
        productAttachmentsJson = metadataJson,
        onSubmissionResult = onSubmitComplete
    )
}

@Composable
internal fun RegisterTypeSelectionList(
    themeColors: VisualThemePalette,
    onSelectType: (RegistrationType) -> Unit,
    onOpenRestore: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📌 اختر نوع الحساب المناسب لك:",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.accent
                )
                Text(
                    text = "${RegistrationType.values().size} خيارات معتمدة",
                    fontSize = 10.5.sp,
                    color = Color.Gray
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RegistrationType.values().forEach { regType ->
                    Card(
                        onClick = { onSelectType(regType) },
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(themeColors.accent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(regType.icon, fontSize = 22.sp)
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = regType.title,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = regType.description,
                                    fontSize = 10.5.sp,
                                    color = themeColors.textSecondary,
                                    lineHeight = 15.sp
                                )
                            }

                            Button(
                                onClick = { onSelectType(regType) },
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "تعبئة 👈",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                onClick = onOpenRestore,
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🔓", fontSize = 20.sp)
                        Column {
                            Text(
                                text = "لديك حساب بالفعل في دليل الخدمات؟",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "اضغط هنا لاسترجاع حسابك وحجوزاتك السابقة بالكامل",
                                fontSize = 10.5.sp,
                                color = themeColors.accent
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "استرجاع",
                        tint = themeColors.accent
                    )
                }
            }
        }

        item {
            Text(
                text = "بالتسجيل بالمنصة، فإنك توافق على شروط الاستخدام وسياسة حماية البيانات بالجمهورية اليمنية.",
                fontSize = 10.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            )
        }
    }
}
