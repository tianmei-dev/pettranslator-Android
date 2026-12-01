package com.example.pettranslator.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pettranslator.R
import kotlinx.coroutines.launch

private val VipInk = Color(0xFF55304D)
private val VipMuted = Color(0xFF705B73)
private val VipPink = Color(0xFFD92D70)
private val VipOutline = Color(0xFFF86CA8)
private val VipCard = RoundedCornerShape(16.dp)

private enum class VipPlan(val title: String, val price: String, val period: String, val icon: ImageVector) {
    Month("月会员", "¥6.9", "30天", Icons.Default.DateRange),
    Year("年会员", "¥19.9", "365天", Icons.Default.DateRange),
    Lifetime("永久会员", "¥39.9", "永久有效", Icons.Default.Star),
}

private enum class VipPayment(val title: String) {
    WeChat("微信支付"),
    Alipay("支付宝"),
}

@Composable
internal fun VipPurchaseScreen(
    isVip: Boolean,
    debugOverride: ((Boolean) -> Unit)?,
    onBack: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var plan by rememberSaveable { mutableStateOf(VipPlan.Year) }
    var payment by rememberSaveable { mutableStateOf(VipPayment.WeChat) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun showNotice(text: String) {
        snackbar.currentSnackbarData?.dismiss()
        scope.launch { snackbar.showSnackbar(text) }
    }

    Box(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFFC5DBFA), Color(0xFFFFDEEF), Color(0xFFEEF1FF), Color(0xFFFBE4F3))),
        ).testTag("vip_purchase"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color(0xFFFDF7FF).copy(alpha = .5f), size.width * .3f, Offset(size.width * .07f, size.height * .19f))
            drawCircle(Color(0xFFFDE8F6).copy(alpha = .72f), size.width * .24f, Offset(0f, size.height))
            drawCircle(Color(0xFFD6E6FD).copy(alpha = .74f), size.width * .31f, Offset(size.width, size.height * 1.04f))
        }
        Column(
            Modifier.fillMaxHeight().widthIn(max = 520.dp).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).testTag("vip_scroll")
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy((-18).dp),
        ) {
            VipHero(onBack)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 7.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xEEFFF6FA), Color(0xB3FFF9FD), Color(0x62FFF8FA))),
                        RoundedCornerShape(topStart = 29.dp, topEnd = 29.dp, bottomStart = 22.dp, bottomEnd = 22.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                VipHeading("会员权益", "👑")
                Spacer(Modifier.height(7.dp))
                VipBenefits()
                Spacer(Modifier.height(14.dp))
                VipHeading("选择套餐", "🎁")
                VipPlans(plan) { plan = it }
                Spacer(Modifier.height(14.dp))
                VipHeading("支付方式", "💳")
                Spacer(Modifier.height(7.dp))
                VipPaymentOptions(payment) { payment = it }
                Spacer(Modifier.height(14.dp))
                VipPurchaseButton(plan) {
                    showNotice(if (agreed) "支付功能暂未接入" else "请先阅读并同意会员服务协议和隐私政策")
                }
                Text("非自动续费，到期不自动扣费", Modifier.fillMaxWidth().padding(top = 5.dp),
                    color = VipMuted, fontSize = 12.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
                VipAgreement(agreed, { agreed = it }, onPrivacyPolicy) {
                    showNotice("会员服务协议待接入")
                }
                Text("本应用不提倡未成年人付费，未成年用户需在监护人同意下使用相关服务。",
                    Modifier.fillMaxWidth(), color = VipMuted, fontSize = 11.sp, lineHeight = 16.sp,
                    textAlign = TextAlign.Center)
                if (debugOverride != null) {
                    Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("模拟 VIP（开发测试）", color = VipMuted, fontSize = 11.sp, modifier = Modifier.padding(end = 8.dp))
                        Switch(checked = isVip, onCheckedChange = debugOverride,
                            modifier = Modifier.semantics { contentDescription = "模拟 VIP（开发测试）" }.testTag("vip_debug"))
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp))
    }
}

