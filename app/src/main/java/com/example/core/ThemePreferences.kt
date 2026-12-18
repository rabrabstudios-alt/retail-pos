package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppUserMode
import com.example.model.StaffRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.retailDataStore: DataStore<Preferences> by preferencesDataStore(name = "retailflow_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AppLocale(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    TAMIL("ta", "தமிழ்"),
    HINDI("hi", "हिन्दी")
}

class ThemePreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACTIVE_COUNTER = stringPreferencesKey("active_counter")
        val ACTIVE_ROLE = stringPreferencesKey("active_role")
        val ACTIVE_BUSINESS_ID = stringPreferencesKey("active_business_id")
        val ACTIVE_BRANCH_ID = stringPreferencesKey("active_branch_id")
        val APP_LOCALE = stringPreferencesKey("app_locale")
        val OFFLINE_QUEUE_JSON = stringPreferencesKey("offline_queue_json")
        val APP_USER_MODE = stringPreferencesKey("app_user_mode")
        val WISHLIST_IDS = stringSetPreferencesKey("customer_wishlist_ids")
    }

    val themeMode: Flow<ThemeMode> = context.retailDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val activeCounter: Flow<String> = context.retailDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_COUNTER] ?: "Counter 1"
    }

    val activeRole: Flow<StaffRole> = context.retailDataStore.data.map { prefs ->
        val raw = prefs[Keys.ACTIVE_ROLE] ?: StaffRole.OWNER.name
        StaffRole.entries.firstOrNull { it.name == raw } ?: StaffRole.OWNER
    }

    val activeBusinessId: Flow<String?> = context.retailDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_BUSINESS_ID]
    }

    val activeBranchId: Flow<String?> = context.retailDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_BRANCH_ID]
    }

    val appLocale: Flow<AppLocale> = context.retailDataStore.data.map { prefs ->
        val code = prefs[Keys.APP_LOCALE] ?: AppLocale.ENGLISH.code
        AppLocale.entries.firstOrNull { it.code == code } ?: AppLocale.ENGLISH
    }

    val offlineQueueJson: Flow<String> = context.retailDataStore.data.map { prefs ->
        prefs[Keys.OFFLINE_QUEUE_JSON] ?: "[]"
    }

    val appUserMode: Flow<AppUserMode> = context.retailDataStore.data.map { prefs ->
        val raw = prefs[Keys.APP_USER_MODE] ?: AppUserMode.SELLER_ERP.name
        AppUserMode.entries.firstOrNull { it.name == raw } ?: AppUserMode.SELLER_ERP
    }

    val wishlistIds: Flow<Set<String>> = context.retailDataStore.data.map { prefs ->
        prefs[Keys.WISHLIST_IDS] ?: emptySet()
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.retailDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setActiveCounter(counter: String) {
        context.retailDataStore.edit { it[Keys.ACTIVE_COUNTER] = counter }
    }

    suspend fun setActiveRole(role: StaffRole) {
        context.retailDataStore.edit { it[Keys.ACTIVE_ROLE] = role.name }
    }

    suspend fun setActiveBusinessId(businessId: String) {
        context.retailDataStore.edit { it[Keys.ACTIVE_BUSINESS_ID] = businessId }
    }

    suspend fun setActiveBranchId(branchId: String) {
        context.retailDataStore.edit { it[Keys.ACTIVE_BRANCH_ID] = branchId }
    }

    suspend fun setAppLocale(locale: AppLocale) {
        context.retailDataStore.edit { it[Keys.APP_LOCALE] = locale.code }
    }

    suspend fun setOfflineQueueJson(json: String) {
        context.retailDataStore.edit { it[Keys.OFFLINE_QUEUE_JSON] = json }
    }

    suspend fun setAppUserMode(mode: AppUserMode) {
        context.retailDataStore.edit { it[Keys.APP_USER_MODE] = mode.name }
    }

    suspend fun toggleWishlistId(uniqueKey: String): Boolean {
        var added = false
        context.retailDataStore.edit { prefs ->
            val current = prefs[Keys.WISHLIST_IDS]?.toMutableSet() ?: mutableSetOf()
            added = if (uniqueKey in current) {
                current.remove(uniqueKey)
                false
            } else {
                current.add(uniqueKey)
                true
            }
            prefs[Keys.WISHLIST_IDS] = current
        }
        return added
    }
}
