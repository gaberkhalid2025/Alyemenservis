package com.example

import android.content.Context
import android.content.Intent
import com.example.ui.*
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.activity.SystemBarStyle
import kotlinx.coroutines.launch
import com.example.data.*
import com.example.data.models.*
import com.example.ui.MainViewModel
import com.example.ui.AppNavigator
import com.example.ui.components.*
import com.example.ui.dialogs.*
import com.example.ui.screens.home.*
import com.example.ui.screens.map.*
import com.example.ui.screens.bookings.*
import com.example.ui.screens.admin.*
import com.example.ui.screens.assistant.*
import com.example.ui.screens.register.*
import com.example.ui.screens.status.*
import com.example.ui.screens.about.*
import com.example.utils.*
import com.example.ui.viewmodels.*

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var networkCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private var fallbackSpeechRecognizer: android.speech.SpeechRecognizer? = null
    private val pendingNavigationIntent = kotlinx.coroutines.flow.MutableStateFlow<Intent?>(null)
    private var lastBackPressTime = 0L
    private data class PermissionRationaleState(
        val title: String,
        val message: String,
        val onConfirm: () -> Unit,
        val onCancel: () -> Unit
    )
    private val pendingPermissionRationale = mutableStateOf<PermissionRationaleState?>(null)
    
    private var voiceResultCallback: ((String) -> Unit)? = null
    private var pendingVoicePermissionCallback: ((String) -> Unit)? = null
    private val voiceRecognitionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            val matches = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                voiceResultCallback?.invoke(matches[0])
            }
        }
    }

    private val recordAudioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Toast.makeText(this, getString(R.string.toast_mic_granted), Toast.LENGTH_SHORT).show()
            val pending = pendingVoicePermissionCallback ?: voiceResultCallback
            pendingVoicePermissionCallback = null
            pending?.let { startVoiceInput(it) }
        } else {
            pendingVoicePermissionCallback = null
            Toast.makeText(this, getString(R.string.toast_mic_denied), Toast.LENGTH_SHORT).show()
        }
    }

    private val postNotificationsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            com.example.utils.FcmRegistrationHelper.ensureRegisteredIfPermitted(this) { token ->
                viewModel.authViewModel.updateUserFcmToken(
                    viewModel.currentUserId.value,
                    token,
                    viewModel.currentUserPhone.value
                )
            }
            Toast.makeText(this, getString(R.string.toast_notifications_granted), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, getString(R.string.toast_notifications_denied), Toast.LENGTH_SHORT).show()
        }
    }

    private val viewModel: MainViewModel by viewModels()

    private fun hasLocationPermission() =
        PermissionManager.hasPermission(this, PermissionManager.PERMISSION_FINE_LOCATION) ||
        PermissionManager.hasPermission(this, PermissionManager.PERMISSION_COARSE_LOCATION)

    override fun onStart() {
        super.onStart()
        if (hasLocationPermission()) viewModel.startLocationUpdates()
    }

    override fun onStop() {
        viewModel.stopLocationUpdates()
        super.onStop()
    }

    private fun handleTrackingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "alyemen" && data.host == "track") {
            val token = data.pathSegments.firstOrNull().orEmpty()
            if (com.example.utils.TrackingShareManager.TOKEN_REGEX.matches(token)) {
                viewModel.setPendingTrackingToken(token)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNavigationIntent.value = intent
        handleTrackingIntent(intent)
    }

    fun startVoiceInput(onResult: (String) -> Unit) {
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingVoicePermissionCallback = onResult
            if (shouldShowRequestPermissionRationale(android.Manifest.permission.RECORD_AUDIO)) {
                pendingPermissionRationale.value = PermissionRationaleState(
                    title = "🎙️ إذن الميكروفون",
                    message = "نحتاج إلى إذن الميكروفون لتمكين ميزة البحث الصوتي والأوامر الصوتية الذكية مع المساعد الذكي لمساعدتك بسرعة وسهولة.",
                    onConfirm = {
                        pendingPermissionRationale.value = null
                        recordAudioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                    },
                    onCancel = {
                        pendingPermissionRationale.value = null
                        pendingVoicePermissionCallback = null
                        Toast.makeText(this, getString(R.string.toast_mic_cancelled), Toast.LENGTH_SHORT).show()
                    }
                )
            } else {
                recordAudioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                Toast.makeText(this, getString(R.string.toast_mic_prompt), Toast.LENGTH_LONG).show()
            }
            return
        }

        runOnUiThread {
            voiceResultCallback = onResult
            val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ar-YE")
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-YE")
                putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "تحدث الآن باللغة العربية للبحث أو التحدث...")
            }
            try {
                voiceRecognitionLauncher.launch(intent)
            } catch (e: Exception) {
                SafeLog.warnHandled("MainActivity", e)
                try {
                    try {
                        fallbackSpeechRecognizer?.destroy()
                    } catch (err: Exception) {
                        SafeLog.debug("MainActivity", "SpeechRecognizer destroy cleanup: ${err.message}")
                    }
                    val recognizer = android.speech.SpeechRecognizer.createSpeechRecognizer(this@MainActivity)
                    fallbackSpeechRecognizer = recognizer
                    recognizer.setRecognitionListener(object : android.speech.RecognitionListener {
                        override fun onReadyForSpeech(p0: Bundle?) {}
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(p0: Float) {}
                        override fun onBufferReceived(p0: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onError(error: Int) {
                            runOnUiThread {
                                try {
                                    recognizer.destroy()
                                    if (fallbackSpeechRecognizer === recognizer) fallbackSpeechRecognizer = null
                                } catch (err: Exception) {
                                    SafeLog.debug("MainActivity", "SpeechRecognizer error cleanup: ${err.message}")
                                }
                                Toast.makeText(this@MainActivity, getString(R.string.toast_voice_unrecognized), Toast.LENGTH_SHORT).show()
                            }
                        }
                        override fun onResults(results: Bundle?) {
                            val matchesList = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                            runOnUiThread {
                                try {
                                    recognizer.destroy()
                                    if (fallbackSpeechRecognizer === recognizer) fallbackSpeechRecognizer = null
                                } catch (err: Exception) {
                                    SafeLog.debug("MainActivity", "SpeechRecognizer result cleanup: ${err.message}")
                                }
                                if (!matchesList.isNullOrEmpty()) {
                                    onResult(matchesList[0])
                                }
                            }
                        }
                        override fun onPartialResults(p0: Bundle?) {}
                        override fun onEvent(p0: Int, p1: Bundle?) {}
                    })
                    recognizer.startListening(intent)
                } catch (ex: Exception) {
                    SafeLog.warnHandled("MainActivity", ex)
                    Toast.makeText(this@MainActivity, getString(R.string.toast_voice_unsupported), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onDestroy() {
        try {
            // إلغاء تسجيل مستمع الشبكة لمنع تسريب الذاكرة
            networkCallback?.let { cb ->
                try {
                    val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                    cm?.unregisterNetworkCallback(cb)
                } catch (e: Exception) {
                    SafeLog.warnHandled("MainActivity", e)
                }
            }
            networkCallback = null

            // تحرير محرك التعرف الصوتي الاحتياطي إن وجد
            try {
                fallbackSpeechRecognizer?.destroy()
                fallbackSpeechRecognizer = null
            } catch (e: Exception) {
                SafeLog.warnHandled("MainActivity", e)
            }
            
            // تحرير TextToSpeech الموحد
            try {
                VoiceManager.shutdown()
            } catch (e: Exception) {
                SafeLog.warnHandled("MainActivity", e)
            }
        } catch (e: Exception) {
            SafeLog.warnHandled("MainActivity", e)
        }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        // 🔐 تهيئة App Check مع Intent التشغيل قبل أي ViewModel أو UI أو عملية Firebase
        configureAppCheck(this, intent)

        pendingNavigationIntent.value = intent
        handleTrackingIntent(intent)
        
        // 🔐 تهيئة Vault إذا لزم الأمر
        initializeAdminVaultIfNeeded()
        
        try {
            if (!com.example.security.SecurityManager.verifyAppSignature(this)) {
                SafeLog.warnHandled("MainActivity", SecurityException("Signature verification warning"))
            }
        } catch (e: Exception) {
            SafeLog.warnHandled("MainActivity", e)
        }
        
        try {
            VoiceManager.init(this)
        } catch (e: Exception) {
            SafeLog.warnHandled("MainActivity", e)
        }

        VoiceManager.onSpeak = { text ->
            try {
                VoiceManager.init(this@MainActivity)
                VoiceManager.speak(text)
            } catch(e: Exception) {
                SafeLog.warnHandled("MainActivity", e)
            }
        }
        VoiceManager.onHear = { callback ->
            try {
                startVoiceInput(callback)
            } catch(e: Exception) {
                SafeLog.warnHandled("MainActivity", e)
            }
        }

        try {
            val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            if (viewModel.adminRole.value in listOf("OWNER", "ADMIN", "SUPER_ADMIN", "MAIN_ADMIN") &&
                authUser != null && !authUser.isAnonymous
            ) {
                authUser.getIdToken(false).addOnSuccessListener { tokenResult ->
                    val claims = tokenResult?.claims.orEmpty()
                    val roleClaim = (claims["role"] as? String).orEmpty().uppercase()
                    val hasStaffClaim = claims["isOwner"] == true ||
                        claims["isSuperAdmin"] == true ||
                        claims["admin"] == true ||
                        claims["isAdmin"] == true ||
                        roleClaim in setOf("OWNER", "ADMIN", "SUPER_ADMIN", "MAIN_ADMIN")
                    if (hasStaffClaim) {
                        val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        val docRef = firestore.collection("settings").document("main_settings")
                        docRef.get().addOnSuccessListener { snapshot ->
                            if (snapshot != null && !snapshot.exists()) {
                                val initSettings = com.example.data.AdminSettingsEntity(
                                    isStoresEnabled = true,
                                    isPropertiesEnabled = true
                                )
                                docRef.set(initSettings, com.google.firebase.firestore.SetOptions.merge())
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            SafeLog.warnHandled("MainActivity", e)
        }

        try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        this,
                        "android.permission.POST_NOTIFICATIONS"
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    if (shouldShowRequestPermissionRationale("android.permission.POST_NOTIFICATIONS")) {
                        pendingPermissionRationale.value = PermissionRationaleState(
                            title = "🔔 إذن الإشعارات",
                            message = "نحتاج إلى إذن الإشعارات لإرسال التحديثات الهامة حول حجوزاتك، العروض الجديدة، ورسائل الدردشة الفورية.",
                            onConfirm = {
                                pendingPermissionRationale.value = null
                                postNotificationsPermissionLauncher.launch("android.permission.POST_NOTIFICATIONS")
                            },
                            onCancel = {
                                pendingPermissionRationale.value = null
                                Toast.makeText(this, getString(R.string.toast_notifications_cancelled), Toast.LENGTH_SHORT).show()
                            }
                        )
                    } else {
                        postNotificationsPermissionLauncher.launch("android.permission.POST_NOTIFICATIONS")
                    }
                } else {
                    com.example.utils.FcmRegistrationHelper.ensureRegisteredIfPermitted(this) { token ->
                        viewModel.authViewModel.updateUserFcmToken(
                            viewModel.currentUserId.value,
                            token,
                            viewModel.currentUserPhone.value
                        )
                    }
                }
            } else {
                com.example.utils.FcmRegistrationHelper.ensureRegisteredIfPermitted(this) { token ->
                    viewModel.authViewModel.updateUserFcmToken(
                        viewModel.currentUserId.value,
                        token,
                        viewModel.currentUserPhone.value
                    )
                }
            }
        } catch (e: Exception) {
            SafeLog.warnHandled("MainActivity", e)
        }

        // com.example.utils.FirestoreLocalBackupWorker.schedulePeriodicBackup(this)

        enableEdgeToEdge()
        setContent {
            val viewModel = this@MainActivity.viewModel
            val settingsState by viewModel.settings.collectAsStateWithLifecycle()
            val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
            val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()

            val context = LocalContext.current

            LaunchedEffect(context) {
                viewModel.initializeUserIdentity(context)
                try {
                    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                    if (cm != null) {
                        viewModel.updateOnlineStatus(NetworkUtils.hasInternetTransport(context))

                        networkCallback?.let { oldCb ->
                            try {
                                cm.unregisterNetworkCallback(oldCb)
                            } catch (err: Exception) {
                                SafeLog.debug("MainActivity", "NetworkCallback already unregistered: ${err.message}")
                            }
                        }

                        val request = android.net.NetworkRequest.Builder()
                            .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            .build()
                        val newCb = object : android.net.ConnectivityManager.NetworkCallback() {
                            override fun onAvailable(network: android.net.Network) {
                                viewModel.updateOnlineStatus(NetworkUtils.hasInternetTransport(context))
                            }
                            override fun onCapabilitiesChanged(
                                network: android.net.Network,
                                networkCapabilities: android.net.NetworkCapabilities
                            ) {
                                viewModel.updateOnlineStatus(
                                    networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                                )
                            }
                            override fun onLost(network: android.net.Network) {
                                viewModel.updateOnlineStatus(NetworkUtils.hasInternetTransport(context))
                            }
                        }
                        networkCallback = newCb
                        cm.registerNetworkCallback(request, newCb)
                    }
                } catch (e: Exception) {
                    SafeLog.warnHandled("MainActivity", e)
                }
            }

            var showLocationDisclosureDialog by remember { mutableStateOf(false) }

            val locationPermissions = arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val granted = results.values.any { it }
                if (granted) {
                    viewModel.triggerNotification("📌 تم تفعيل تحديد الموقع التلقائي بدقة عالية!")
                    viewModel.startLocationUpdates()
                } else {
                    viewModel.triggerNotification("⚠️ تم رفض إذن الموقع، يمكنك تحديد مدينتك يدوياً")
                }
            }

            val activeRationale = pendingPermissionRationale.value
            if (activeRationale != null) {
                AlertDialog(
                    onDismissRequest = { activeRationale.onCancel() },
                    title = {
                        Text(activeRationale.title, fontWeight = FontWeight.Bold)
                    },
                    text = {
                        Text(activeRationale.message)
                    },
                    confirmButton = {
                        TextButton(onClick = { activeRationale.onConfirm() }) {
                            Text("منح الإذن", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { activeRationale.onCancel() }) {
                            Text("إلغاء")
                        }
                    }
                )
            }

            if (showLocationDisclosureDialog) {
                AlertDialog(
                    onDismissRequest = { showLocationDisclosureDialog = false },
                    title = {
                        Text("📍 إذن الوصول إلى الموقع", fontWeight = FontWeight.Bold)
                    },
                    text = {
                        Text("يحتاج التطبيق للوصول إلى موقعك لعرض الخدمات والمتاجر القريبة منك، وتوفير التوجيه الملاحي الدقيق وحساب المسافات.")
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showLocationDisclosureDialog = false
                                permissionLauncher.launch(locationPermissions)
                            }
                        ) {
                            Text("متابعة", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showLocationDisclosureDialog = false }
                        ) {
                            Text("ليس الآن")
                        }
                    }
                )
            }

            LaunchedEffect(isInitialized) {
                if (!isInitialized) return@LaunchedEffect
                try {
                    val hasFine = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        viewModel.startLocationUpdates()
                    } else {
                        kotlinx.coroutines.delay(700L)
                        val prefs = context.getSharedPreferences("app_location_disclosure_prefs", Context.MODE_PRIVATE)
                        val alreadyAsked = prefs.getBoolean("has_prompted_location", false)
                        if (!alreadyAsked) {
                            prefs.edit().putBoolean("has_prompted_location", true).apply()
                            showLocationDisclosureDialog = true
                        }
                    }
                } catch (e: Exception) {
                    SafeLog.warnHandled("MainActivity", e)
                }
            }

            val hasLoadedRemoteSettings by viewModel.appState.hasLoadedRemoteSettings.collectAsStateWithLifecycle()
            val colors = remember(
                settingsState.activeThemeId,
                settingsState.customPrimaryHex,
                settingsState.customSecondaryHex,
                settingsState.customBackgroundHex,
                settingsState.customSurfaceHex,
                hasLoadedRemoteSettings
            ) {
                val effectiveSettings = if (hasLoadedRemoteSettings) {
                    settingsState
                } else {
                    com.example.utils.ThemeStartupCache.applyCachedTheme(context, settingsState)
                }
                resolveThemePalette(effectiveSettings)
            }
            val isDarkSurface = remember(colors.background) {
                androidx.core.graphics.ColorUtils.calculateLuminance(
                    android.graphics.Color.rgb(
                        (colors.background.red * 255).toInt(),
                        (colors.background.green * 255).toInt(),
                        (colors.background.blue * 255).toInt()
                    )
                ) < 0.5
            }
            LaunchedEffect(isDarkSurface) {
                val barStyle = if (isDarkSurface) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
            val navIntent by pendingNavigationIntent.collectAsStateWithLifecycle()

            LaunchedEffect(isInitialized, navIntent) {
                val activeIntent = navIntent
                if (isInitialized && activeIntent != null) {
                    try {
                        val openChatId = activeIntent.getStringExtra("openChatChannelId")
                        val openUrgentCode = activeIntent.getStringExtra("openUrgentRequestCode")
                        val navigateTo = activeIntent.getStringExtra("navigate_to")
                        val targetScreen = activeIntent.getStringExtra("target_screen")
                        val extraNavTarget = activeIntent.getStringExtra("EXTRA_NAV_TARGET")

                        when {
                            !openChatId.isNullOrBlank() -> {
                                viewModel.targetChatChannelId = openChatId
                                viewModel.navigateToScreen(AppScreens.CHAT_DIRECT)
                            }
                            !openUrgentCode.isNullOrBlank() -> {
                                viewModel.selectedRequestId = openUrgentCode
                                viewModel.navigateToScreen(AppScreens.URGENT_REQUEST_DETAILS)
                            }
                            extraNavTarget == "instant_requests" -> {
                                viewModel.navigateToScreen(AppScreens.INSTANT_REQUESTS_VIEW)
                            }
                            else -> {
                                val isAdmin = com.example.utils.AdminSecurityManager.isStaffRole(viewModel.adminRole.value)
                                ScreenRoutes.safeTarget(targetScreen ?: navigateTo ?: extraNavTarget, isAdmin)?.let { safe ->
                                    viewModel.navigateToScreen(safe)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        SafeLog.warnHandled("MainActivity", e)
                    } finally {
                        pendingNavigationIntent.value = null
                    }
                }
            }

            BackHandler {
                val handled = viewModel.goBack()
                if (!handled) {
                    val now = System.currentTimeMillis()
                    if (now - lastBackPressTime < 2000) {
                        finish()
                    } else {
                        lastBackPressTime = now
                        Toast.makeText(context, context.getString(R.string.toast_press_back_exit), Toast.LENGTH_SHORT).show()
                    }
                }
            }

            val appTypography = remember(settingsState.activeFontFamily) {
                com.example.ui.theme.buildAppTypography(settingsState.activeFontFamily)
            }

            MaterialTheme(
                colorScheme = colors.scheme,
                typography = appTypography
            ) {
                val isEn = currentLang == "en"
                com.example.ui.LocalizationProvider(langCode = currentLang) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = colors.background
                    ) {
                        if (!isInitialized) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.background),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 28.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(120.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "WAM",
                                            color = colors.scheme.onPrimary,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 34.sp,
                                            letterSpacing = 1.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(28.dp))

                                    Text(
                                        text = if (isEn) "All Yemen Services" else "كل خدمات اليمن",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 26.sp,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text(
                                        text = if (isEn) "Your comprehensive guide for services & navigation" else "دليلك الشامل لكل الخدمات والمهن",
                                        fontSize = 15.sp,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(32.dp))

                                    CircularProgressIndicator(
                                        color = colors.accent,
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp
                                    )

                                    Spacer(modifier = Modifier.height(28.dp))

                                    val splashMessage = if (settingsState.splashWelcomeMessage.isNotBlank()) {
                                        settingsState.splashWelcomeMessage
                                    } else if (isEn) {
                                        "Connecting service providers and businesses with customers across Yemen"
                                    } else {
                                        "منصة شاملة في اليمن تربط مقدمي الخدمات وأصحاب المهن بالمستخدمين فورياً"
                                    }
                                    Text(
                                        text = splashMessage,
                                        fontSize = 14.sp,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 22.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AppNavigator(viewModel = viewModel, themeColors = colors, permissionLauncher = permissionLauncher, locationPermissions = locationPermissions)

                                val trackingToken by viewModel.pendingTrackingToken.collectAsStateWithLifecycle()
                                trackingToken?.let { token ->
                                    TrackingViewerScreen(
                                        token = token,
                                        onClose = { viewModel.setPendingTrackingToken(null) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * 🔐 تهيئة Vault المالك والأدمن بشكل آمن عند التشغيل بالبصمات المشفرة
     */
    private fun initializeAdminVaultIfNeeded() {
        lifecycleScope.launch {
            try {
                com.example.utils.SecureAdminStorage.preseedVaultIfNeeded(this@MainActivity)
            } catch (e: Exception) {
                SafeLog.warnHandled("MainActivity", e)
            }
        }
    }

    private fun configureAppCheck(context: Context, intent: Intent?) {
        val tag = "AppCheckInit"
        val debugTokenExtra = "FIREBASE_APPCHECK_DEBUG_TOKEN"
        val debugStorePrefix = "com.google.firebase.appcheck.debug.store."
        val debugSecretKey = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
        try {
            if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
                com.google.firebase.FirebaseApp.initializeApp(context)
            }
            val debugToken = if (BuildConfig.DEBUG) intent?.getStringExtra(debugTokenExtra) else null
            if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
                val persistenceKey = com.google.firebase.FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$debugStorePrefix$persistenceKey",
                    Context.MODE_PRIVATE
                )
                prefs.edit()
                    .putString(debugSecretKey, debugToken)
                    .commit()
                SafeLog.debug(tag, "App Check debug secret persisted synchronously.")
            }
            if (MyApplication.isAppCheckInstalled) {
                return
            }
            val firebaseAppCheck = com.google.firebase.appcheck.FirebaseAppCheck.getInstance()
            if (BuildConfig.DEBUG) {
                val debugFactoryClass = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                val getInstanceMethod = debugFactoryClass.getMethod("getInstance")
                val factory = getInstanceMethod.invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
                firebaseAppCheck.installAppCheckProviderFactory(factory)
                MyApplication.isAppCheckInstalled = true
                SafeLog.debug(tag, "DebugAppCheckProviderFactory installed.")
            } else {
                firebaseAppCheck.installAppCheckProviderFactory(
                    com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory.getInstance()
                )
                MyApplication.isAppCheckInstalled = true
                SafeLog.debug(tag, "PlayIntegrityAppCheckProviderFactory installed.")
            }
        } catch (e: Throwable) {
            SafeLog.warnHandled(tag, e)
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // لا تفعل شيئاً - منع إعادة الإنشاء
    }
}
