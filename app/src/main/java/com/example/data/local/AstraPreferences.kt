package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.astraDataStore by preferencesDataStore(name = "astra_prefs")

class AstraPreferences(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("preferred_language")
        val DATA_SAVER = booleanPreferencesKey("data_saver_enabled")
        val ACTIVE_ROLE = stringPreferencesKey("active_portal_role")
        val RESCUE_AGENCY_EMAIL = stringPreferencesKey("rescue_agency_email")
    }

    val preferredLanguage: Flow<AppLanguage> = context.astraDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val dataSaverEnabled: Flow<Boolean> = context.astraDataStore.data.map { prefs ->
        prefs[Keys.DATA_SAVER] ?: false
    }

    val activePortalRole: Flow<String> = context.astraDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_ROLE] ?: "LANDING"
    }

    val rescueAgencyEmail: Flow<String> = context.astraDataStore.data.map { prefs ->
        prefs[Keys.RESCUE_AGENCY_EMAIL] ?: ""
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.astraDataStore.edit { it[Keys.LANGUAGE] = lang.code }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.astraDataStore.edit { it[Keys.DATA_SAVER] = enabled }
    }

    suspend fun setActivePortalRole(role: String) {
        context.astraDataStore.edit { it[Keys.ACTIVE_ROLE] = role }
    }

    suspend fun setRescueAgencyEmail(email: String) {
        context.astraDataStore.edit { it[Keys.RESCUE_AGENCY_EMAIL] = email.trim() }
    }
}
