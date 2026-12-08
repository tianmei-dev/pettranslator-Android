package com.example.pettranslator.privacy

import android.content.Context

/** The Release variant has no telemetry SDKs while the disclosure is pending. */
internal object UmengTelemetry {
    fun initialize(context: Context) = Unit

    fun stopOnWithdrawal() = Unit
}