@Composable
private fun VipHeading(title: String, symbol: String) {
    Row(Modifier.padding(start = 2.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(symbol, fontSize = 17.sp, lineHeight = 23.sp)
        Text(title, color = VipInk, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
        Canvas(Modifier.size(12.dp)) {
            val color = Color(0xFFF49AB9)
            drawLine(color, Offset(size.width * .16f, size.height * .45f),
                Offset(size.width * .29f, size.height * .08f), 2.dp.toPx())
            drawLine(color, Offset(size.width * .40f, size.height * .63f),
                Offset(size.width * .84f, size.height * .42f), 2.dp.toPx())
        }
    }
}

@Composable
private fun VipPlans(selected: VipPlan, onSelect: (VipPlan) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (plan in VipPlan.entries) {
            val active = selected == plan
            Box(Modifier.weight(1f)) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 11.dp)
                        .shadow(if (active) 5.dp else 2.dp, VipCard).clip(VipCard)
                        .background(Brush.verticalGradient(
                            if (active) listOf(Color(0xFFFFEAF5), Color(0xFFFFDDF0))
                            else listOf(Color(0xFFFFF9FD), Color(0xFFFDF0FA)),
                        ))
                        .border(if (active) 1.5.dp else 1.dp, if (active) VipOutline else Color(0xFFF6DDED), VipCard)
                        .selectable(active, role = Role.RadioButton, onClick = { onSelect(plan) })
                        .testTag("vip_plan_${plan.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        val tint = Color(0xFFEBA7D7).copy(alpha = if (active) .3f else .19f)
                        drawCircle(tint, 13.dp.toPx(), Offset(9.dp.toPx(), size.height - 6.dp.toPx()))
                        drawCircle(tint, 10.dp.toPx(), Offset(21.dp.toPx(), size.height))
                        drawCircle(tint, 14.dp.toPx(), Offset(size.width - 9.dp.toPx(), size.height))
                    }
                    Column(Modifier.fillMaxWidth().heightIn(min = 94.dp).padding(horizontal = 3.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(plan.icon, contentDescription = null, tint = if (active) VipOutline else Color(0xFFE58EC8),
                            modifier = Modifier.size(21.dp))
                        Text(plan.title, color = VipInk, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center)
                        Text(plan.price, color = VipPink, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center)
                        Text(plan.period, color = VipMuted, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                    }
                }
                if (plan == VipPlan.Year) {
                    Text("👑 推荐", Modifier.align(Alignment.TopEnd)
                        .clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFFFA75E), Color(0xFFF56B62))))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                        color = Color.White, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VipPaymentOptions(selected: VipPayment, onSelect: (VipPayment) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (payment in VipPayment.entries) {
            val active = selected == payment
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape)
                    .background(if (active) Color(0xFFFFE7F2) else Color(0xBFFFFFFF))
                    .border(if (active) 1.5.dp else 1.dp, if (active) VipOutline else Color(0xFFDED2EC), CircleShape)
                    .selectable(active, role = Role.RadioButton, onClick = { onSelect(payment) })
                    .testTag("vip_payment_${payment.name.lowercase()}")
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(end = 19.dp).align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (payment == VipPayment.WeChat) {
                        Image(painterResource(R.drawable.vip_wechat_pay), payment.title,
                            Modifier.width(84.dp).height(27.dp), contentScale = ContentScale.Fit)
                    } else {
                        Image(painterResource(R.drawable.vip_alipay), null, Modifier.size(23.dp), contentScale = ContentScale.Fit)
                        Text(payment.title, color = VipInk, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (active) {
                    Icon(Icons.Default.Check, null, Modifier.align(Alignment.CenterEnd).size(17.dp)
                        .background(VipOutline, CircleShape).padding(2.dp), tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun VipPurchaseButton(plan: VipPlan, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().shadow(5.dp, CircleShape).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFFFF93C0), Color(0xFFF460A4), Color(0xFFB77ADB))))
            .border(1.dp, Color(0xB3FFFFFF), CircleShape).clickable(role = Role.Button, onClick = onClick)
            .testTag("vip_buy").padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("👑", fontSize = 21.sp, lineHeight = 27.sp)
        Text("立即开通 ${plan.price}", color = Color.White, fontSize = 21.sp, lineHeight = 27.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun VipAgreement(
    agreed: Boolean,
    onAgreementChange: (Boolean) -> Unit,
    onPrivacyPolicy: () -> Unit,
    onMemberAgreement: () -> Unit,
) {
    val linkStyle = TextLinkStyles(style = SpanStyle(color = VipPink, textDecoration = TextDecoration.Underline))
    val label = buildAnnotatedString {
        append("我已阅读并同意")
        withLink(LinkAnnotation.Clickable("vip_member_agreement", linkStyle) { onMemberAgreement() }) {
            append("《会员服务协议》")
        }
        append("和")
        withLink(LinkAnnotation.Clickable("vip_privacy_policy", linkStyle) { onPrivacyPolicy() }) {
            append("《隐私政策》")
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(agreed, onAgreementChange, modifier = Modifier.testTag("vip_agreement").semantics {
            contentDescription = "同意会员服务协议和隐私政策"
        }, colors = CheckboxDefaults.colors(checkedColor = VipOutline, uncheckedColor = VipMuted))
        Text(label, Modifier.weight(1f, fill = false), color = VipInk, fontSize = 11.sp, lineHeight = 16.sp)
    }
}
