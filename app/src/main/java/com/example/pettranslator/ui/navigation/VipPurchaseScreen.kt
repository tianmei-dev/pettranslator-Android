package com.example.pettranslator.ui.navigation

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.pettranslator.R
import com.example.pettranslator.data.membership.MembershipPlanCodes
import com.example.pettranslator.data.payment.VipPurchaseCoordinator
import com.example.pettranslator.data.payment.VipPurchaseUiEvent
import com.example.pettranslator.ui.theme.Blush
import com.example.pettranslator.ui.theme.Blue
import com.example.pettranslator.ui.theme.Ink
import com.example.pettranslator.ui.theme.Mist
import com.example.pettranslator.ui.theme.Muted
import com.example.pettranslator.ui.theme.Pink
import kotlinx.coroutines.launch

private val VipInk = Ink
private val VipMuted = Muted
private val VipPink = Color(0xFFA04879)
private val VipOutline = Color(0xFFB46B98)
private val VipSelectedBorder = Color(0xFFF39AC3)
private val VipShadow = Color(0xFF9B8CB5).copy(alpha = .30f)
private val VipCard = RoundedCornerShape(18.dp)

/**
 * Client-owned VIP catalog. Prices/period match production pet_translator plans;
 * display stays local; server plans are only used for pre-order consistency checks.
 */
private enum class VipPlan(
    val planCode: String,
    val title: String,
    val price: String,
    val period: String,
    val priceFen: Int,
) {
    Month(MembershipPlanCodes.MONTHLY, "月会员", "¥6.9", "30天", 690),
    Year(MembershipPlanCodes.YEARLY, "年会员", "¥19.9", "365天", 1990),
    Lifetime(MembershipPlanCodes.LIFETIME, "永久会员", "¥39.9", "永久有效", 3990),
}

private enum class VipPayment(val title: String, val apiValue: String) {
    WeChat("微信支付", "WECHAT_PAY"),
    Alipay("支付宝", "ALIPAY"),
}

