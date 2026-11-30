package com.ayushshankhdhar.messq.data.local.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ayushshankhdhar.messq.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore("messq_prefs")

@Singleton
class PreferencesRepository @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val THEME = stringPreferencesKey("theme")
    private val NOTIF = booleanPreferencesKey("notifications")
    private val ONBOARD = booleanPreferencesKey("onboarding_done")

    val themeMode: Flow<ThemeMode> = ctx.dataStore.data.map { p ->
        runCatching { ThemeMode.valueOf(p[THEME] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)
    }
    val notificationsEnabled: Flow<Boolean> = ctx.dataStore.data.map { it[NOTIF] ?: true }
    val onboardingDone: Flow<Boolean> = ctx.dataStore.data.map { it[ONBOARD] ?: false }

    suspend fun setTheme(m: ThemeMode) { ctx.dataStore.edit { it[THEME] = m.name } }
    suspend fun setNotifications(v: Boolean) { ctx.dataStore.edit { it[NOTIF] = v } }
    suspend fun setOnboardingDone() { ctx.dataStore.edit { it[ONBOARD] = true } }
}
