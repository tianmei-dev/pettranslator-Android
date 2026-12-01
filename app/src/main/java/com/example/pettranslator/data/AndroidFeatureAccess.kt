package com.example.pettranslator.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.pettranslator.core.BuildVipStatus
import com.example.pettranslator.core.Feature
import com.example.pettranslator.core.FreeUsageStore
import com.example.pettranslator.core.LocalFeatureAccessManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map

private val Context.featureUsage by preferencesDataStore("feature_usage")

private class DataStoreFreeUsage(context: Context) : FreeUsageStore {
    private val store = context.applicationContext.featureUsage
    private val keys = mapOf(
        Feature.RecordingTranslation to booleanPreferencesKey("recording_translation_used"),
        Feature.HumanVoice to booleanPreferencesKey("human_voice_used"),
    )

    override val used = store.data.map { preferences ->
        keys.keys.filterTo(mutableSetOf()) { preferences[keys.getValue(it)] == true }
    }

    override suspend fun consume(feature: Feature): Boolean {
        val key = keys.getValue(feature)
        var consumed = false
        store.edit { preferences ->
            if (preferences[key] != true) {
                preferences[key] = true
                consumed = true
            }
        }
        return consumed
    }
}

internal object AndroidFeatureAccess {
    @Volatile private var instance: LocalFeatureAccessManager? = null

    fun get(context: Context): LocalFeatureAccessManager = instance ?: synchronized(this) {
        instance ?: LocalFeatureAccessManager(
            DataStoreFreeUsage(context), BuildVipStatus, CoroutineScope(SupervisorJob() + Dispatchers.Default),
        ).also { instance = it }
    }
}
