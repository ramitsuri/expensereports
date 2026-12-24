package com.ramitsuri.expensereports.ui.dashboard

import com.ramitsuri.expensereports.database.dao.AccountsDao
import com.ramitsuri.expensereports.database.dao.CurrentBalancesDao
import com.ramitsuri.expensereports.database.dao.ReportsDao
import com.ramitsuri.expensereports.database.dao.TransactionsDao
import com.ramitsuri.expensereports.model.Account
import com.ramitsuri.expensereports.model.ClientConfig
import com.ramitsuri.expensereports.model.CurrentBalance
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Report
import com.ramitsuri.expensereports.model.RunInfo
import com.ramitsuri.expensereports.network.UnknownErrorException
import com.ramitsuri.expensereports.network.api.Api
import com.ramitsuri.expensereports.network.api.TransactionChangesResponse
import com.ramitsuri.expensereports.repository.MainRepository
import com.ramitsuri.expensereports.settings.Settings
import com.ramitsuri.expensereports.testutils.BaseTest
import com.ramitsuri.expensereports.testutils.TestClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.component.inject
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest : BaseTest() {
    private val settings by inject<Settings>()
    private val accountsDao by inject<AccountsDao>()
    private val transactionsDao by inject<TransactionsDao>()
    private val currentBalancesDao by inject<CurrentBalancesDao>()
    private val reportsDao by inject<ReportsDao>()
    private val clock by inject<TestClock>()
    private val timeZone by inject<TimeZone>()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeApi: FakeApi
    private lateinit var mainRepository: MainRepository
    private lateinit var viewModel: DashboardViewModel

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
        runBlocking {
            settings.setLastFetchTime(clock.now())
            settings.setTxSyncEpoch("epoch-1")
            settings.setLastTxSeq(1L)
        }
        mainRepository =
            MainRepository(
                api = fakeApi,
                accountsDao = accountsDao,
                transactionsDao = transactionsDao,
                currentBalancesDao = currentBalancesDao,
                reportsDao = reportsDao,
                settings = settings,
                clock = clock,
                timeZone = timeZone,
            )
        viewModel =
            DashboardViewModel(
                mainRepository = mainRepository,
                settings = settings,
                isDesktop = true,
                clock = clock,
                timeZone = timeZone,
            )
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDownDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun `isLoading resets to false if refresh throws exception`() =
        runTest(testDispatcher) {
            backgroundScope.launch { viewModel.viewState.collect {} }
            val started = CompletableDeferred<Unit>()
            val deferred = CompletableDeferred<Unit>()
            fakeApi.forcedTransactionChangesStarted = started
            fakeApi.forcedTransactionChangesDeferred = deferred
            fakeApi.shouldThrow = true

            viewModel.onRefresh()
            runCurrent()
            viewModel.viewState.first { it.isLoading }
            started.await()

            deferred.complete(Unit)
            runCurrent()

            viewModel.viewState.first { !it.isLoading }
        }

    @Test
    fun `calling onRefresh twice back-to-back only invokes refresh forced once`() =
        runTest(testDispatcher) {
            backgroundScope.launch { viewModel.viewState.collect {} }
            val started = CompletableDeferred<Unit>()
            val deferred = CompletableDeferred<Unit>()
            fakeApi.forcedTransactionChangesStarted = started
            fakeApi.forcedTransactionChangesDeferred = deferred

            viewModel.onRefresh()
            viewModel.onRefresh()
            runCurrent()
            viewModel.viewState.first { it.isLoading }
            started.await()

            deferred.complete(Unit)
            runCurrent()

            viewModel.viewState.first { !it.isLoading }
            assertEquals(1, fakeApi.forcedTransactionChangesCalls.get())
        }

    private class FakeApi : Api {
        @Volatile
        var shouldThrow = false
        val getAccountsCalls = AtomicInteger(0)
        val forcedTransactionChangesCalls = AtomicInteger(0)
        var forcedTransactionChangesStarted: CompletableDeferred<Unit>? = null
        var forcedTransactionChangesDeferred: CompletableDeferred<Unit>? = null
        var getRunInfoResult: Result<RunInfo> = Result.failure(UnknownErrorException())

        override suspend fun getAccounts(baseUrl: String): Result<List<Account>> {
            getAccountsCalls.incrementAndGet()
            return Result.success(emptyList())
        }

        override suspend fun getTransactionChanges(
            baseUrl: String,
            sinceSeq: Long?,
            epoch: String?,
        ): Result<TransactionChangesResponse> {
            val isForced = sinceSeq == null && epoch == null
            if (isForced) {
                forcedTransactionChangesCalls.incrementAndGet()
                forcedTransactionChangesStarted?.complete(Unit)
                forcedTransactionChangesDeferred?.await()
                if (shouldThrow) {
                    throw RuntimeException("Network error")
                }
            }
            return Result.success(
                TransactionChangesResponse(
                    epoch = "epoch-1",
                    latestSeq = 1L,
                    fullSyncRequired = true,
                    upserted = emptyList(),
                    deletedGuids = emptyList(),
                ),
            )
        }

        override suspend fun getCurrentBalances(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<CurrentBalance>> {
            return Result.success(emptyList())
        }

        override suspend fun getReports(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<Report>> {
            return Result.success(emptyList())
        }

        override suspend fun getRunInfo(baseUrl: String): Result<RunInfo> {
            return getRunInfoResult
        }

        override suspend fun getClientConfig(baseUrl: String): Result<ClientConfig> {
            return Result.success(ClientConfig())
        }
    }
}
