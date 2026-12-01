package com.example.pettranslator.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal object BuildVipStatus : VipStatusProvider {
    private val simulated = MutableStateFlow(false)
    override val isActive = simulated.asStateFlow()
    val debugOverride: ((Boolean) -> Unit)? = { simulated.value = it }
}
