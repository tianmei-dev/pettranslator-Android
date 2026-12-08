package com.example.pettranslator.privacy

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.umeng.analytics.MobclickAgent
import com.umeng.commonsdk.UMConfigure
import com.umeng.umcrash.UMCrash

/** Called on the main thread by the process-wide consent controller. */
internal object UmengTelemetry {
    private const val APP_KEY = "6b17aaf6689b5b1d82fe4b76"
    private const val CHANNEL = "official"
    private const val TAG = "UmengTelemetry"
    private var initializationAttempted = false

    fun initialize(context: Context) {
        if (!PrivacyGate.isGranted() || initializationAttempted) return
        initializationAttempted = true

        runCatching {
            PrivacyGate.withConsent {
                UMConfigure.setLogEnabled(true)
                UMConfigure.enableDeviceIdCollectionInBackground(false)
                UMConfigure.enableImeiCollection(false)
                UMConfigure.enableImsiCollection(false)
                UMConfigure.enableIccidCollection(false)
                UMConfigure.enableWiFiMacCollection(false)
                UMConfigure.enableAplCollection(false)
                UMConfigure.enableInstallReferrerCollection(false)
                UMConfigure.preInit(context, APP_KEY, CHANNEL)
                UMCrash.initConfig(Bundle().apply {
                    putBoolean(UMCrash.KEY_ENABLE_CRASH_JAVA, true)
                    putBoolean(UMCrash.KEY_ENABLE_CRASH_NATIVE, true)
                    putBoolean(UMCrash.KEY_ENABLE_ANR, true)
                    putBoolean(UMCrash.KEY_ENABLE_CRASH_UNEXP, false)
                    putBoolean(UMCrash.KEY_ENABLE_PA, false)
                    putBoolean(UMCrash.KEY_ENABLE_LAUNCH, false)
                    putBoolean(UMCrash.KEY_ENABLE_MEM, false)
                    putBoolean(UMCrash.KEY_ENABLE_NET, false)
                    putBoolean(UMCrash.KEY_ENABLE_H5PAGE, false)
                    putBoolean(UMCrash.KEY_ENABLE_PAGE, false)
                    putBoolean(UMCrash.KEY_ENABLE_CODE_LOG, false)
                    putBoolean(UMCrash.KEY_ENABLE_POWER, false)
                    putBoolean(UMCrash.KEY_ENABLE_FLUTTER, false)
                    putBoolean(UMCrash.KEY_ENABLE_MEMLEAK, false)
                })
                UMConfigure.init(context, APP_KEY, CHANNEL, UMConfigure.DEVICE_TYPE_PHONE, null)
                MobclickAgent.setPageCollectionMode(MobclickAgent.PageMode.MANUAL)
                Log.i(TAG, "Consent-gated SDK setup returned; initialized=${UMConfigure.getInitStatus()}")
            }
        }.onFailure { Log.w(TAG, "SDK setup failed", it) }
    }

    fun stopOnWithdrawal() {
        if (!initializationAttempted) return
        // APM is process-scoped; withdrawal already shuts down the app process.
        runCatching { MobclickAgent.disable() }
            .onFailure { Log.w(TAG, "Unable to disable analytics before shutdown", it) }
    }
}
