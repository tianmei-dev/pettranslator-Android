package com.example.pettranslator

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.pettranslator.ui.navigation.VipPurchaseScreen
import com.example.pettranslator.ui.theme.PetTranslatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VipPurchaseScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun checkoutSelectionsAndAgreementGate() {
        rule.setContent {
            PetTranslatorTheme {
                VipPurchaseScreen(isVip = false, debugOverride = null, onBack = {}, onPrivacyPolicy = {})
            }
        }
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
        buy.assert(hasText("立即开通 ¥19.9"))

        month.performScrollTo().performClick().assertIsSelected()
        year.assertIsNotSelected()
        lifetime.assertIsNotSelected()
        buy.assert(hasText("立即开通 ¥6.9"))

        lifetime.performClick().assertIsSelected()
        month.assertIsNotSelected()
        year.assertIsNotSelected()
        buy.assert(hasText("立即开通 ¥39.9"))

        wechat.assertIsSelected()
        alipay.assertIsNotSelected().performScrollTo().performClick().assertIsSelected()
        wechat.assertIsNotSelected().performClick().assertIsSelected()
        alipay.assertIsNotSelected()

        agreement.assertIsOff()
        buy.performScrollTo().performClick()
        rule.onNodeWithText("请先阅读并同意会员服务协议和隐私政策").assertIsDisplayed()
        agreement.performScrollTo().performClick().assertIsOn()
        buy.performScrollTo().performClick()
        rule.onNodeWithText("支付功能暂未接入").assertIsDisplayed()
        rule.onNodeWithTag("vip_purchase").assertIsDisplayed()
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
                assertFalse("$price at ${width}dp", layout.hasVisualOverflow)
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