@Composable
internal fun VipPurchaseScreen(
    isVip: Boolean,
    debugOverride: ((Boolean) -> Unit)?,
    onBack: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    purchaseCoordinator: VipPurchaseCoordinator? = null,
    modifier: Modifier = Modifier,
) {
    var plan by rememberSaveable { mutableStateOf(VipPlan.Year) }
    var payment by rememberSaveable { mutableStateOf(VipPayment.WeChat) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val artwork = painterResource(R.drawable.vip_pets)
    val artworkSize = artwork.intrinsicSize
    val artworkAspectRatio = artworkSize.width / artworkSize.height
    fun showNotice(text: String) {
        snackbar.currentSnackbarData?.dismiss()
        scope.launch { snackbar.showSnackbar(text) }
    }

    DisposableEffect(lifecycleOwner, purchaseCoordinator) {
        val coordinator = purchaseCoordinator
        if (coordinator == null) {
            return@DisposableEffect onDispose { }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> coordinator.onVisibilityChanged(true)
                Lifecycle.Event.ON_PAUSE -> coordinator.onVisibilityChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        coordinator.onVisibilityChanged(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            coordinator.onVisibilityChanged(false)
        }
    }

    LaunchedEffect(purchaseCoordinator) {
        val coordinator = purchaseCoordinator ?: return@LaunchedEffect
        coordinator.events.collect { event ->
            when (event) {
                is VipPurchaseUiEvent.Notice -> showNotice(event.message)
                is VipPurchaseUiEvent.OpenCashier -> {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(event.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }.onFailure {
                        showNotice("无法打开收银台")
                    }
                }
            }
        }
    }

    Box(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to Mist, .54f to Color(0xFFF4EEF9), 1f to Blush,
            ),
        ).testTag("vip_purchase"),
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(Modifier.widthIn(max = 560.dp).fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // Cap the footer on short windows so both independent scroll areas remain usable.
            val footerMaxHeight = maxHeight * .60f
            Column(Modifier.fillMaxSize()) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    // Short screens scroll without reducing the artwork or the minimum card size.
                    val panelMinHeight = (maxHeight - maxWidth / artworkAspectRatio).coerceAtLeast(0.dp)
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("vip_scroll")) {
                        VipHero(artwork, artworkAspectRatio, onBack)
                        VipOptions(plan, { plan = it }, payment, { payment = it }, panelMinHeight)
                        if (debugOverride != null) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("模拟 VIP（开发测试）", color = VipMuted, fontSize = 11.sp,
                                    modifier = Modifier.padding(end = 8.dp))
                                Switch(checked = isVip, onCheckedChange = debugOverride,
                                    modifier = Modifier.semantics {
                                        contentDescription = "模拟 VIP（开发测试）"
                                    }.testTag("vip_debug"))
                            }
                        }
                    }
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(horizontal = 10.dp))
                }
                Column(
                    Modifier.fillMaxWidth()
                        .heightIn(max = footerMaxHeight)
                        .background(Brush.verticalGradient(listOf(Color(0xFAFAF4FC), Blush)))
                        .verticalScroll(rememberScrollState()).testTag("vip_fixed_purchase")
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    VipPurchaseButton(plan) {
                        val coordinator = purchaseCoordinator
                        if (coordinator == null) {
                            showNotice(
                                if (agreed) "请先登录微信账号后再开通会员"
                                else "请先阅读并同意会员服务协议和隐私政策",
                            )
                        } else {
                            coordinator.requestPurchase(
                                planCode = plan.planCode,
                                payChannel = payment.apiValue,
                                agreementAccepted = agreed,
                            )
                        }
                    }
                    VipAgreement(agreed, { agreed = it }, onPrivacyPolicy) {
                        showNotice("会员服务协议待接入")
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HorizontalDivider(Modifier.width(14.dp), color = VipMuted.copy(alpha = .42f))
                        Text("非自动续费，到期不自动扣费", Modifier.weight(1f, fill = false),
                            color = VipMuted, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Medium)
                        HorizontalDivider(Modifier.width(14.dp), color = VipMuted.copy(alpha = .42f))
                    }
                    Text("本应用不提倡未成年人付费，未成年用户需在监护人同意下使用相关服务。",
                        Modifier.fillMaxWidth().padding(top = 5.dp), color = VipMuted, fontSize = 11.sp,
                        lineHeight = 16.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun VipOptions(
    plan: VipPlan,
    onPlanSelect: (VipPlan) -> Unit,
    payment: VipPayment,
    onPaymentSelect: (VipPayment) -> Unit,
    minHeight: Dp,
) {
    val planHeight = (minHeight * .36f).coerceIn(94.dp, 110.dp)
    val paymentHeight = (minHeight * .18f).coerceIn(48.dp, 56.dp)
    val panelShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Column(
        Modifier.fillMaxWidth().heightIn(min = minHeight).padding(horizontal = 5.dp)
            .background(
                Brush.verticalGradient(listOf(Blush, Color(0xFFF7F2FA))),
                panelShape,
            )
            .border(1.dp, Color.White.copy(alpha = .46f), panelShape)
            .padding(start = 11.dp, end = 11.dp, top = 12.dp, bottom = 11.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        VipHeading("选择套餐") { VipPaw(Pink.copy(alpha = .64f), Modifier.size(20.dp)) }
        Box(Modifier.padding(top = 5.dp)) {
            VipPlans(plan, planHeight, onPlanSelect)
        }
        Box(Modifier.padding(top = 12.dp)) {
            VipHeading("支付方式") { VipWallet(Modifier.size(20.dp)) }
        }
        Box(Modifier.padding(top = 5.dp)) {
            VipPaymentOptions(payment, paymentHeight, onPaymentSelect)
        }
    }
}

@Composable
private fun VipHeading(title: String, icon: @Composable () -> Unit) {
    Row(
        Modifier.padding(start = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        icon()
        Text(title, Modifier.semantics { heading() }, color = VipInk,
            fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VipWallet(modifier: Modifier) {
    Canvas(modifier) {
        val unit = size.minDimension / 24f
        val outline = Stroke(1.8f * unit)
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        drawRoundRect(VipOutline, point(2f, 7f), Size(19f * unit, 14f * unit),
            CornerRadius(3.5f * unit), style = outline)
        drawLine(VipOutline, point(4f, 7f), point(17f, 3.5f), strokeWidth = outline.width)
        drawRoundRect(Color(0xFFF3DAEC), point(14f, 10f), Size(8.5f * unit, 7f * unit), CornerRadius(2.5f * unit))
        drawRoundRect(VipOutline, point(14f, 10f), Size(8.5f * unit, 7f * unit), CornerRadius(2.5f * unit), style = outline)
        drawCircle(VipOutline, 1.1f * unit, point(17f, 13.5f))
    }
}

@Composable
private fun VipSelectionMarker(active: Boolean) {
    if (active) {
        Icon(Icons.Default.Check, contentDescription = null,
            modifier = Modifier.size(17.dp).background(VipOutline, CircleShape).padding(2.dp),
            tint = Color.White)
    } else {
        Box(Modifier.size(17.dp).border(1.5.dp, Color(0xFFCBB9D6), CircleShape))
    }
}

@Composable
private fun VipPlans(selected: VipPlan, cardHeight: Dp, onSelect: (VipPlan) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        for (plan in VipPlan.entries) {
            val active = selected == plan
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 9.dp)
                        .shadow(if (active) 2.dp else 1.dp, VipCard, ambientColor = VipShadow, spotColor = VipShadow)
                        .clip(VipCard)
                        .background(
                            Brush.verticalGradient(
                                if (active) listOf(Color(0xFFFFF6FB), Color(0xFFF7E6F1))
                                else listOf(Color(0xFFFFFDFF), Color(0xFFF9F3FA)),
                            ),
                        )
                        .border(if (active) 1.5.dp else 1.dp, if (active) VipSelectedBorder else Color(0xF2FFFFFF), VipCard)
                        .selectable(active, role = Role.RadioButton, onClick = { onSelect(plan) })
                        .testTag("vip_plan_${plan.name.lowercase()}")
                        .heightIn(min = cardHeight).padding(start = 5.dp, end = 5.dp, top = 11.dp, bottom = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    ) {
                        VipSelectionMarker(active)
                        Text(plan.title, Modifier.weight(1f, fill = false), color = VipInk,
                            fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    Text(plan.price, Modifier.fillMaxWidth(), color = VipPink, fontSize = 21.sp,
                        lineHeight = 25.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(plan.period, color = VipMuted, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                }
                if (plan == VipPlan.Year) {
                    Row(
                        Modifier.align(Alignment.TopCenter).clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Color(0xFFF4D4EA), Color(0xFFE6D8F4))))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("👑", fontSize = 10.sp, lineHeight = 13.sp, modifier = Modifier.clearAndSetSemantics {})
                        Text("超值推荐", color = VipPink, fontSize = 10.sp, lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun VipPaymentOptions(selected: VipPayment, buttonHeight: Dp, onSelect: (VipPayment) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (payment in VipPayment.entries) {
            val active = selected == payment
            Row(
                Modifier.weight(1f).heightIn(min = buttonHeight)
                    .shadow(if (active) 1.dp else 2.dp, CircleShape, ambientColor = VipShadow, spotColor = VipShadow)
                    .clip(CircleShape).background(
                        Brush.verticalGradient(
                            if (active) listOf(Color(0xFFFFF8FC), Color(0xFFF7E9F3))
                            else listOf(Color(0xFFFFFDFF), Color(0xFFF8F2FA)),
                        ),
                    )
                    .border(if (active) 1.5.dp else 1.dp, if (active) VipSelectedBorder else Color(0xFFECDBF4), CircleShape)
                    .selectable(active, role = Role.RadioButton, onClick = { onSelect(payment) })
                    .testTag("vip_payment_${payment.name.lowercase()}")
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (payment == VipPayment.WeChat) {
                        Image(painterResource(R.drawable.vip_wechat_pay), payment.title,
                            Modifier.width(96.dp).height(24.dp), contentScale = ContentScale.Fit)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Image(painterResource(R.drawable.vip_alipay), null, Modifier.size(23.dp), contentScale = ContentScale.Fit)
                            Text(payment.title, color = VipInk, fontSize = 14.sp, lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                VipSelectionMarker(active)
            }
        }
    }
}

@Composable
private fun VipPurchaseButton(plan: VipPlan, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp)
            .shadow(2.dp, CircleShape, ambientColor = VipShadow, spotColor = VipShadow)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(Pink, Color(0xFFB389ED), Blue)))
            .border(1.dp, Color(0xE6FFFFFF), CircleShape).clickable(role = Role.Button, onClick = onClick)
            .testTag("vip_buy").padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("👑", fontSize = 23.sp, lineHeight = 29.sp, modifier = Modifier.clearAndSetSemantics {})
        Text("立即开通 ${plan.price}", Modifier.weight(1f, fill = false), color = Color.White,
            fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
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
        }, colors = CheckboxDefaults.colors(checkedColor = VipOutline, uncheckedColor = VipInk))
        Text(label, Modifier.weight(1f, fill = false), color = VipInk, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
