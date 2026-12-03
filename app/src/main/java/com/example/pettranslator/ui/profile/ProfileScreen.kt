package com.example.pettranslator.ui.profile

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pettranslator.PetTranslatorApplication
import com.example.pettranslator.R
import com.example.pettranslator.auth.admin.AdminLoginResult
import com.example.pettranslator.auth.admin.AdminSession
import com.example.pettranslator.auth.wechat.WeChatServerLoginPhase
import com.example.pettranslator.data.auth.AuthActionResult
import com.example.pettranslator.data.auth.AuthState
import com.example.pettranslator.privacy.PrivacyGate
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private val ProfileInk = Color(0xFF554164)
private val ProfileMuted = Color(0xFF8B7C9B)
private val ProfilePurple = Color(0xFFA379CF)
private val ProfilePink = Color(0xFFEE86B7)
private val ProfileBlue = Color(0xFF7BA9EA)

private val PrivacyMenus = listOf(
    "系统权限管理" to Icons.Default.Settings,
    "隐私政策授权撤销" to Icons.Default.CheckCircle,
    "用户协议" to Icons.Default.Info,
    "隐私政策" to Icons.Default.Lock,
    "儿童隐私政策" to Icons.Default.Face,
    "个人信息收集清单" to Icons.AutoMirrored.Filled.List,
    "第三方信息收集清单" to Icons.Default.AccountBox,
    "第三方 SDK 共享清单" to Icons.Default.Build,
    "已收集个人信息清单" to Icons.Default.Person,
)
private val SettingsMenus = listOf(
    "关于我们" to Icons.Default.Info,
    "清除缓存" to Icons.Default.Refresh,
    "当前版本号" to Icons.Default.Info,
    "联系我们" to Icons.Default.Email,
)

