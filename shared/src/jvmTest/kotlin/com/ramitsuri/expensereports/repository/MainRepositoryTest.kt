package com.ramitsuri.expensereports.repository

import com.ramitsuri.expensereports.database.dao.CurrentBalancesDao
import com.ramitsuri.expensereports.database.dao.ReportsDao
import com.ramitsuri.expensereports.database.dao.TransactionsDao
import com.ramitsuri.expensereports.model.ClientConfig
import com.ramitsuri.expensereports.model.CurrentBalance
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Report
import com.ramitsuri.expensereports.model.RunInfo
import com.ramitsuri.expensereports.model.Transaction
import com.ramitsuri.expensereports.network.UnknownErrorException
import com.ramitsuri.expensereports.network.api.Api
import com.ramitsuri.expensereports.settings.Settings
import com.ramitsuri.expensereports.testutils.BaseTest
import com.ramitsuri.expensereports.testutils.TestClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.component.inject
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class MainRepositoryTest : BaseTest() {
    private val settings by inject<Settings>()
    private val transactionsDao by inject<TransactionsDao>()
    private val currentBalancesDao by inject<CurrentBalancesDao>()
    private val reportsDao by inject<ReportsDao>()
    private val clock by inject<TestClock>()
    private val timeZone by inject<TimeZone>()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeApi: FakeApi
    private lateinit var mainRepository: MainRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeApi = FakeApi()
        clock.timeZone = timeZone
        clock.nowLocal = "2025-01-01T12:00:00"
        fakeApi.getRunInfoResult =
            Result.success(
                RunInfo(
                    fileLastModifiedTime = clock.now(),
                    lastRunTime = clock.now(),
                ),
            )
        mainRepository =
            MainRepository(
                api = fakeApi,
                transactionsDao = transactionsDao,
                currentBalancesDao = currentBalancesDao,
                reportsDao = reportsDao,
                settings = settings,
                clock = clock,
                timeZone = timeZone,
            )
    }

    @After
    fun tearDownDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun `refresh forced false skips when runInfo is null and less than 6 hours since last fetch`() =
        runTest {
            settings.setLastFetchTime(LocalDateTime.parse("2025-01-01T08:00:00").toInstant(timeZone))
            fakeApi.getRunInfoResult = Result.failure(UnknownErrorException())

            mainRepository.refresh(forced = false)

            assertEquals(1, fakeApi.getRunInfoCalls)
            assertEquals(0, fakeApi.getTransactionsCalls)
            assertEquals(0, fakeApi.getCurrentBalancesCalls)
            assertEquals(0, fakeApi.getReportsCalls)
        }

    @Test
    fun `refresh forced false skips when runInfo is not null and last fetch is after last run time`() =
        runTest {
            settings.setLastFetchTime(LocalDateTime.parse("2025-01-01T10:00:00").toInstant(timeZone))
            fakeApi.getRunInfoResult =
                Result.success(
                    RunInfo(
                        fileLastModifiedTime = LocalDateTime.parse("2025-01-01T05:00:00").toInstant(timeZone),
                        lastRunTime = LocalDateTime.parse("2025-01-01T05:00:00").toInstant(timeZone),
                    ),
                )

            mainRepository.refresh(forced = false)

            assertEquals(1, fakeApi.getRunInfoCalls)
            assertEquals(0, fakeApi.getTransactionsCalls)
            assertEquals(0, fakeApi.getCurrentBalancesCalls)
            assertEquals(0, fakeApi.getReportsCalls)
        }

    @Test
    fun `refresh forced true executes when runInfo is null and less than 6 hours since last fetch`() =
        runTest {
            settings.setLastFetchTime(LocalDateTime.parse("2025-01-01T08:00:00").toInstant(timeZone))

            mainRepository.refresh(forced = true)

            assertEquals(1, fakeApi.getTransactionsCalls)
            assertEquals(1, fakeApi.getCurrentBalancesCalls)
            assertEquals(1, fakeApi.getReportsCalls)
            assertEquals(1, fakeApi.getRunInfoCalls)
        }

    @Test
    fun `refresh forced true executes when runInfo is not null and last fetch is after last run time`() =
        runTest {
            settings.setLastFetchTime(LocalDateTime.parse("2025-01-01T10:00:00").toInstant(timeZone))
            fakeApi.getRunInfoResult =
                Result.success(
                    RunInfo(
                        fileLastModifiedTime = LocalDateTime.parse("2025-01-01T05:00:00").toInstant(timeZone),
                        lastRunTime = LocalDateTime.parse("2025-01-01T05:00:00").toInstant(timeZone),
                    ),
                )

            mainRepository.refresh(forced = true)

            assertEquals(1, fakeApi.getTransactionsCalls)
            assertEquals(1, fakeApi.getCurrentBalancesCalls)
            assertEquals(1, fakeApi.getReportsCalls)
            assertEquals(1, fakeApi.getRunInfoCalls)
        }

    @Test
    fun `successful forced refresh updates lastFetchTime and lastFullFetchTime`() =
        runTest {
            val initialFetchTime = LocalDateTime.parse("2025-01-01T00:00:00").toInstant(timeZone)
            settings.setLastFetchTime(initialFetchTime)
            settings.setLastFullFetchTime(initialFetchTime)

            mainRepository.refresh(forced = true)

            val expectedTime = clock.now()
            assertEquals(expectedTime, settings.getLastFetchTime())
            assertEquals(expectedTime, settings.getLastFullFetchTime())
        }

    @Test
    fun `if getTransactions fails, neither lastFetchTime nor lastFullFetchTime is updated`() =
        runTest {
            val initialTime = LocalDateTime.parse("2025-01-01T00:00:00").toInstant(timeZone)
            settings.setLastFetchTime(initialTime)
            settings.setLastFullFetchTime(initialTime)

            fakeApi.getTransactionsResult = Result.failure(UnknownErrorException())

            mainRepository.refresh(forced = true)

            assertEquals(initialTime, settings.getLastFetchTime())
            assertEquals(initialTime, settings.getLastFullFetchTime())
        }

    @Test
    fun `if getCurrentBalances fails, neither lastFetchTime nor lastFullFetchTime is updated`() =
        runTest {
            val initialTime = LocalDateTime.parse("2025-01-01T00:00:00").toInstant(timeZone)
            settings.setLastFetchTime(initialTime)
            settings.setLastFullFetchTime(initialTime)

            fakeApi.getCurrentBalancesResult = Result.failure(UnknownErrorException())

            mainRepository.refresh(forced = true)

            assertEquals(initialTime, settings.getLastFetchTime())
            assertEquals(initialTime, settings.getLastFullFetchTime())
        }

    @Test
    fun `if getReports fails, neither lastFetchTime nor lastFullFetchTime is updated`() =
        runTest {
            val initialTime = LocalDateTime.parse("2025-01-01T00:00:00").toInstant(timeZone)
            settings.setLastFetchTime(initialTime)
            settings.setLastFullFetchTime(initialTime)

            fakeApi.getReportsResult = Result.failure(UnknownErrorException())

            mainRepository.refresh(forced = true)

            assertEquals(initialTime, settings.getLastFetchTime())
            assertEquals(initialTime, settings.getLastFullFetchTime())
        }

    @Test
    fun `if refreshRunInfo fails, neither lastFetchTime nor lastFullFetchTime is updated`() =
        runTest {
            val initialTime = LocalDateTime.parse("2025-01-01T00:00:00").toInstant(timeZone)
            settings.setLastFetchTime(initialTime)
            settings.setLastFullFetchTime(initialTime)

            fakeApi.getRunInfoResult = Result.failure(UnknownErrorException())

            mainRepository.refresh(forced = true)

            assertEquals(initialTime, settings.getLastFetchTime())
            assertEquals(initialTime, settings.getLastFullFetchTime())
        }

    @Test
    fun `two concurrent refresh calls execute sequentially`() =
        runTest {
            fakeApi.getRunInfoResult =
                Result.success(
                    RunInfo(
                        fileLastModifiedTime = clock.now(),
                        lastRunTime = clock.now(),
                    ),
                )
            val deferred = CompletableDeferred<Unit>()
            fakeApi.getTransactionsDeferred = deferred

            val job1 = launch { mainRepository.refresh(forced = true) }
            withTimeout(2_000) {
                while (fakeApi.getTransactionsCalls == 0) {
                    delay(10.milliseconds)
                }
            }

            assertEquals(1, fakeApi.getTransactionsCalls)

            val job2 = launch { mainRepository.refresh(forced = false) }
            delay(50.milliseconds)

            fakeApi.getRunInfoResult =
                Result.success(
                    RunInfo(
                        fileLastModifiedTime = LocalDateTime.parse("2025-01-01T05:00:00").toInstant(timeZone),
                        lastRunTime = LocalDateTime.parse("2025-01-01T05:00:00").toInstant(timeZone),
                    ),
                )

            deferred.complete(Unit)

            job1.join()
            job2.join()

            assertEquals(1, fakeApi.getTransactionsCalls)
        }

    private class FakeApi : Api {
        var getTransactionsResult: Result<List<Transaction>> = Result.success(emptyList())
        var getCurrentBalancesResult: Result<List<CurrentBalance>> = Result.success(emptyList())
        var getReportsResult: Result<List<Report>> = Result.success(emptyList())
        var getRunInfoResult: Result<RunInfo> = Result.failure(UnknownErrorException())
        var getClientConfigResult: Result<ClientConfig> = Result.success(ClientConfig())

        var getTransactionsCalls = 0
        var getCurrentBalancesCalls = 0
        var getReportsCalls = 0
        var getRunInfoCalls = 0
        var getClientConfigCalls = 0

        var getTransactionsDeferred: CompletableDeferred<Unit>? = null

        override suspend fun getTransactions(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<Transaction>> {
            getTransactionsCalls++
            getTransactionsDeferred?.await()
            return getTransactionsResult
        }

        override suspend fun getCurrentBalances(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<CurrentBalance>> {
            getCurrentBalancesCalls++
            return getCurrentBalancesResult
        }

        override suspend fun getReports(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<Report>> {
            getReportsCalls++
            return getReportsResult
        }

        override suspend fun getRunInfo(baseUrl: String): Result<RunInfo> {
            getRunInfoCalls++
            return getRunInfoResult
        }

        override suspend fun getClientConfig(baseUrl: String): Result<ClientConfig> {
            getClientConfigCalls++
            return getClientConfigResult
        }
    }
}
