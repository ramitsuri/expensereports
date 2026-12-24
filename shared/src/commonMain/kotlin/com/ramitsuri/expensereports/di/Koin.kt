package com.ramitsuri.expensereports.di

import androidx.room.RoomDatabase
import com.ramitsuri.expensereports.database.AppDatabase
import com.ramitsuri.expensereports.database.dao.AccountsDao
import com.ramitsuri.expensereports.database.dao.CurrentBalancesDao
import com.ramitsuri.expensereports.database.dao.ReportsDao
import com.ramitsuri.expensereports.database.dao.TransactionsDao
import com.ramitsuri.expensereports.log.logI
import com.ramitsuri.expensereports.network.api.Api
import com.ramitsuri.expensereports.network.api.impl.ApiImpl
import com.ramitsuri.expensereports.notification.MonthEndIncomeExpenseNotificationHelper
import com.ramitsuri.expensereports.notification.NotificationHandler
import com.ramitsuri.expensereports.repository.MainRepository
import com.ramitsuri.expensereports.settings.DataStoreKeyValueStore
import com.ramitsuri.expensereports.settings.Settings
import com.ramitsuri.expensereports.shared.BuildKonfig
import com.ramitsuri.expensereports.ui.dashboard.DashboardViewModel
import com.ramitsuri.expensereports.ui.home.HomeViewModel
import com.ramitsuri.expensereports.ui.report.ReportViewModel
import com.ramitsuri.expensereports.ui.settings.SettingsViewModel
import com.ramitsuri.expensereports.ui.transactions.TransactionsViewModel
import com.ramitsuri.expensereports.usecase.ExpensesUseCase
import com.ramitsuri.expensereports.usecase.IncomeUseCase
import com.ramitsuri.expensereports.usecase.SavingsRateUseCase
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import okio.Path
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.Qualifier
import org.koin.dsl.module
import kotlin.time.Clock

fun initKoin(appModule: KoinApplication.() -> Module): KoinApplication {
    val koinApplication =
        startKoin {
            modules(
                appModule(),
                coreModule,
            )
        }
    return koinApplication
}

internal val coreModule =
    module {
        single<Settings> {
            val dataStore = DataStoreKeyValueStore { get<Path>() }
            Settings(
                keyValueStore = dataStore,
                json = get<Json>(),
            )
        }

        single<AppDatabase> {
            val ioDispatcher = get<CoroutineDispatcher>(qualifier = KoinQualifier.IO_DISPATCHER)
            AppDatabase.getDb(
                builder = get<RoomDatabase.Builder<AppDatabase>>(),
                dispatcher = ioDispatcher,
                json = get<Json>(),
            )
        }

        single<CoroutineDispatcher>(qualifier = KoinQualifier.IO_DISPATCHER) {
            Dispatchers.IO
        }

        single<HttpClient> {
            HttpClient(get<HttpClientEngine>()) {
                install(ContentNegotiation) {
                    json(get<Json>())
                }
                install(Logging) {
                    logger =
                        object : Logger {
                            override fun log(message: String) {
                                logI("HTTP") { message }
                            }
                        }
                    level =
                        if (get<Boolean>(qualifier = KoinQualifier.IS_DEBUG)) {
                            LogLevel.ALL
                        } else {
                            LogLevel.HEADERS
                        }
                }
                install(HttpTimeout) {
                    requestTimeoutMillis = 30_000
                    connectTimeoutMillis = 30_000
                    socketTimeoutMillis = 30_000
                }
            }
        }

        single<Json> {
            Json {
                prettyPrint = true
                isLenient = true
                ignoreUnknownKeys = true
                allowStructuredMapKeys = true
            }
        }

        single<Api> {
            ApiImpl(
                httpClient = get<HttpClient>(),
                ioDispatcher = get<CoroutineDispatcher>(qualifier = KoinQualifier.IO_DISPATCHER),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        single<MainRepository> {
            MainRepository(
                accountsDao = get<AccountsDao>(),
                transactionsDao = get<TransactionsDao>(),
                reportsDao = get<ReportsDao>(),
                currentBalancesDao = get<CurrentBalancesDao>(),
                api = get<Api>(),
                settings = get<Settings>(),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        factory<String>(qualifier = KoinQualifier.DATABASE_NAME) {
            "app_database"
        }

        factory<String>(qualifier = KoinQualifier.DATASTORE_FILE_NAME) {
            "expense_reports.preferences_pb"
        }

        factory<AccountsDao> {
            get<AppDatabase>().accountsDao()
        }

        factory<TransactionsDao> {
            get<AppDatabase>().transactionsDao()
        }

        factory<ReportsDao> {
            get<AppDatabase>().reportsDao()
        }

        factory<CurrentBalancesDao> {
            get<AppDatabase>().currentBalancesDao()
        }

        factory<Boolean>(qualifier = KoinQualifier.IS_DEBUG) {
            BuildKonfig.IS_DEBUG
        }

        factory<Clock> {
            Clock.System
        }

        factory<TimeZone> {
            TimeZone.currentSystemDefault()
        }

        factory<IncomeUseCase> {
            IncomeUseCase(
                mainRepository = get<MainRepository>(),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        factory<ExpensesUseCase> {
            ExpensesUseCase(
                mainRepository = get<MainRepository>(),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        factory<SavingsRateUseCase> {
            SavingsRateUseCase(
                mainRepository = get<MainRepository>(),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        viewModel {
            HomeViewModel(
                mainRepository = get<MainRepository>(),
                savingsRateUseCase = get<SavingsRateUseCase>(),
                expensesUseCase = get<ExpensesUseCase>(),
                incomeUseCase = get<IncomeUseCase>(),
                isDesktop = get<Boolean>(qualifier = KoinQualifier.IS_DESKTOP),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        viewModel {
            TransactionsViewModel(
                mainRepository = get<MainRepository>(),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        viewModel {
            com.ramitsuri.expensereports.ui.register.RegisterViewModel(
                mainRepository = get<MainRepository>(),
                settings = get<Settings>(),
            )
        }

        viewModel {
            ReportViewModel(
                mainRepository = get<MainRepository>(),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        viewModel {
            DashboardViewModel(
                mainRepository = get<MainRepository>(),
                settings = get<Settings>(),
                isDesktop = get<Boolean>(qualifier = KoinQualifier.IS_DESKTOP),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }

        viewModel {
            SettingsViewModel(
                mainRepository = get<MainRepository>(),
                settings = get<Settings>(),
            )
        }

        factory<MonthEndIncomeExpenseNotificationHelper> {
            MonthEndIncomeExpenseNotificationHelper(
                savingsRateUseCase = get<SavingsRateUseCase>(),
                notificationHandler = get<NotificationHandler>(),
                settings = get<Settings>(),
                clock = get<Clock>(),
                timeZone = get<TimeZone>(),
            )
        }
    }

enum class KoinQualifier : Qualifier {
    IO_DISPATCHER,
    IS_DEBUG,
    IS_DESKTOP,
    DATABASE_NAME,
    DATASTORE_FILE_NAME,
    ;

    override val value: String
        get() = name
}
