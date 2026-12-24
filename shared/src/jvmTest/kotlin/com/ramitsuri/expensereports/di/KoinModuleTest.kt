package com.ramitsuri.expensereports.di

import androidx.room.Room
import androidx.room.RoomDatabase
import com.ramitsuri.expensereports.database.AppDatabase
import com.ramitsuri.expensereports.notification.MonthEndIncomeExpenseNotificationHelper
import com.ramitsuri.expensereports.notification.NotificationHandler
import com.ramitsuri.expensereports.testutils.TestNotificationHandler
import com.ramitsuri.expensereports.ui.dashboard.DashboardViewModel
import com.ramitsuri.expensereports.ui.home.HomeViewModel
import com.ramitsuri.expensereports.ui.register.RegisterViewModel
import com.ramitsuri.expensereports.ui.report.ReportViewModel
import com.ramitsuri.expensereports.ui.settings.SettingsViewModel
import com.ramitsuri.expensereports.ui.transactions.TransactionsViewModel
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.java.Java
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalUuidApi::class, ExperimentalPathApi::class)
class KoinModuleTest {
    private val tempDir = Paths.get("temp-koin-test")

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
        runCatching {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `coreModule resolves all bindings with platform module only`() {
        val koinApp =
            initKoin {
                module {
                    factory<HttpClientEngine> {
                        Java.create()
                    }
                    factory<RoomDatabase.Builder<AppDatabase>> {
                        Room.inMemoryDatabaseBuilder<AppDatabase>()
                    }
                    factory<Path> {
                        tempDir.resolve("${Uuid.random()}.preferences_pb").toOkioPath()
                    }
                    factory<Boolean>(qualifier = KoinQualifier.IS_DESKTOP) {
                        false
                    }
                    single<NotificationHandler> {
                        TestNotificationHandler()
                    }
                }
            }

        val koin = koinApp.koin
        try {
            koin.get<DashboardViewModel>()
            koin.get<HomeViewModel>()
            koin.get<ReportViewModel>()
            koin.get<TransactionsViewModel>()
            koin.get<RegisterViewModel>()
            koin.get<SettingsViewModel>()
            koin.get<MonthEndIncomeExpenseNotificationHelper>()
        } finally {
            koin.getOrNull<AppDatabase>()?.close()
        }
    }
}
