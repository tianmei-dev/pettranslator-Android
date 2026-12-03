package com.example.pettranslator

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pettranslator.core.FeatureAccessManager
import com.example.pettranslator.domain.PetPreferences
import com.example.pettranslator.domain.PetType
import com.example.pettranslator.privacy.PrivacyGate
import com.example.pettranslator.ui.navigation.PetTranslatorApp
import com.example.pettranslator.ui.navigation.VipPurchaseScreen
import com.example.pettranslator.ui.theme.PetTranslatorTheme
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class VipPurchaseScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun prepareWindow() {
        wakeTestDevice()
        rule.runOnIdle {
            rule.activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            )
        }
    }

    @Test fun checkoutSelectionsAndAgreementGate() {
        val previouslyGranted = PrivacyGate.isGranted()
        PrivacyGate.allow()
        try {
            val preferences = object : PetPreferences {
                override val petType = MutableStateFlow(PetType.Cat)
                override suspend fun setPetType(type: PetType) { petType.value = type }
            }
            rule.setContent {
                PetTranslatorTheme {
                    // Simulate exhausted access for the route check without touching free-use storage.
                    PetTranslatorApp(preferences, featureAccess = FeatureAccessManager { false })
                }
            }
            rule.onNodeWithText("我的").performClick()
            rule.onNode(hasText("开通会员") and hasClickAction()).performScrollTo().performClick()
            rule.onNodeWithTag("vip_purchase").assertIsDisplayed()
            rule.onNodeWithTag("vip_back").assertIsDisplayed()
            rule.onNodeWithTag("vip_hero_image").assertIsDisplayed()

            val upper = rule.onNodeWithTag("vip_scroll")
            val footer = rule.onNodeWithTag("vip_fixed_purchase")
            val hero = rule.onNodeWithTag("vip_hero_image")
            val month = rule.onNodeWithTag("vip_plan_month")
            val year = rule.onNodeWithTag("vip_plan_year")
            val lifetime = rule.onNodeWithTag("vip_plan_lifetime")
            val wechat = rule.onNodeWithTag("vip_payment_wechat")
            val alipay = rule.onNodeWithTag("vip_payment_alipay")
            val agreement = rule.onNodeWithTag("vip_agreement")
            val buy = rule.onNodeWithTag("vip_buy")

            year.assertIsSelected()
            month.assertIsNotSelected()
            lifetime.assertIsNotSelected()
            wechat.assertIsSelected()
            alipay.assertIsNotSelected()
            agreement.assertIsOff()
            buy.assertIsDisplayed().assert(hasText("立即开通 ¥19.9"))
            val originalBuy = buy.getUnclippedBoundsInRoot()
            val originalFooter = footer.getUnclippedBoundsInRoot()
            val originalScroll = upper.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            assertEquals("Initial illustration is at the top", 0f, originalScroll.value(), 0f)
            captureInitialScreen()
            val initialViewport = upper.getUnclippedBoundsInRoot()
            for ((name, item) in listOf(
                "Hero" to hero, "Monthly plan" to month, "Annual plan" to year, "Lifetime plan" to lifetime,
                "WeChat Pay" to wechat, "Alipay" to alipay,
            )) {
                assertFullyInside(name, item, initialViewport)
            }
            for ((name, item) in listOf(
                "Buy button" to buy, "Agreement checkbox" to agreement,
                "Agreement text" to rule.onNodeWithText("我已阅读并同意", substring = true, useUnmergedTree = true),
                "Renewal notice" to rule.onNodeWithText("非自动续费，到期不自动扣费"),
                "Minor notice" to rule.onNodeWithText("本应用不提倡未成年人付费，未成年用户需在监护人同意下使用相关服务。"),
            )) {
                assertFullyInside(name, item, originalFooter)
            }
            assertTrue("Upper viewport and footer do not overlap", initialViewport.bottom <= originalFooter.top)
            Log.i("C22Vip", "PASS initial layout, full artwork/plans/payments/footer, annual price, WeChat, unchecked agreement")

            month.performScrollTo().performClick().assertIsSelected()
            year.assertIsNotSelected()
            lifetime.assertIsNotSelected()
            buy.assert(hasText("立即开通 ¥6.9"))

            lifetime.performScrollTo().performClick().assertIsSelected()
            month.assertIsNotSelected()
            year.assertIsNotSelected()
            buy.assert(hasText("立即开通 ¥39.9"))

            alipay.performScrollTo().performClick().assertIsSelected()
            wechat.assertIsNotSelected().performScrollTo().performClick().assertIsSelected()
            alipay.assertIsNotSelected()
            val scrolled = upper.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            if (scrolled.maxValue() > 0f) {
                val beforeScroll = scrolled.value()
                val delta = if (beforeScroll < scrolled.maxValue()) scrolled.maxValue() - beforeScroll else -beforeScroll
                upper.performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
                    assertTrue("Upper viewport accepts scrolling", scrollBy(0f, delta))
                }
                rule.waitUntil { scrolled.value() != beforeScroll }
            }
            assertEquals("Footer stays fixed while selecting plans/payment", originalFooter, footer.getUnclippedBoundsInRoot())
            assertEquals("CTA stays fixed while selecting plans/payment", originalBuy, buy.getUnclippedBoundsInRoot())
            Log.i("C22Vip", "PASS plan prices and exclusive payment; upper scroll=${scrolled.value()}/${scrolled.maxValue()}")

            rule.onNodeWithText("非自动续费，到期不自动扣费").performScrollTo().assertIsDisplayed()
            rule.onNodeWithText("本应用不提倡未成年人付费，未成年用户需在监护人同意下使用相关服务。")
                .performScrollTo().assertIsDisplayed()
            buy.performScrollTo().performClick()
            rule.onNodeWithText("请先阅读并同意会员服务协议和隐私政策").assertIsDisplayed()
            agreement.performScrollTo().performClick().assertIsOn()
            buy.performScrollTo().performClick()
            rule.onNodeWithText("请先登录微信账号后再开通会员").assertIsDisplayed()
            rule.onNodeWithTag("vip_purchase").assertIsDisplayed()
            Log.i("C22Vip", "PASS agreement gate and login-required purchase notice")

            tapAgreementLink("vip_member_agreement", "《会员服务协议》")
            rule.onNodeWithText("会员服务协议待接入").assertIsDisplayed()
            tapAgreementLink("vip_privacy_policy", "《隐私政策》")
            rule.onNodeWithTag("legal_document_screen").assertIsDisplayed()
            rule.onNodeWithText("隐私政策").assertIsDisplayed()
            rule.onNodeWithTag("profile_detail_back").performClick()
            rule.onNodeWithTag("vip_purchase").assertIsDisplayed()
            rule.onNodeWithTag("vip_back").performScrollTo().performClick()
            rule.onNodeWithTag("profile_viewport").assertIsDisplayed()
            Log.i("C22Vip", "PASS both agreement links and return to Profile")

            rule.onNodeWithText("首页").performClick()
            rule.onNodeWithTag("home_record").assertIsEnabled().performClick()
            rule.onNodeWithTag("vip_purchase").assertIsDisplayed()
            rule.onNodeWithTag("vip_back").performClick()
            rule.onNodeWithTag("home_record").assertIsDisplayed()
            Log.i("C22Vip", "PASS exhausted-access VIP interception and return to Home")
        } finally {
            if (!previouslyGranted) PrivacyGate.block()
        }
    }

    private fun assertFullyInside(name: String, item: SemanticsNodeInteraction, viewport: DpRect) {
        val bounds = item.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("$name bounds $bounds must fit fully inside $viewport",
            bounds.left >= viewport.left && bounds.right <= viewport.right &&
                bounds.top >= viewport.top && bounds.bottom <= viewport.bottom)
    }

    private fun tapAgreementLink(tag: String, label: String) {
        val text = rule.onNodeWithText("我已阅读并同意", substring = true, useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val annotated = text.fetchSemanticsNode().config[SemanticsProperties.Text].single()
        val links = annotated.getLinkAnnotations(0, annotated.length)
        assertEquals(setOf("vip_member_agreement", "vip_privacy_policy"),
            links.map { (it.item as LinkAnnotation.Clickable).tag }.toSet())
        val range = links.single { (it.item as LinkAnnotation.Clickable).tag == tag }
        assertEquals(label, annotated.text.substring(range.start, range.end))
        val layouts = mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val tap = layouts.single().getBoundingBox(range.start + 1).center
        text.performTouchInput { click(tap) }
    }

    private fun captureInitialScreen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val folder = File(checkNotNull(context.getExternalFilesDir(null)), "c22-vip")
        check(folder.isDirectory || folder.mkdirs())
        rule.waitForIdle()
        instrumentation.waitForIdleSync()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(folder, "vip-top.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            Log.i("C22Vip", "screenshot=vip-top.png ${bitmap.width}x${bitmap.height}")
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun pricesAndPaymentCardsFitScrollablePhoneWidths() {
        val viewportWidth = mutableIntStateOf(360)
        rule.setContent {
            BoxWithConstraints {
                val width = viewportWidth.intValue
                val density = minOf(LocalDensity.current.density,
                    constraints.maxWidth.toFloat() / width, constraints.maxHeight.toFloat() / 720)
                CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
                    key(width) {
                        Box(Modifier.size(width.dp, 720.dp)) {
                            PetTranslatorTheme {
                                VipPurchaseScreen(isVip = false, debugOverride = null, onBack = {}, onPrivacyPolicy = {})
                            }
                        }
                    }
                }
            }
        }

        for (width in listOf(360, 393, 412)) {
            rule.runOnIdle { viewportWidth.intValue = width }
            rule.onNodeWithTag("vip_hero_image").assertIsDisplayed()
            rule.onNodeWithTag("vip_plan_month").performScrollTo()
            for (price in listOf("¥6.9", "¥19.9", "¥39.9")) {
                val results = mutableListOf<TextLayoutResult>()
                rule.onNodeWithText(price, useUnmergedTree = true).assertIsDisplayed()
                    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
                val layout = results.single()
                assertEquals("$price at ${width}dp", 1, layout.lineCount)
                assertFalse(
                    "$price at ${width}dp: layout=${layout.size}, widthOverflow=${layout.didOverflowWidth}, " +
                        "heightOverflow=${layout.didOverflowHeight}, constraints=${layout.layoutInput.constraints}",
                    layout.hasVisualOverflow,
                )
            }
            val viewport = rule.onNodeWithTag("vip_scroll").getUnclippedBoundsInRoot()
            val wechat = rule.onNodeWithTag("vip_payment_wechat").performScrollTo().assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            val alipay = rule.onNodeWithTag("vip_payment_alipay").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("Payment buttons fit at ${width}dp",
                wechat.left >= viewport.left && wechat.right <= alipay.left && alipay.right <= viewport.right)
            rule.onNodeWithTag("vip_agreement").performScrollTo().assertIsDisplayed()
            rule.onNodeWithText("本应用不提倡未成年人付费，未成年用户需在监护人同意下使用相关服务。")
                .performScrollTo().assertIsDisplayed()
        }
    }
}
