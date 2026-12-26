package com.example.ui.screens.admin

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.utils.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TestSystem(val label: String, val icon: String) {
    REGISTRATION("التسجيل (8 أقسام)", "🎫"),
    BOOKINGS("الحجوزات", "📅"),
    INSTANT_REQUESTS("الطلبات العاجلة", "⚡"),
    CHATS("المحادثات", "💬"),
    PAYMENTS("المدفوعات", "💳"),
    REVIEWS("التقييمات", "⭐"),
    NOTIFICATIONS("الإشعارات", "🔔"),
    REPORTS("التقارير", "📢"),
    MAPS("الخريطة GPS", "🗺️"),
    SEARCH("البحث", "🔍"),
    PROFILES("الملفات الشخصية (8)", "👤"),
    PERMISSIONS("صلاحيات الأدمن والمالك", "🛡️"),
    SETTINGS_SYNC("الإعدادات والمزامنة", "⚙️"),
    RUN_ALL("تشغيل الفحص الشامل (13)", "🧪")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationTestScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    // Initialize all 13 test runners
    val regRunner = remember { RegistrationTestRunner(context) }
    val bookingRunner = remember { BookingTestRunner(context) }
    val instantRunner = remember { InstantRequestTestRunner(context) }
    val chatRunner = remember { ChatTestRunner(context) }
    val paymentRunner = remember { PaymentTestRunner(context) }
    val reviewRunner = remember { ReviewTestRunner(context) }
    val notificationRunner = remember { NotificationTestRunner(context) }
    val reportRunner = remember { ReportTestRunner(context) }
    val mapRunner = remember { MapTestRunner(context) }
    val searchRunner = remember { SearchTestRunner(context) }
    val profileRunner = remember { ProfileDiagnosticRunner(context) }
    val permissionRunner = remember { PermissionsDiagnosticRunner(context) }
    val settingsRunner = remember { SettingsSyncDiagnosticRunner(context) }

    var selectedSystem by remember { mutableStateOf(TestSystem.RUN_ALL) }
    var isRunning by remember { mutableStateOf(false) }
    var currentProgressText by remember {
        mutableStateOf("جاهز لتشغيل الفحص الهندسي الشامل والمفصل (13 نظاماً مع تشخيص السطر والدالة والسبب والحل)...")
    }

    // Reports states
    var regReport by remember { mutableStateOf<FullTestReport?>(null) }
    var bookingReport by remember { mutableStateOf<BookingFullReport?>(null) }
    var instantReport by remember { mutableStateOf<InstantRequestFullReport?>(null) }
    var chatReport by remember { mutableStateOf<ChatFullReport?>(null) }
    var paymentReport by remember { mutableStateOf<PaymentFullReport?>(null) }
    var reviewReport by remember { mutableStateOf<ReviewFullReport?>(null) }
    var notificationReport by remember { mutableStateOf<NotificationFullReport?>(null) }
    var reportReport by remember { mutableStateOf<ReportFullReport?>(null) }
    var mapReport by remember { mutableStateOf<MapFullReport?>(null) }
    var searchReport by remember { mutableStateOf<SearchFullReport?>(null) }
    var profileReport by remember { mutableStateOf<ProfileFullReport?>(null) }
    var permissionReport by remember { mutableStateOf<PermissionFullReport?>(null) }
    var settingsReport by remember { mutableStateOf<SettingsFullReport?>(null) }

    val masterDiagnosticReport = remember(
        regReport, bookingReport, instantReport, chatReport, paymentReport,
        reviewReport, notificationReport, reportReport, mapReport, searchReport,
        profileReport, permissionReport, settingsReport
    ) {
        DeepSystemDiagnosticOrchestrator.buildComprehensiveReport(
            reg = regReport,
            bk = bookingReport,
            inst = instantReport,
            ch = chatReport,
            pay = paymentReport,
            rev = reviewReport,
            noti = notificationReport,
            rep = reportReport,
            mp = mapReport,
            srh = searchReport,
            prof = profileReport,
            perm = permissionReport,
            sett = settingsReport
        )
    }

    BackHandler {
        if (!isRunning) {
            onDismiss()
        } else {
            Toast.makeText(context, "⏳ يرجى الانتظار حتى اكتمال دورة الفحص العملي!", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                IconButton(
                    onClick = {
                        if (!isRunning) onDismiss()
                        else Toast.makeText(context, "⏳ الفحص قيد التشغيل حالياً!", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🔬 أداة الفحص والتشخيص الهندسي الشامل (13 نظاماً)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "تحديد دقيق لمكان الخطأ (File + Line + Function) + السبب والحل المقترح",
                        fontSize = 11.sp,
                        color = themeColors.accent
                    )
                }
            }

            // Tabs selection for the 13 Systems + RUN_ALL
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TestSystem.values().forEach { system ->
                    val isSelected = selectedSystem == system
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) themeColors.accent else themeColors.surface
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable {
                            if (!isRunning) {
                                selectedSystem = system
                                currentProgressText = "جاهز لبدء فحص: ${system.label}"
                            } else {
                                Toast.makeText(context, "⏳ يرجى الانتظار حتى انتهاء الفحص الجاري!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(system.icon, fontSize = 13.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = system.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary
                            )
                        }
                    }
                }
            }

            // Live Progress Box
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (isRunning) themeColors.accent else Color(0xFF334155)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            color = themeColors.accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Text(
                        text = currentProgressText,
                        fontSize = 12.sp,
                        color = if (isRunning) Color.White else Color.LightGray,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Main Content Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                RegistrationTestSystemContent(
                    selectedSystem = selectedSystem,
                    masterDiagnosticReport = masterDiagnosticReport,
                    regReport = regReport,
                    bookingReport = bookingReport,
                    instantReport = instantReport,
                    chatReport = chatReport,
                    paymentReport = paymentReport,
                    reviewReport = reviewReport,
                    notificationReport = notificationReport,
                    reportReport = reportReport,
                    mapReport = mapReport,
                    searchReport = searchReport,
                    profileReport = profileReport,
                    permissionReport = permissionReport,
                    settingsReport = settingsReport,
                    onCopyError = { clipboardManager.setText(AnnotatedString(it)) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            if (!isRunning) {
                                isRunning = true
                                scope.launch {
                                    try {
                                        when (selectedSystem) {
                                            TestSystem.REGISTRATION -> regRunner.runFullTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { regReport = it; isRunning = false }
                                            )
                                            TestSystem.BOOKINGS -> bookingRunner.runBookingTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { bookingReport = it; isRunning = false }
                                            )
                                            TestSystem.INSTANT_REQUESTS -> instantRunner.runInstantRequestTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { instantReport = it; isRunning = false }
                                            )
                                            TestSystem.CHATS -> chatRunner.runChatTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { chatReport = it; isRunning = false }
                                            )
                                            TestSystem.PAYMENTS -> paymentRunner.runPaymentTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { paymentReport = it; isRunning = false }
                                            )
                                            TestSystem.REVIEWS -> reviewRunner.runReviewTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { reviewReport = it; isRunning = false }
                                            )
                                            TestSystem.NOTIFICATIONS -> notificationRunner.runNotificationTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { notificationReport = it; isRunning = false }
                                            )
                                            TestSystem.REPORTS -> reportRunner.runReportTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { reportReport = it; isRunning = false }
                                            )
                                            TestSystem.MAPS -> mapRunner.runMapTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { mapReport = it; isRunning = false }
                                            )
                                            TestSystem.SEARCH -> searchRunner.runSearchTest(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { searchReport = it; isRunning = false }
                                            )
                                            TestSystem.PROFILES -> profileRunner.runProfileDiagnostics(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { profileReport = it; isRunning = false }
                                            )
                                            TestSystem.PERMISSIONS -> permissionRunner.runPermissionsDiagnostics(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { permissionReport = it; isRunning = false }
                                            )
                                            TestSystem.SETTINGS_SYNC -> settingsRunner.runSettingsDiagnostics(
                                                onProgress = { currentProgressText = it },
                                                onComplete = { settingsReport = it; isRunning = false }
                                            )
                                            TestSystem.RUN_ALL -> {
                                                runAll13SystemsSequentialTests(
                                                    regRunner = regRunner,
                                                    bookingRunner = bookingRunner,
                                                    instantRunner = instantRunner,
                                                    chatRunner = chatRunner,
                                                    paymentRunner = paymentRunner,
                                                    reviewRunner = reviewRunner,
                                                    notificationRunner = notificationRunner,
                                                    reportRunner = reportRunner,
                                                    mapRunner = mapRunner,
                                                    searchRunner = searchRunner,
                                                    profileRunner = profileRunner,
                                                    permissionRunner = permissionRunner,
                                                    settingsRunner = settingsRunner,
                                                    onProgress = { currentProgressText = it },
                                                    onComplete = { reg, bk, inst, ch, pay, rev, noti, rep, mp, srh, prof, perm, sett ->
                                                        regReport = reg
                                                        bookingReport = bk
                                                        instantReport = inst
                                                        chatReport = ch
                                                        paymentReport = pay
                                                        reviewReport = rev
                                                        notificationReport = noti
                                                        reportReport = rep
                                                        mapReport = mp
                                                        searchReport = srh
                                                        profileReport = prof
                                                        permissionReport = perm
                                                        settingsReport = sett
                                                        isRunning = false
                                                        currentProgressText = "✅ اكتمل الفحص الهندسي الشامل للأنظمة الـ 13 بنجاح وتم توليد التقرير المفصل!"
                                                    }
                                                )
                                            }
                                        }
                                    } catch (e: Exception) {
                                        isRunning = false
                                        currentProgressText = "❌ حدث خطأ غير متوقع: ${e.localizedMessage}"
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        enabled = !isRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل", tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRunning) "جاري الفحص..." else "بدء الفحص المفصل",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    Button(
                        onClick = {
                            if (!isRunning) {
                                isRunning = true
                                scope.launch {
                                    try {
                                        currentProgressText = "🧹 جاري تنظيف وتطهير كافة السجلات الاختبارية من Firestore..."
                                        regRunner.cleanAllTestData()
                                        bookingRunner.cleanAllTestData()
                                        instantRunner.cleanAllTestData()
                                        chatRunner.cleanAllTestData()
                                        paymentRunner.cleanAllTestData()
                                        reviewRunner.cleanAllTestData()
                                        notificationRunner.cleanAllTestData()
                                        reportRunner.cleanAllTestData()
                                        profileRunner.cleanAllTestData()
                                        permissionRunner.cleanAllTestData()
                                        settingsRunner.cleanAllTestData()

                                        regReport = null
                                        bookingReport = null
                                        instantReport = null
                                        chatReport = null
                                        paymentReport = null
                                        reviewReport = null
                                        notificationReport = null
                                        reportReport = null
                                        mapReport = null
                                        searchReport = null
                                        profileReport = null
                                        permissionReport = null
                                        settingsReport = null

                                        currentProgressText = "🧹 تم تنظيف وتطهير كافة السجلات الاختبارية للأنظمة الـ 13 بنجاح!"
                                    } catch (e: Exception) {
                                        currentProgressText = "❌ خطأ أثناء تنظيف البيانات: ${e.localizedMessage}"
                                    } finally {
                                        isRunning = false
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        enabled = !isRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "تنظيف", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تنظيف السجلات", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                Button(
                    onClick = {
                        val fullText = DeepSystemDiagnosticOrchestrator.formatComprehensiveDiagnosticReportText(masterDiagnosticReport)
                        clipboardManager.setText(AnnotatedString(fullText))
                        Toast.makeText(context, "📋 تم نسخ التقرير الهندسي الشامل والمفصل (13 نظاماً) للحافظة!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Share, contentDescription = "نسخ التقرير", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("نسخ التقرير الشامل المفصل (مع السطر والدالة والحل)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}
