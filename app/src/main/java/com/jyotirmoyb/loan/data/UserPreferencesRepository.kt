package com.jyotirmoyb.loan.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jyotirmoyb.loan.domain.CurrencyCode
import com.jyotirmoyb.loan.domain.RegionCode
import com.jyotirmoyb.loan.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore by preferencesDataStore(name = "loanjb_settings")

data class UserPreferences(
    val region: RegionCode = RegionCode.IN,
    val currency: CurrencyCode = CurrencyCode.INR,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val languageCode: String = "en",
    val monthlyIncome: Double = 150000.0,
    val preferredTaxRegime: String = "NEW", // "NEW" or "OLD"
    val userAge: Int = 32,
    val riskProfile: String = "MODERATE", // "CONSERVATIVE", "MODERATE", "AGGRESSIVE"
    val appLockEnabled: Boolean = false,
    val flagSecureEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val useOnlineData: Boolean = true,
    val marketStaleHours: Int = 24,
    val staleDataThresholdDays: Int = 90,
    val fontScale: Float = DEFAULT_FONT_SCALE,
    val uiScale: Float = DEFAULT_UI_SCALE,
    val useDynamicColor: Boolean = false,
    val favoriteModuleIds: Set<String> = emptySet(),
    val recentModuleIds: List<String> = emptyList(),
    val lastVisitedModuleId: String = "",
    val savedCalcCountForReview: Int = 0,
    val lastInAppReviewPromptMillis: Long = 0L,
    val lastEmiInputJson: String = "",
    val lastEmiTenureInYears: Boolean? = null
) {
    companion object {
        const val MIN_FONT_SCALE = 0.70f
        const val MAX_FONT_SCALE = 1.30f
        const val DEFAULT_FONT_SCALE = 0.90f
        const val MIN_UI_SCALE = 0.70f
        const val MAX_UI_SCALE = 1.20f
        const val DEFAULT_UI_SCALE = 0.90f
        const val MAX_RECENT_MODULES = 6
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val REGION = stringPreferencesKey("region_code")
        val CURRENCY = stringPreferencesKey("currency")
        val THEME = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language_code")
        val MONTHLY_INCOME = doublePreferencesKey("monthly_income")
        val TAX_REGIME = stringPreferencesKey("preferred_tax_regime")
        val USER_AGE = intPreferencesKey("user_age")
        val RISK_PROFILE = stringPreferencesKey("risk_profile")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val FLAG_SECURE_ENABLED = booleanPreferencesKey("flag_secure_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val USE_ONLINE_DATA = booleanPreferencesKey("use_online_data")
        val MARKET_STALE_HOURS = intPreferencesKey("market_stale_hours")
        val STALE_DATA_THRESHOLD_DAYS = intPreferencesKey("stale_data_threshold_days")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val UI_SCALE = floatPreferencesKey("ui_scale")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val FAVORITE_MODULES = stringPreferencesKey("favorite_module_ids")
        val RECENT_MODULES = stringPreferencesKey("recent_module_ids")
        val LAST_VISITED_MODULE = stringPreferencesKey("last_visited_module_id")
        val SAVED_CALC_COUNT_REVIEW = intPreferencesKey("saved_calc_count_for_review")
        val LAST_REVIEW_PROMPT_MILLIS = androidx.datastore.preferences.core.longPreferencesKey("last_in_app_review_prompt_millis")
        val LAST_EMI_INPUT_JSON = stringPreferencesKey("last_emi_input_json")
        val LAST_EMI_TENURE_IN_YEARS = booleanPreferencesKey("last_emi_tenure_in_years")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPrefsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val region = runCatching {
                RegionCode.valueOf(prefs[Keys.REGION] ?: RegionCode.IN.name)
            }.getOrDefault(RegionCode.IN)
            val currency = runCatching {
                CurrencyCode.valueOf(prefs[Keys.CURRENCY] ?: region.defaultCurrency.name)
            }.getOrDefault(CurrencyCode.INR)
            val theme = runCatching {
                AppThemeMode.valueOf(prefs[Keys.THEME] ?: AppThemeMode.LIGHT.name)
            }.getOrDefault(AppThemeMode.LIGHT)
            val language = (prefs[Keys.LANGUAGE] ?: "en").takeIf { it == "en" || it == "hi" } ?: "en"
            val income = prefs[Keys.MONTHLY_INCOME] ?: 150000.0
            val taxRegime = (prefs[Keys.TAX_REGIME] ?: "NEW").takeIf { it == "NEW" || it == "OLD" } ?: "NEW"
            val userAge = (prefs[Keys.USER_AGE] ?: 32).coerceIn(18, 85)
            val riskProfile = (prefs[Keys.RISK_PROFILE] ?: "MODERATE")
                .takeIf { it in setOf("CONSERVATIVE", "MODERATE", "AGGRESSIVE") } ?: "MODERATE"
            val appLock = prefs[Keys.APP_LOCK_ENABLED] ?: false
            val flagSecure = prefs[Keys.FLAG_SECURE_ENABLED] ?: false
            val onboarded = prefs[Keys.ONBOARDING_COMPLETED] ?: false
            val useOnlineData = prefs[Keys.USE_ONLINE_DATA] ?: true
            val staleHours = (prefs[Keys.MARKET_STALE_HOURS] ?: 24).coerceIn(1, 720)
            val staleDays = (prefs[Keys.STALE_DATA_THRESHOLD_DAYS] ?: 90).coerceIn(7, 365)
            val fontScale = (prefs[Keys.FONT_SCALE] ?: UserPreferences.DEFAULT_FONT_SCALE)
                .coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE)
            val uiScale = (prefs[Keys.UI_SCALE] ?: UserPreferences.DEFAULT_UI_SCALE)
                .coerceIn(UserPreferences.MIN_UI_SCALE, UserPreferences.MAX_UI_SCALE)
            val useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false
            val favorites = prefs[Keys.FAVORITE_MODULES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty()
            val recents = prefs[Keys.RECENT_MODULES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val lastVisited = prefs[Keys.LAST_VISITED_MODULE]?.trim().orEmpty()
            val savedCalcCount = prefs[Keys.SAVED_CALC_COUNT_REVIEW] ?: 0
            val lastReviewMillis = prefs[Keys.LAST_REVIEW_PROMPT_MILLIS] ?: 0L
            val lastEmiInputJson = prefs[Keys.LAST_EMI_INPUT_JSON].orEmpty()
            val lastEmiTenureInYears = prefs[Keys.LAST_EMI_TENURE_IN_YEARS]
            UserPreferences(
                region = region,
                currency = currency,
                themeMode = theme,
                languageCode = language,
                monthlyIncome = income,
                preferredTaxRegime = taxRegime,
                userAge = userAge,
                riskProfile = riskProfile,
                appLockEnabled = appLock,
                flagSecureEnabled = flagSecure,
                onboardingCompleted = onboarded,
                useOnlineData = useOnlineData,
                marketStaleHours = staleHours,
                staleDataThresholdDays = staleDays,
                fontScale = fontScale,
                uiScale = uiScale,
                useDynamicColor = useDynamicColor,
                favoriteModuleIds = favorites,
                recentModuleIds = recents,
                lastVisitedModuleId = lastVisited,
                savedCalcCountForReview = savedCalcCount,
                lastInAppReviewPromptMillis = lastReviewMillis,
                lastEmiInputJson = lastEmiInputJson,
                lastEmiTenureInYears = lastEmiTenureInYears
            )
        }

    suspend fun setRegion(region: RegionCode) {
        context.userPrefsDataStore.edit {
            it[Keys.REGION] = region.name
            it[Keys.CURRENCY] = region.defaultCurrency.name
        }
    }

    suspend fun setCurrency(currency: CurrencyCode) {
        context.userPrefsDataStore.edit { it[Keys.CURRENCY] = currency.name }
    }

    suspend fun setThemeMode(themeMode: AppThemeMode) {
        context.userPrefsDataStore.edit { it[Keys.THEME] = themeMode.name }
    }

    suspend fun setLanguageCode(languageCode: String) {
        val normalized = if (languageCode == "hi") "hi" else "en"
        context.userPrefsDataStore.edit { it[Keys.LANGUAGE] = normalized }
    }

    suspend fun setMonthlyIncome(income: Double) {
        context.userPrefsDataStore.edit { it[Keys.MONTHLY_INCOME] = income.coerceAtLeast(0.0) }
    }

    suspend fun setPreferredTaxRegime(regime: String) {
        val normalized = if (regime.equals("OLD", ignoreCase = true)) "OLD" else "NEW"
        context.userPrefsDataStore.edit { it[Keys.TAX_REGIME] = normalized }
    }

    suspend fun setUserAge(age: Int) {
        context.userPrefsDataStore.edit { it[Keys.USER_AGE] = age.coerceIn(18, 85) }
    }

    suspend fun setRiskProfile(profile: String) {
        val normalized = when (profile.uppercase()) {
            "CONSERVATIVE" -> "CONSERVATIVE"
            "AGGRESSIVE" -> "AGGRESSIVE"
            else -> "MODERATE"
        }
        context.userPrefsDataStore.edit { it[Keys.RISK_PROFILE] = normalized }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setFlagSecureEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.FLAG_SECURE_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setUseOnlineData(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.USE_ONLINE_DATA] = enabled }
    }

    suspend fun setMarketStaleHours(hours: Int) {
        context.userPrefsDataStore.edit { it[Keys.MARKET_STALE_HOURS] = hours.coerceIn(1, 720) }
    }

    suspend fun setStaleDataThresholdDays(days: Int) {
        context.userPrefsDataStore.edit { it[Keys.STALE_DATA_THRESHOLD_DAYS] = days.coerceIn(7, 365) }
    }

    suspend fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE)
        context.userPrefsDataStore.edit { it[Keys.FONT_SCALE] = clamped }
    }

    suspend fun setUiScale(scale: Float) {
        val clamped = scale.coerceIn(UserPreferences.MIN_UI_SCALE, UserPreferences.MAX_UI_SCALE)
        context.userPrefsDataStore.edit { it[Keys.UI_SCALE] = clamped }
    }

    suspend fun resetDisplayScale() {
        context.userPrefsDataStore.edit {
            it[Keys.FONT_SCALE] = UserPreferences.DEFAULT_FONT_SCALE
            it[Keys.UI_SCALE] = UserPreferences.DEFAULT_UI_SCALE
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun toggleFavoriteModule(moduleId: String) {
        val clean = moduleId.trim()
        if (clean.isEmpty()) return
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_MODULES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (current.contains(clean)) {
                current.remove(clean)
            } else {
                current.add(clean)
            }
            prefs[Keys.FAVORITE_MODULES] = current.joinToString(",")
        }
    }

    suspend fun recordModuleVisit(moduleId: String) {
        val clean = moduleId.trim()
        if (clean.isEmpty()) return
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_MODULES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && it != clean }
                .orEmpty()
            val updated = (listOf(clean) + current).take(UserPreferences.MAX_RECENT_MODULES)
            prefs[Keys.RECENT_MODULES] = updated.joinToString(",")
            prefs[Keys.LAST_VISITED_MODULE] = clean
        }
    }

    suspend fun incrementSavedCalcAndRecordReviewState(nowMillis: Long, markPrompted: Boolean): Int {
        var newCount = 0
        context.userPrefsDataStore.edit { prefs ->
            newCount = (prefs[Keys.SAVED_CALC_COUNT_REVIEW] ?: 0) + 1
            prefs[Keys.SAVED_CALC_COUNT_REVIEW] = newCount
            if (markPrompted) {
                prefs[Keys.LAST_REVIEW_PROMPT_MILLIS] = nowMillis
            }
        }
        return newCount
    }

    suspend fun markInAppReviewPrompted(nowMillis: Long) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_REVIEW_PROMPT_MILLIS] = nowMillis
        }
    }

    suspend fun saveLastEmiInput(inputJson: String, tenureInYears: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_EMI_INPUT_JSON] = inputJson
            prefs[Keys.LAST_EMI_TENURE_IN_YEARS] = tenureInYears
        }
    }

    suspend fun resetPreferences() {
        context.userPrefsDataStore.edit { prefs ->
            val wasOnboarded = prefs[Keys.ONBOARDING_COMPLETED] ?: true
            prefs.clear()
            prefs[Keys.ONBOARDING_COMPLETED] = wasOnboarded
        }
    }
}
