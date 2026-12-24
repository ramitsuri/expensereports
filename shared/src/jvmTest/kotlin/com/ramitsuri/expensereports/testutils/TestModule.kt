package com.ramitsuri.expensereports.testutils

import androidx.room.Room
import androidx.room.RoomDatabase
import com.ramitsuri.expensereports.database.AppDatabase
import com.ramitsuri.expensereports.database.dao.AccountsDao
import com.ramitsuri.expensereports.database.dao.CurrentBalancesDao
import com.ramitsuri.expensereports.database.dao.ReportsDao
import com.ramitsuri.expensereports.database.dao.TransactionsDao
import com.ramitsuri.expensereports.di.KoinQualifier
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.java.Java
import kotlinx.datetime.TimeZone
import okio.Path
import okio.Path.Companion.toOkioPath
import org.koin.dsl.module
import java.nio.file.Paths
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
val testModule =
    module {
        single<kotlinx.coroutines.CoroutineDispatcher>(qualifier = KoinQualifier.IO_DISPATCHER) {
            kotlinx.coroutines.Dispatchers.Unconfined
        }

        factory<HttpClientEngine> {
            HttpClient(Java)
            Java.create()
        }

        factory<RoomDatabase.Builder<AppDatabase>> {
            Room.inMemoryDatabaseBuilder<AppDatabase>()
        }

        factory<AccountsDao> {
            get<AppDatabase>().accountsDao()
        }

        factory<TransactionsDao> {
            get<AppDatabase>().transactionsDao()
        }

        factory<CurrentBalancesDao> {
            get<AppDatabase>().currentBalancesDao()
        }

        factory<ReportsDao> {
            get<AppDatabase>().reportsDao()
        }

        factory<Path> {
            Paths.get(BaseTest.TEMP_DIR).resolve("${Uuid.random()}.preferences_pb").toOkioPath()
        }

        factory<Boolean>(qualifier = KoinQualifier.IS_DESKTOP) {
            true
        }

        factory<Boolean>(qualifier = KoinQualifier.IS_DEBUG) {
            false
        }

        factory<TestNotificationHandler> {
            TestNotificationHandler()
        }

        factory<TestClock> {
            TestClock()
        }

        factory<TimeZone> {
            TimeZone.of("America/New_York")
        }
    }
