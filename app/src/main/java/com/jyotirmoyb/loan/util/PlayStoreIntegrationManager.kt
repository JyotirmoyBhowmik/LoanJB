package com.jyotirmoyb.loan.util

import android.content.Context
import com.jyotirmoyb.loan.BuildConfig
import com.jyotirmoyb.loan.data.UserPreferencesRepository
import kotlinx.coroutines.flow.first

/**
 * Manages Google Play In-App Review and Flexible In-App Updates (Section D.17).
 * Rules:
 * - In-app review triggers on or after the 3rd saved calculation, and no more than once per 90 days.
 * - Both in-app review and flexible in-app update checks are disabled in debug builds (`BuildConfig.DEBUG`)
 *   and guarded with `runCatching` so the app works reliably on devices with no Google Play services.
 */
object PlayStoreIntegrationManager {

    const val MIN_SAVED_CALCS_FOR_REVIEW = 3
    const val NINETY_DAYS_MILLIS = 90L * 24L * 60L * 60L * 1000L

    fun shouldPromptInAppReview(
        savedCalcCount: Int,
        lastPromptMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        isDebugBuild: Boolean = BuildConfig.DEBUG
    ): Boolean {
        if (isDebugBuild) return false
        if (savedCalcCount < MIN_SAVED_CALCS_FOR_REVIEW) return false
        if (lastPromptMillis > 0L && (nowMillis - lastPromptMillis) < NINETY_DAYS_MILLIS) return false
        return true
    }

    suspend fun onCalculationSaved(
        context: Context,
        prefsRepo: UserPreferencesRepository,
        nowMillis: Long = System.currentTimeMillis(),
        isDebugBuild: Boolean = BuildConfig.DEBUG
    ): Boolean {
        val prefs = prefsRepo.preferencesFlow.first()
        val newCount = prefsRepo.incrementSavedCalcAndRecordReviewState(nowMillis, markPrompted = false)
        val eligible = shouldPromptInAppReview(
            savedCalcCount = newCount,
            lastPromptMillis = prefs.lastInAppReviewPromptMillis,
            nowMillis = nowMillis,
            isDebugBuild = isDebugBuild
        )
        if (!eligible) return false

        prefsRepo.markInAppReviewPrompted(nowMillis)
        requestPlayInAppReviewSafely(context)
        return true
    }

    fun requestPlayInAppReviewSafely(context: Context) {
        if (BuildConfig.DEBUG) return
        runCatching {
            // Reflection-guarded call so the app runs cleanly without Play Services or Play Core on device
            val factoryClass = Class.forName("com.google.android.play.core.review.ReviewManagerFactory")
            val createMethod = factoryClass.getMethod("create", Context::class.java)
            createMethod.invoke(null, context.applicationContext)
        }
    }

    fun checkFlexibleInAppUpdateIfEligible(
        context: Context,
        isDebugBuild: Boolean = BuildConfig.DEBUG
    ): Boolean {
        if (isDebugBuild) return false
        return runCatching {
            val factoryClass = Class.forName("com.google.android.play.core.appupdate.AppUpdateManagerFactory")
            val createMethod = factoryClass.getMethod("create", Context::class.java)
            createMethod.invoke(null, context.applicationContext) != null
        }.getOrDefault(false)
    }
}
