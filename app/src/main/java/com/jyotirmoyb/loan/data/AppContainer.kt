package com.jyotirmoyb.loan.data

import android.content.Context
import com.jyotirmoyb.loan.data.articles.ArticlesRepository
import com.jyotirmoyb.loan.data.market.MarketRepository
import com.jyotirmoyb.loan.data.market.SecureApiKeyStore
import com.jyotirmoyb.loan.data.nav.AmfiNavRepository
import com.jyotirmoyb.loan.data.remote.AssetSeedConfigProvider
import com.jyotirmoyb.loan.data.remote.RatesRepository

object AppContainer {
    private val prefsLock = Any()
    private val repoLock = Any()
    private val ratesLock = Any()
    private val amfiLock = Any()
    private val apiKeyLock = Any()
    private val marketLock = Any()
    private val articlesLock = Any()
    private val appLockLock = Any()

    @Volatile
    private var prefsRepository: UserPreferencesRepository? = null

    @Volatile
    private var repository: LoanRepository? = null

    @Volatile
    private var ratesRepository: RatesRepository? = null

    @Volatile
    private var amfiNavRepository: AmfiNavRepository? = null

    @Volatile
    private var secureApiKeyStore: SecureApiKeyStore? = null

    @Volatile
    private var marketRepository: MarketRepository? = null

    @Volatile
    private var articlesRepository: ArticlesRepository? = null

    @Volatile
    private var appLockManager: com.jyotirmoyb.loan.data.security.AppLockManager? = null

    fun provideAppLockManager(context: Context): com.jyotirmoyb.loan.data.security.AppLockManager =
        appLockManager ?: synchronized(appLockLock) {
            appLockManager ?: com.jyotirmoyb.loan.data.security.AppLockManager(context.applicationContext).also {
                appLockManager = it
            }
        }

    fun providePreferencesRepository(context: Context): UserPreferencesRepository = prefsRepository ?: synchronized(prefsLock) {
        prefsRepository ?: UserPreferencesRepository(context.applicationContext).also {
            prefsRepository = it
        }
    }

    fun provideRepository(context: Context): LoanRepository = repository ?: synchronized(repoLock) {
        repository ?: run {
            val appContext = context.applicationContext
            val db = LoanDatabase.getInstance(appContext)
            val prefs = providePreferencesRepository(appContext)
            LoanRepository(appContext, db.loanDao(), prefs)
        }.also { repository = it }
    }

    fun provideRatesRepository(context: Context): RatesRepository = ratesRepository ?: synchronized(ratesLock) {
        ratesRepository ?: run {
            val appContext = context.applicationContext
            val db = LoanDatabase.getInstance(appContext)
            val prefs = providePreferencesRepository(appContext)
            RatesRepository(
                remoteConfigDao = db.remoteConfigDao(),
                prefsRepo = prefs,
                seedProvider = AssetSeedConfigProvider(appContext)
            )
        }.also { ratesRepository = it }
    }

    fun provideAmfiNavRepository(context: Context): AmfiNavRepository = amfiNavRepository ?: synchronized(amfiLock) {
        amfiNavRepository ?: run {
            val appContext = context.applicationContext
            val db = LoanDatabase.getInstance(appContext)
            AmfiNavRepository(db.amfiNavDao())
        }.also { amfiNavRepository = it }
    }

    fun provideSecureApiKeyStore(context: Context): SecureApiKeyStore = secureApiKeyStore ?: synchronized(apiKeyLock) {
        secureApiKeyStore ?: SecureApiKeyStore(context.applicationContext).also {
            secureApiKeyStore = it
        }
    }

    fun provideMarketRepository(context: Context): MarketRepository = marketRepository ?: synchronized(marketLock) {
        marketRepository ?: run {
            val appContext = context.applicationContext
            val db = LoanDatabase.getInstance(appContext)
            MarketRepository(
                marketDao = db.marketDao(),
                ratesRepository = provideRatesRepository(appContext),
                prefsRepo = providePreferencesRepository(appContext),
                apiKeyStore = provideSecureApiKeyStore(appContext)
            )
        }.also { marketRepository = it }
    }

    fun provideArticlesRepository(context: Context): ArticlesRepository = articlesRepository ?: synchronized(articlesLock) {
        articlesRepository ?: run {
            val appContext = context.applicationContext
            val db = LoanDatabase.getInstance(appContext)
            ArticlesRepository(
                context = appContext,
                articlesDao = db.articlesDao(),
                ratesRepository = provideRatesRepository(appContext)
            )
        }.also { articlesRepository = it }
    }
}
