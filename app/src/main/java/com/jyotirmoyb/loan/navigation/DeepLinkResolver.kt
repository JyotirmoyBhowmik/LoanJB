package com.jyotirmoyb.loan.navigation

import android.content.Intent
import com.jyotirmoyb.loan.features.CalculatorRegistry

/**
 * Resolves `loanjb://calculator/<id>` deep links, launcher shortcuts, and notification links
 * into type-safe navigation routes (Section D.16).
 */
object DeepLinkResolver {

    fun resolveIntentToRoute(intent: Intent?): String? {
        val dataString = intent?.dataString ?: return null
        return resolveUriToRoute(dataString)
    }

    fun resolveUriToRoute(uriString: String?): String? {
        val cleaned = uriString?.trim() ?: return null
        val prefix = "loanjb://calculator/"
        if (!cleaned.startsWith(prefix, ignoreCase = true)) return null
        val rawId = cleaned.substring(prefix.length)
            .substringBefore("?")
            .substringBefore("#")
            .trim('/')
            .lowercase()
        if (rawId.isEmpty()) return null
        return resolveCalculatorIdToRoute(rawId)
    }

    fun resolveCalculatorIdToRoute(calculatorId: String): String? {
        val norm = calculatorId.trim().lowercase()
        return when (norm) {
            "emi", "loan_emi" -> AppRoute.EmiCalculator.route
            "sip", "mf_sip" -> AppRoute.MfSip.route
            "income_tax", "tax" -> AppRoute.IncomeTax.route
            "compare", "loan_comparison" -> AppRoute.LoanComparison.route
            "saved_loans" -> AppRoute.SavedLoans.route
            "data_and_rates" -> AppRoute.DataAndRates.route
            else -> CalculatorRegistry.findById(norm)?.route
        }
    }
}
