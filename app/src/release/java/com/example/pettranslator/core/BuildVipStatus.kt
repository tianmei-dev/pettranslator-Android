package com.example.pettranslator.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal object BuildVipStatus : VipStatusProvider {
    override val isActive = MutableStateFlow(false).asStateFlow()
    val debugOverride: ((Boolean) -> Unit)? = null
}
