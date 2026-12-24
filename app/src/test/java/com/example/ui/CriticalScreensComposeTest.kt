package com.example.ui

import android.app.Application
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import com.example.data.StoreEntity
import com.example.ui.screens.admin.AdminSecureLoginScreen
import com.example.ui.screens.admin.PasswordEntityCard
import com.example.ui.screens.entities.ProfileEditPhotosDialog
import com.example.ui.screens.register.forms.UnifiedRegistrationForm
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodels.AdminViewModel
import com.example.utils.VisualThemePalette
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class CriticalScreensComposeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private lateinit var testTheme: VisualThemePalette

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        testTheme = VisualThemePalette(
            activeId = "TEST",
            primary = Color(0xFF0D9488),
            secondary = Color(0xFF115E59),
            background = Color(0xFF0F172A),
            surface = Color(0xFF1E293B),
            textPrimary = Color.White,
            textSecondary = Color(0xFF94A3B8),
            accent = Color(0xFFF59E0B),
            gradientBrush = Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B))),
            scheme = darkColorScheme()
        )
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    // =========================================================================
    // 1. PasswordEntityCard: Real Honest Failure & Success Behavior
    // =========================================================================

    @Test
    fun `password entity card preserves typed password on failure and clears only on success`() {
        val capturedCalls = mutableListOf<Pair<String, (Boolean) -> Unit>>()

        composeTestRule.setContent {
            MyApplicationTheme {
                PasswordEntityCard(
                    name = "اليسري للبهارات",
                    phone = "770111666",
                    category = "محلات ومراكز تجارية",
                    password = null,
                    onResetPassword = { newPass, onDone ->
                        capturedCalls.add(newPass to onDone)
                    },
                    context = application
                )
            }
        }
        composeTestRule.waitForIdle()

        // Blank submit must NOT invoke backend reset callback
        composeTestRule.onNodeWithText("تحديث 🔒").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Blank password must not trigger reset", capturedCalls.isEmpty())

        // Enter password and submit
        val field = composeTestRule.onNode(hasSetTextAction())
        field.performTextInput("Strong@2026")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("تحديث 🔒").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, capturedCalls.size)
        assertEquals("Strong@2026", capturedCalls[0].first)

        // Button should be disabled while request is in flight
        composeTestRule.onNode(isNotEnabled()).assertExists()

        // Simulate Firestore failure -> field MUST retain typed password and re-enable button
        composeTestRule.runOnUiThread { capturedCalls[0].second(false) }
        composeTestRule.waitForIdle()

        // Reveal masked password to verify the raw text was retained (and verify visibility toggle!)
        composeTestRule.onNodeWithContentDescription("إظهار").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString("Strong@2026")
            )
        ).assertExists()
        composeTestRule.onNodeWithText("تحديث 🔒").assertIsEnabled()

        // Retry and simulate Firestore success -> field MUST clear to empty
        composeTestRule.onNodeWithText("تحديث 🔒").performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, capturedCalls.size)

        composeTestRule.runOnUiThread { capturedCalls[1].second(true) }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString("")
            )
        ).assertExists()
        composeTestRule.onNodeWithText("تحديث 🔒").assertIsEnabled()
    }

    // =========================================================================
    // 2. UnifiedRegistrationForm: Store, Provider & Job Seeker Interactive Checks
    // =========================================================================

    @Test
    fun `store registration form validates empty submit and displays external reset error`() {
        val resetSignal = mutableIntStateOf(0)
        val externalError = mutableStateOf<String?>(null)
        var submitCount = 0

        composeTestRule.setContent {
            MyApplicationTheme {
                UnifiedRegistrationForm(
                    role = "STORE",
                    themeColors = testTheme,
                    submissionResetSignal = resetSignal.intValue,
                    externalError = externalError.value,
                    onRegistrationSuccess = { submitCount++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Store-specific field exists
        composeTestRule.onNodeWithText("اسم المتجر *").assertExists()

        // Submit empty form -> shows Arabic validation banner and blocks submit
        composeTestRule.onNodeWithText("إرسال طلب التسجيل للأدمن 🚀")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, submitCount)
        composeTestRule.onNodeWithText("⚠️ يرجى تعبئة الاسم الثلاثي كاملاً")
            .performScrollTo()
            .assertIsDisplayed()

        // Simulate backend rejection resetting spinner and surfacing error
        composeTestRule.runOnUiThread {
            externalError.value = "تعذر الاتصال بالسيرفر، حاول مجدداً"
            resetSignal.intValue = 1
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("⚠️ تعذر الاتصال بالسيرفر، حاول مجدداً")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("إرسال طلب التسجيل للأدمن 🚀")
            .performScrollTo()
            .assertIsEnabled()
    }

    @Test
    fun `provider registration form blocks submission when GPS location is missing`() {
        var submitCount = 0

        composeTestRule.setContent {
            MyApplicationTheme {
                UnifiedRegistrationForm(
                    role = "PROVIDER",
                    themeColors = testTheme,
                    onRegistrationSuccess = { submitCount++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        val inputs = composeTestRule.onAllNodes(hasSetTextAction())
        // 0: fullName, 1: phone, 2: password, 3: confirmPassword, 4: specialization, 5: experience, 6: city(readOnly), 7: address
        inputs[0].performScrollTo().performTextInput("محمد علي الأحمدي")
        inputs[1].performScrollTo().performTextInput("771234567")
        inputs[2].performScrollTo().performTextInput("Abc12345")
        inputs[3].performScrollTo().performTextInput("Abc12345")
        inputs[4].performScrollTo().performTextInput("كهربائي منازل")
        composeTestRule.onNodeWithText("الحي والعنوان *").performScrollTo().performTextInput("شارع الستين")

        composeTestRule.onNodeWithText("إرسال طلب التسجيل للأدمن 🚀")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, submitCount)
        composeTestRule.onNodeWithText("⚠️ يرجى تحديد الموقع الجغرافي (GPS) أو اختياره من الخريطة لضمان ظهورك للعملاء القريبين")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `job seeker registration form renders qualification field and validates blank submit`() {
        var submitCount = 0

        composeTestRule.setContent {
            MyApplicationTheme {
                UnifiedRegistrationForm(
                    role = "JOB_SEEKER",
                    themeColors = testTheme,
                    onRegistrationSuccess = { submitCount++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("استمارة المتقدم للوظائف (باحث عن عمل)").assertIsDisplayed()
        composeTestRule.onNodeWithText("المؤهل العلمي / التخصص الأكاديمي *")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithText("إرسال طلب التسجيل للأدمن 🚀")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, submitCount)
        composeTestRule.onNodeWithText("⚠️ يرجى تعبئة الاسم الثلاثي كاملاً")
            .performScrollTo()
            .assertIsDisplayed()
    }

    // =========================================================================
    // 3. AdminSecureLoginScreen: Owner Login Loading Text, Failure & Success
    // =========================================================================

    @Test
    fun `admin secure login screen shows loading text on owner submit and handles failure then success`() {
        val mockMainVm = mockk<MainViewModel>(relaxed = true)
        val mockAdminVm = mockk<AdminViewModel>(relaxed = true)
        every { mockMainVm.adminViewModel } returns mockAdminVm

        val loginCallbacks = mutableListOf<(Boolean, String?) -> Unit>()
        every {
            mockAdminVm.loginOwnerSecure(any(), any(), any(), any())
        } answers {
            loginCallbacks.add(arg(3))
        }

        var authenticatedRole: String? = null
        var authenticatedTab: String? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                AdminSecureLoginScreen(
                    viewModel = mockMainVm,
                    themeColors = testTheme,
                    context = application,
                    onAuthenticated = { role, tab ->
                        authenticatedRole = role
                        authenticatedTab = tab
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Owner tab
        composeTestRule.onNodeWithText("👑 مالك").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Initially disabled while inputs are empty
        composeTestRule.onNodeWithText("تسجيل الدخول الآمن").performScrollTo().assertIsNotEnabled()

        // Type credentials
        composeTestRule.onNodeWithText("البريد الإلكتروني").performScrollTo().performTextInput("mah73646@gmail.com")
        composeTestRule.onNodeWithText("كلمة المرور").performScrollTo().performTextInput("OwnerPass123!")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("تسجيل الدخول الآمن").performScrollTo().assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        // Must show clear Arabic loading text (never a blank button!)
        assertEquals(1, loginCallbacks.size)
        composeTestRule.onNodeWithText("جاري التحقق والدخول...").performScrollTo().assertIsDisplayed()

        // Simulate failure -> shows real error banner and restores button
        composeTestRule.runOnUiThread {
            loginCallbacks[0](false, "كلمة المرور غير صحيحة")
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("كلمة المرور غير صحيحة").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("تسجيل الدخول الآمن").performScrollTo().assertIsEnabled()
        assertNull(authenticatedRole)

        // Retry and simulate success -> navigates to OWNER / BACKDOOR
        composeTestRule.onNodeWithText("تسجيل الدخول الآمن").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, loginCallbacks.size)

        composeTestRule.runOnUiThread {
            loginCallbacks[1](true, null)
        }
        composeTestRule.waitForIdle()

        assertEquals("OWNER", authenticatedRole)
        assertEquals("BACKDOOR", authenticatedTab)
    }

    // =========================================================================
    // 4. ProfileEditPhotosDialog: Save Stays Open on Failure, Dismisses on Success
    // =========================================================================

    @Test
    fun `profile edit photos dialog stays open on save failure and dismisses on save success`() {
        mockkStatic("com.example.ui.MainViewModelAuthDelegatesKt")
        val mockMainVm = mockk<MainViewModel>(relaxed = true)
        val saveCallbacks = mutableListOf<(Boolean, String?) -> Unit>()
        var capturedProfileUrl: String? = null
        var capturedCoverUrl: String? = null

        every {
            mockMainVm.updateEntityImages(
                collection = any(),
                id = any(),
                profileImg = any(),
                coverImg = any(),
                onResult = any()
            )
        } answers {
            capturedProfileUrl = arg(3)
            capturedCoverUrl = arg(4)
            saveCallbacks.add(arg(5))
        }

        var dismissed = false
        val store = StoreEntity(
            id = "store_1",
            name = "اليسري للبهارات",
            logoImage = "https://ik.imagekit.io/alyemenservices/avatars/logo.webp",
            coverImage = "https://ik.imagekit.io/alyemenservices/covers/banner.webp"
        )

        try {
            composeTestRule.setContent {
                MyApplicationTheme {
                    ProfileEditPhotosDialog(
                        entityId = "store_1",
                        collectionName = "stores",
                        provider = null,
                        store = store,
                        property = null,
                        context = application,
                        viewModel = mockMainVm,
                        themeColors = testTheme,
                        onDismiss = { dismissed = true }
                    )
                }
            }
            composeTestRule.waitForIdle()

            // First click -> failure keeps dialog open and re-enables save button
            composeTestRule.onNodeWithText("حفظ 💾").assertIsDisplayed().performClick()
            composeTestRule.waitForIdle()

            assertEquals(1, saveCallbacks.size)
            assertEquals("https://ik.imagekit.io/alyemenservices/avatars/logo.webp", capturedProfileUrl)
            assertEquals("https://ik.imagekit.io/alyemenservices/covers/banner.webp", capturedCoverUrl)

            composeTestRule.runOnUiThread {
                saveCallbacks[0](false, "صلاحيات مرفوضة: تحقق من توثيق البريد")
            }
            composeTestRule.waitForIdle()

            assertFalse("Dialog must NOT dismiss when Firestore save fails", dismissed)
            composeTestRule.onNodeWithText("حفظ 💾").assertIsEnabled()

            // Second click -> success dismisses dialog cleanly
            composeTestRule.onNodeWithText("حفظ 💾").performClick()
            composeTestRule.waitForIdle()
            assertEquals(2, saveCallbacks.size)

            composeTestRule.runOnUiThread {
                saveCallbacks[1](true, null)
            }
            composeTestRule.waitForIdle()

            assertTrue("Dialog should dismiss after confirmed Firestore save", dismissed)
        } finally {
            unmockkStatic("com.example.ui.MainViewModelAuthDelegatesKt")
        }
    }

    @Test
    fun `tabProductsServices renders populated product card with price availability and actions`() {
        var editedItem: com.example.domain.entities.ProductItemEntity? = null
        var toggledTo: Boolean? = null
        val sampleProduct = com.example.domain.entities.ProductItemEntity(
            id = "prod_1",
            ownerId = "store_1",
            title = "بهارات مشكلة يمنية",
            description = "خلطة بهارات طازجة مطحونة",
            priceYer = 2000.0,
            category = "توابل",
            isAvailable = true,
            isOffer = true,
            discountPercent = 10
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                com.example.ui.screens.dashboard.TabProductsServices(
                    products = listOf(sampleProduct),
                    titleLabel = "كتالوج المنتجات والمخزون",
                    addButtonLabel = "إضافة منتج جديد 📦",
                    themeColors = testTheme,
                    onAddProduct = { _, _, _, _ -> },
                    onDeleteProduct = { },
                    onUpdateProduct = { updated ->
                        editedItem = updated
                        toggledTo = updated.isAvailable
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("كتالوج المنتجات والمخزون (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("إضافة منتج جديد 📦").assertIsDisplayed()
        composeTestRule.onNodeWithText("بهارات مشكلة يمنية").assertIsDisplayed()
        composeTestRule.onNodeWithText("2000 ر.ي").assertIsDisplayed()
        composeTestRule.onNodeWithText("متوفر ✓").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals("prod_1", editedItem?.id)
        assertEquals(false, toggledTo)
        composeTestRule.onNodeWithContentDescription("تعديل").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("حذف").assertIsDisplayed()
    }
}