/** Presentation only; the existing app Scaffold continues to own navigation and system insets. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun ProfileScreen(
    onPermissions: () -> Unit = {},
    onDocument: (LegalDocument) -> Unit = {},
    onRevokeConsent: () -> Unit = {},
    onAbout: () -> Unit = {},
    onVip: (() -> Unit)? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val version = remember(context) { installedAppVersion(context) }
    val app = remember(context) { context.applicationContext as PetTranslatorApplication }
    val authManager = remember(app) { app.authSessionManager }
    val weChatLogin = remember(app) { app.weChatLoginController }
    val adminManager = remember(app) { app.adminSessionManager }
    val authState by authManager.state.collectAsStateWithLifecycle()
    val adminSession by adminManager.state.collectAsStateWithLifecycle()
    val serverLoginPhase by weChatLogin.serverLoginPhase.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var dialogEntry by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showRevokeConfirmation by remember { mutableStateOf(false) }
    var showCacheInspection by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var accountBusy by remember { mutableStateOf(false) }
    var showAdminLogin by remember { mutableStateOf(false) }
    var showAdminStatus by remember { mutableStateOf(false) }
    var adminUsername by remember { mutableStateOf("") }
    var adminPassword by remember { mutableStateOf("") }
    var adminBusy by remember { mutableStateOf(false) }

    LaunchedEffect(weChatLogin) {
        weChatLogin.notices.collectLatest { message -> notice = message }
    }
    LaunchedEffect(serverLoginPhase, authState) {
        if (serverLoginPhase is WeChatServerLoginPhase.Success && authState is AuthState.LoggedIn) {
            dialogEntry = null
        }
    }
    Box(Modifier.fillMaxSize().testTag("profile_viewport")
        .background(Brush.verticalGradient(listOf(Color(0xFFF0E6FC), Color(0xFFFDF0F8), Color(0xFFEDF2FF))))) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().align(Alignment.TopCenter)
            .verticalScroll(rememberScrollState()).testTag("profile_scroll").padding(bottom = 24.dp),
            // Overlap only the header and card group; keep the cards' internal spacing unchanged.
            verticalArrangement = Arrangement.spacedBy((-16).dp)) {
            ProfileHeader()
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileIdentity(
                    authState = authState,
                    onLoginClick = { dialogEntry = "立即登录" },
                    onLogoutClick = { showLogoutConfirm = true },
                    onDeleteClick = { showDeleteConfirm = true },
                )
                ProfileMembership(
                    onClick = onVip ?: { dialogEntry = "开通会员" },
                    adminActive = adminSession is AdminSession.Active,
                )
                ProfileCard(Modifier.testTag("profile_privacy_card")) {
                    ProfileSectionTitle("隐私设置", Icons.Default.Lock)
                    PrivacyMenus.forEachIndexed { index, (title, icon) ->
                        ProfileMenuRow(title, icon, index, Modifier.testTag("profile_menu_$index")) {
                            val document = LegalDocument.entries.firstOrNull { it.title == title }
                            when {
                                index == 0 -> onPermissions()
                                index == 1 -> showRevokeConfirmation = true
                                document != null -> onDocument(document)
                                else -> dialogEntry = title
                            }
                        }
                        if (index < PrivacyMenus.lastIndex) ProfileDivider()
                    }
                    Spacer(Modifier.height(4.dp))
                }
                ProfileCard(Modifier.testTag("profile_settings_card")) {
                    ProfileSectionTitle("设置", Icons.Default.Settings)
                    SettingsMenus.forEachIndexed { index, (title, icon) ->
                        if (index == 2) {
                            Box(Modifier.fillMaxWidth().testTag("profile_setting_2")) {
                                ProfileMenuRow(
                                    title,
                                    icon,
                                    index,
                                    Modifier,
                                    value = version ?: "版本信息暂不可用",
                                    onClick = null,
                                )
                                Spacer(
                                    Modifier
                                        .matchParentSize()
                                        .testTag("profile_version_secret")
                                        .pointerInput(adminSession) {
                                            var tapCount = 0
                                            var lastTapAt = 0L
                                            detectTapGestures {
                                                val tapAt = SystemClock.elapsedRealtime()
                                                tapCount = if (tapAt - lastTapAt > 1_000L) 1 else tapCount + 1
                                                lastTapAt = tapAt
                                                if (tapCount >= 5) {
                                                    tapCount = 0
                                                    lastTapAt = 0L
                                                    if (adminSession is AdminSession.Active) {
                                                        showAdminStatus = true
                                                    } else {
                                                        adminUsername = ""
                                                        adminPassword = ""
                                                        showAdminLogin = true
                                                    }
                                                }
                                            }
                                        },
                                )
                            }
                        } else {
                            ProfileMenuRow(
                                title,
                                icon,
                                index,
                                Modifier.testTag("profile_setting_$index"),
                                value = null,
                                onClick = when (index) {
                                    0 -> onAbout
                                    1 -> ({ showCacheInspection = true })
                                    else -> ({ dialogEntry = title })
                                },
                            )
                        }
                        if (index < SettingsMenus.lastIndex) ProfileDivider()
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { if (!accountBusy) showLogoutConfirm = false },
            modifier = Modifier.testTag("profile_logout_dialog"),
            shape = RoundedCornerShape(26.dp), containerColor = Color(0xFFFFF7FC),
            titleContentColor = ProfileInk, textContentColor = ProfileMuted,
            title = { Text("退出登录", fontWeight = FontWeight.Bold) },
            text = { Text("确认退出当前账号？本地录音与免费体验次数会保留。") },
            confirmButton = {
                TextButton(
                    enabled = !accountBusy,
                    onClick = {
                        accountBusy = true
                        scope.launch {
                            val result = authManager.logout()
                            accountBusy = false
                            showLogoutConfirm = false
                            notice = when (result) {
                                AuthActionResult.Success -> "已退出登录"
                                AuthActionResult.NotLoggedIn -> "当前未登录"
                                is AuthActionResult.NetworkFailure -> "退出失败：网络异常，请稍后重试"
                                is AuthActionResult.ServerError -> "退出失败：${result.message}"
                                is AuthActionResult.Unauthorized -> "已退出登录"
                            }
                        }
                    },
                    modifier = Modifier.testTag("profile_logout_confirm"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfilePurple),
                ) { Text("确认退出") }
            },
            dismissButton = {
                TextButton(
                    enabled = !accountBusy,
                    onClick = { showLogoutConfirm = false },
                    modifier = Modifier.testTag("profile_logout_cancel"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfileMuted),
                ) { Text("取消") }
            },
        )
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!accountBusy) showDeleteConfirm = false },
            modifier = Modifier.testTag("profile_delete_dialog"),
            shape = RoundedCornerShape(26.dp), containerColor = Color(0xFFFFF7FC),
            titleContentColor = ProfileInk, textContentColor = ProfileMuted,
            title = { Text("注销账号", fontWeight = FontWeight.Bold) },
            text = {
                Text("注销将永久关闭当前应用内账号，并清除本机登录信息。此操作不可撤销。\n\n请确认你已了解后果后再继续。")
            },
            confirmButton = {
                TextButton(
                    enabled = !accountBusy,
                    onClick = {
                        accountBusy = true
                        scope.launch {
                            val result = authManager.deleteAccount()
                            accountBusy = false
                            when (result) {
                                AuthActionResult.Success -> {
                                    showDeleteConfirm = false
                                    notice = "账号已注销"
                                }
                                AuthActionResult.NotLoggedIn -> {
                                    showDeleteConfirm = false
                                    notice = "当前未登录"
                                }
                                is AuthActionResult.NetworkFailure ->
                                    notice = "注销失败：网络异常，请稍后重试"
                                is AuthActionResult.Unauthorized ->
                                    notice = "注销失败：登录已失效，请重新登录后再试"
                                is AuthActionResult.ServerError ->
                                    notice = "注销失败：${result.message}"
                            }
                        }
                    },
                    modifier = Modifier.testTag("profile_delete_confirm"),
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFC62828)),
                ) { Text("确认注销") }
            },
            dismissButton = {
                TextButton(
                    enabled = !accountBusy,
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.testTag("profile_delete_cancel"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfileMuted),
                ) { Text("取消") }
            },
        )
    }
    if (showCacheInspection) ProfileCacheDialog { showCacheInspection = false }
    if (showRevokeConfirmation) {
        AlertDialog(
            onDismissRequest = { showRevokeConfirmation = false },
            modifier = Modifier.testTag("privacy_revoke_dialog"),
            shape = RoundedCornerShape(26.dp), containerColor = Color(0xFFFFF7FC),
            titleContentColor = ProfileInk, textContentColor = ProfileMuted,
            title = { Text("撤销隐私政策授权", fontWeight = FontWeight.Bold) },
            text = {
                Text("撤销后，我们将停止基于你此前隐私同意而进行的相关数据收集与处理。部分功能可能暂时无法使用。\n\n确认撤销后，应用将退出。下次打开时，你需要重新确认隐私政策。",
                    modifier = Modifier.verticalScroll(rememberScrollState()))
            },
            confirmButton = {
                TextButton(onClick = {
                    showRevokeConfirmation = false
                    onRevokeConsent()
                }, modifier = Modifier.testTag("privacy_revoke_confirm"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfilePurple)) {
                    Text("确认撤销")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeConfirmation = false },
                    modifier = Modifier.testTag("privacy_revoke_cancel"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfileMuted)) {
                    Text("取消")
                }
            },
        )
    }
    dialogEntry?.let { entry ->
        val contact = entry == "联系我们"
        val login = entry == "立即登录"
        AlertDialog(
            onDismissRequest = { dialogEntry = null },
            modifier = Modifier.testTag(
                when {
                    contact -> "profile_contact_dialog"
                    login -> "profile_login_pending_dialog"
                    else -> "profile_placeholder_dialog"
                },
            ),
            shape = RoundedCornerShape(26.dp), containerColor = Color(0xFFFFF7FC),
            titleContentColor = ProfileInk, textContentColor = ProfileMuted,
            title = { Text(if (contact) "联系我们" else entry, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when {
                        contact -> {
                            Text("客服在线时间：08:00-20:00", modifier = Modifier.fillMaxWidth())
                            Text("联系QQ：594841675", modifier = Modifier.fillMaxWidth())
                        }
                        login -> {
                            Text("使用微信账号登录", color = ProfileInk, fontWeight = FontWeight.SemiBold)
                            Text(
                                "授权成功后将安全保存登录凭证。未配置正式 AppID 时不会拉起微信。",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        else -> {
                            Text("功能暂未开放", color = ProfileInk, fontWeight = FontWeight.SemiBold)
                            Text("当前仅展示入口，相关功能尚未接入。", modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                if (login) {
                    TextButton(
                        onClick = {
                            dialogEntry = null
                            if (!PrivacyGate.isGranted()) {
                                notice = "请先同意应用隐私政策后再使用微信登录"
                            } else {
                                weChatLogin.startLogin()
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = ProfilePurple),
                        modifier = Modifier.testTag("profile_wechat_login_confirm"),
                    ) { Text("微信登录") }
                } else {
                    TextButton(
                        onClick = { dialogEntry = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = ProfilePurple),
                    ) { Text("我知道了") }
                }
            },
            dismissButton = if (login) {
                {
                    TextButton(
                        onClick = { dialogEntry = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = ProfileMuted),
                    ) { Text("取消") }
                }
            } else {
                null
            },
        )
    }
    if (showAdminLogin) {
        AlertDialog(
            onDismissRequest = { if (!adminBusy) showAdminLogin = false },
            modifier = Modifier.testTag("profile_admin_login_dialog"),
            shape = RoundedCornerShape(26.dp),
            containerColor = Color(0xFFFFF7FC),
            titleContentColor = ProfileInk,
            textContentColor = ProfileMuted,
            title = { Text("管理员登录", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = adminUsername,
                        onValueChange = { adminUsername = it },
                        singleLine = true,
                        label = { Text("用户名") },
                        modifier = Modifier.fillMaxWidth().testTag("profile_admin_username"),
                    )
                    OutlinedTextField(
                        value = adminPassword,
                        onValueChange = { adminPassword = it },
                        singleLine = true,
                        label = { Text("密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("profile_admin_password"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !adminBusy,
                    onClick = {
                        if (!PrivacyGate.isGranted()) {
                            notice = "请先同意隐私政策"
                            return@TextButton
                        }
                        adminBusy = true
                        scope.launch {
                            val result = adminManager.login(adminUsername, adminPassword)
                            adminBusy = false
                            adminPassword = ""
                            when (result) {
                                is AdminLoginResult.Success -> {
                                    showAdminLogin = false
                                    notice = "管理员已登录"
                                }
                                AdminLoginResult.InvalidCredentials -> notice = "用户名或密码错误"
                                AdminLoginResult.AccountDisabled -> notice = "管理员账号已禁用"
                                AdminLoginResult.RateLimited -> notice = "尝试过于频繁，请稍后重试"
                                AdminLoginResult.AppMismatch -> notice = "管理员身份校验失败"
                                AdminLoginResult.ServiceUnavailable -> notice = "登录失败，请稍后重试"
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfilePurple),
                    modifier = Modifier.testTag("profile_admin_login_confirm"),
                ) { Text("登录") }
            },
            dismissButton = {
                TextButton(
                    enabled = !adminBusy,
                    onClick = {
                        adminPassword = ""
                        showAdminLogin = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfileMuted),
                ) { Text("取消") }
            },
        )
    }
    if (showAdminStatus) {
        val active = adminSession as? AdminSession.Active
        AlertDialog(
            onDismissRequest = { showAdminStatus = false },
            modifier = Modifier.testTag("profile_admin_status_dialog"),
            shape = RoundedCornerShape(26.dp),
            containerColor = Color(0xFFFFF7FC),
            titleContentColor = ProfileInk,
            textContentColor = ProfileMuted,
            title = { Text("管理员状态", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (active != null) "当前为管理员会话" else "管理员未登录")
                    if (active != null) {
                        Text("账号：${active.username}")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        adminManager.logout()
                        showAdminStatus = false
                        notice = "已退出管理员"
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfilePurple),
                    modifier = Modifier.testTag("profile_admin_logout"),
                ) { Text("退出管理员登录") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAdminStatus = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfileMuted),
                ) { Text("关闭") }
            },
        )
    }
    notice?.let { message ->
        AlertDialog(
            onDismissRequest = { notice = null },
            modifier = Modifier.testTag("profile_auth_notice_dialog"),
            shape = RoundedCornerShape(26.dp), containerColor = Color(0xFFFFF7FC),
            titleContentColor = ProfileInk, textContentColor = ProfileMuted,
            title = { Text("提示", fontWeight = FontWeight.Bold) },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                    onClick = { notice = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = ProfilePurple),
                ) { Text("我知道了") }
            },
        )
    }
}

@Composable
private fun ProfileHeader() {
    val painter = painterResource(R.drawable.my_header_pets_cloud_v2)
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            Image(painter, contentDescription = null, contentScale = ContentScale.Fit,
                // Keep the original image container ratio when swapping artwork.
                modifier = Modifier.fillMaxWidth().aspectRatio(1774f / 600f)
                    .testTag("profile_header_artwork"))
        }
    }
}

@Composable
private fun ProfileIdentity(
    authState: AuthState,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val loggedIn = authState as? AuthState.LoggedIn
    ProfileCard(
        Modifier.testTag("profile_login").then(
            if (loggedIn == null) Modifier.clickable(role = Role.Button, onClick = onLoginClick) else Modifier,
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.my_avatar_paw_default), "通用爪印头像",
                contentScale = ContentScale.Fit, modifier = Modifier.size(58.dp).testTag("profile_avatar"))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (loggedIn == null) {
                    Text("立即登录", color = ProfileInk, fontSize = 18.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
                    Text("未登录", color = ProfileMuted, fontSize = 13.sp, lineHeight = 19.sp,
                        modifier = Modifier.fillMaxWidth())
                } else {
                    Text("已登录", color = ProfileInk, fontSize = 18.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth()
                            .testTag("profile_logged_in_title"))
                    Text(
                        "账号 ID：${loggedIn.userId}",
                        color = ProfileMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.fillMaxWidth().testTag("profile_user_id"),
                    )
                }
            }
            if (loggedIn == null) ProfileArrow()
        }
        if (loggedIn != null) {
            ProfileDivider()
            ProfileMenuRow(
                title = "退出登录",
                icon = Icons.AutoMirrored.Filled.ExitToApp,
                index = 0,
                modifier = Modifier.testTag("profile_logout"),
                onClick = onLogoutClick,
            )
            ProfileDivider()
            ProfileMenuRow(
                title = "注销账号",
                icon = Icons.Default.Delete,
                index = 1,
                modifier = Modifier.testTag("profile_delete_account"),
                onClick = onDeleteClick,
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ProfileMembership(onClick: () -> Unit, adminActive: Boolean) {
    ProfileCard(Modifier.testTag("profile_vip"),
        listOf(Color(0xFFFFF1CA), Color(0xFFFFE0D4), Color(0xFFF1DCFA))) {
        if (adminActive) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .testTag("profile_vip_admin"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painterResource(R.drawable.my_vip_crown),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    "管理员永久会员",
                    color = ProfileInk,
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_vip_status"),
                )
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(14.dp)) {
                val stack = maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painterResource(R.drawable.my_vip_crown),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(44.dp),
                        )
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "会员中心",
                                color = ProfileInk,
                                fontSize = 18.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "未开通会员",
                                color = ProfileMuted,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_vip_status"),
                            )
                            Text(
                                "会员有效期：—",
                                color = ProfileMuted,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (!stack) ProfileMembershipButton(onClick)
                    }
                    if (stack) ProfileMembershipButton(onClick, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ProfileMembershipButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Button(onClick, modifier.heightIn(min = 48.dp).clip(shape)
        .background(Brush.horizontalGradient(listOf(ProfilePink, ProfilePurple))),
        shape = shape, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)) {
        Text("开通会员", color = Color.White, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProfileCard(modifier: Modifier = Modifier,
    colors: List<Color> = listOf(Color(0xFFFFFCFF), Color(0xFFF8F4FF)),
    content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().shadow(2.dp, shape,
        ambientColor = ProfilePink.copy(alpha = .10f), spotColor = ProfileBlue.copy(alpha = .10f))
        .clip(shape).background(Brush.linearGradient(colors)).border(1.dp, Color.White.copy(alpha = .9f), shape),
        content = content)
}

@Composable
private fun ProfileSectionTitle(title: String, icon: ImageVector) {
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = ProfilePurple, modifier = Modifier.size(22.dp))
        Text(title, color = ProfileInk, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ProfileMenuRow(title: String, icon: ImageVector, index: Int, modifier: Modifier,
    value: String? = null, onClick: (() -> Unit)? = null) {
    val accent = if (index % 3 == 0) ProfileBlue else if (index % 3 == 1) ProfilePink else ProfilePurple
    val largeFont = LocalDensity.current.fontScale > 1.3f
    Row(modifier.fillMaxWidth().heightIn(min = 52.dp)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(30.dp).background(accent.copy(alpha = .10f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = ProfileInk, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.fillMaxWidth())
            if (largeFont && value != null) {
                Text(value, color = ProfileMuted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth())
            }
        }
        if (!largeFont && value != null) Text(value, color = ProfileMuted, fontSize = 12.sp, lineHeight = 18.sp)
        if (onClick != null) ProfileArrow()
    }
}

@Composable
private fun ProfileArrow() {
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
        tint = ProfileMuted, modifier = Modifier.size(18.dp))
}

@Composable
private fun ProfileDivider() {
    HorizontalDivider(Modifier.padding(start = 54.dp, end = 14.dp), thickness = .5.dp,
        color = Color(0xFFE9E1F2))
}
