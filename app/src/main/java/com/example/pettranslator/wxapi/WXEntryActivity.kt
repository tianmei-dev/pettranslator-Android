package com.example.pettranslator.wxapi

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.pettranslator.PetTranslatorApplication
import com.example.pettranslator.auth.wechat.wechatAuthorizationUserMessage
import com.example.pettranslator.privacy.PrivacyGate
import com.tencent.mm.opensdk.constants.ConstantsAPI
import com.tencent.mm.opensdk.modelbase.BaseReq
import com.tencent.mm.opensdk.modelbase.BaseResp
import com.tencent.mm.opensdk.modelmsg.SendAuth
import com.tencent.mm.opensdk.openapi.IWXAPIEventHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Required package/class name for WeChat OpenSDK. No code logging or saved-state. */
class WXEntryActivity : ComponentActivity(), IWXAPIEventHandler {
    private val app get() = application as PetTranslatorApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        processCallback(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processCallback(intent)
    }

    private fun processCallback(callback: Intent) {
        lifecycleScope.launch {
            try {
                if (!PrivacyGate.isGranted()) return@launch
                val login = app.weChatLoginController
                if (login.authorization.hasPendingRequest()) {
                    if (!app.weChatSdkBridge.handleIntent(callback, this@WXEntryActivity)) {
                        login.authorization.rejectIntent()
                        showAuthResult()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (PrivacyGate.isGranted()) {
                    app.weChatLoginController.authorization.rejectIntent()
                    showAuthResult()
                }
            } finally {
                callback.replaceExtras(null as Bundle?)
                finish()
            }
        }
    }

    override fun onReq(req: BaseReq) = Unit

    override fun onResp(resp: BaseResp) {
        if (!PrivacyGate.isGranted()) return
        val login = app.weChatLoginController
        if (resp is SendAuth.Resp && resp.type == ConstantsAPI.COMMAND_SENDAUTH) {
            login.authorization.onAuthorizationResponse(resp.errCode, resp.state, resp.code)
        } else {
            login.authorization.rejectIntent()
        }
        showAuthResult()
    }

    private fun showAuthResult() {
        wechatAuthorizationUserMessage(app.weChatLoginController.authorizationStatus.value)?.let {
            Toast.makeText(applicationContext, it, Toast.LENGTH_LONG).show()
        }
    }
}
