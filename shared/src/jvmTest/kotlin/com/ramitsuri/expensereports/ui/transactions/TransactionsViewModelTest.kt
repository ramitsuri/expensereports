package com.ramitsuri.expensereports.ui.transactions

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
import com.ramitsuri.expensereports.model.Transaction
import com.ramitsuri.expensereports.model.TransactionSplit
import com.ramitsuri.expensereports.network.api.Api
import com.ramitsuri.expensereports.network.api.TransactionChangesResponse
import com.ramitsuri.expensereports.repository.MainRepository
import com.ramitsuri.expensereports.settings.Settings
import com.ramitsuri.expensereports.testutils.BaseTest
import com.ramitsuri.expensereports.testutils.TestClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.component.inject
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModelTest : BaseTest() {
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

    private val tx2020 =
        Transaction(
            id = "tx-2020",
            date = LocalDate(2020, 5, 15),
            num = "NUM-101",
            description = "Old Grocery Store",
            splits =
                listOf(
                    TransactionSplit(
                        guid = "s1",
                        accountGuid = "acc-exp",
                        accountName = "Groceries",
                        accountFullPath = "Expenses:Groceries",
                        valueNum = 5000L,
                        valueDenom = 100L,
                        memo = "organic apples",
                    ),
                    TransactionSplit(
                        guid = "s2",
                        accountGuid = "acc-bank",
                        accountName = "Checking",
                        accountFullPath = "Assets:Checking",
                        valueNum = -5000L,
                        valueDenom = 100L,
                    ),
                    TransactionSplit(
                        guid = "s3",
                        accountGuid = "acc-memo",
                        accountName = "Notes",
                        accountFullPath = "Expenses:Notes",
                        valueNum = 0L,
                        valueDenom = 100L,
                        memo = "zero-amount note 2020",
                    ),
                ),
        )

    private val tx2025 =
        Transaction(
            id = "tx-2025",
            date = LocalDate(2025, 1, 10),
            num = "NUM-202",
            description = "Tech Store",
            splits =
                listOf(
                    TransactionSplit(
                        guid = "s4",
                        accountGuid = "acc-gadgets",
                        accountName = "Electronics",
                        accountFullPath = "Expenses:Electronics",
                        valueNum = 20000L,
                        valueDenom = 100L,
                        memo = "USB cable",
                    ),
                    TransactionSplit(
                        guid = "s5",
                        accountGuid = "acc-card",
                        accountName = "Credit Card",
                        accountFullPath = "Liabilities:CreditCard",
                        valueNum = -20000L,
                        valueDenom = 100L,
                    ),
                ),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeApi = FakeApi()
        clock.timeZone = timeZone
        clock.nowLocal = "2025-01-01T12:00:00"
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
    }

    @After
    fun tearDownDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun `default start and end dates are null for All time search`() =
        runTest(testDispatcher) {
            transactionsDao.insert(listOf(tx2020, tx2025))

            val viewModel = TransactionsViewModel(mainRepository, clock, timeZone)
            testScheduler.advanceTimeBy(250L)
            val state = viewModel.viewState.first { !it.isLoading }

            assertNull(state.startDate)
            assertNull(state.endDate)
            assertEquals(2, state.matchCount)
            assertEquals(BigDecimal("250.00"), state.totalAmount)
        }

    @Test
    fun `description query matches description num and split memo case-insensitively`() =
        runTest(testDispatcher) {
            transactionsDao.insert(listOf(tx2020, tx2025))

            val viewModel = TransactionsViewModel(mainRepository, clock, timeZone)
            testScheduler.advanceTimeBy(250L)
            viewModel.viewState.first { !it.isLoading }

            // Match description
            viewModel.onFilterApplied("grocery", null, null, null, null, null, null)
            testScheduler.advanceTimeBy(250L)
            val stateDesc = viewModel.viewState.first { it.description == "grocery" }
            assertEquals(1, stateDesc.matchCount)

            // Match num
            viewModel.onFilterApplied("NUM-202", null, null, null, null, null, null)
            testScheduler.advanceTimeBy(250L)
            val stateNum = viewModel.viewState.first { it.description == "NUM-202" }
            assertEquals(1, stateNum.matchCount)

            // Match 0-amount split memo
            viewModel.onFilterApplied("note 2020", null, null, null, null, null, null)
            testScheduler.advanceTimeBy(250L)
            val stateMemo = viewModel.viewState.first { it.description == "note 2020" }
            assertEquals(1, stateMemo.matchCount)
        }

    @Test
    fun `from and to account filters exclude zero amount splits`() =
        runTest(testDispatcher) {
            transactionsDao.insert(listOf(tx2020, tx2025))

            val viewModel = TransactionsViewModel(mainRepository, clock, timeZone)
            testScheduler.advanceTimeBy(250L)
            viewModel.viewState.first { !it.isLoading }

            // fromAccount matches negative splits (Checking, CreditCard)
            viewModel.onFilterApplied("", null, null, "Checking", null, null, null)
            testScheduler.advanceTimeBy(250L)
            val stateFrom = viewModel.viewState.first { it.filterFromAccount == "Checking" }
            assertEquals(1, stateFrom.matchCount)

            // toAccount matches positive splits (Groceries, Electronics)
            viewModel.onFilterApplied("", null, null, null, "Groceries", null, null)
            testScheduler.advanceTimeBy(250L)
            val stateTo = viewModel.viewState.first { it.filterToAccount == "Groceries" }
            assertEquals(1, stateTo.matchCount)

            // 0-amount split account (Notes) should NOT match from or to filter
            viewModel.onFilterApplied("", null, null, "Notes", null, null, null)
            testScheduler.advanceTimeBy(250L)
            val stateZeroFrom = viewModel.viewState.first { it.filterFromAccount == "Notes" }
            assertEquals(0, stateZeroFrom.matchCount)

            viewModel.onFilterApplied("", null, null, null, "Notes", null, null)
            testScheduler.advanceTimeBy(250L)
            val stateZeroTo = viewModel.viewState.first { it.filterToAccount == "Notes" }
            assertEquals(0, stateZeroTo.matchCount)
        }

    @Test
    fun `min and max amount filters filter against total positive amount`() =
        runTest(testDispatcher) {
            transactionsDao.insert(listOf(tx2020, tx2025)) // tx2020 = $50.00, tx2025 = $200.00

            val viewModel = TransactionsViewModel(mainRepository, clock, timeZone)
            testScheduler.advanceTimeBy(250L)
            viewModel.viewState.first { !it.isLoading }

            viewModel.onFilterApplied("", null, null, null, null, BigDecimal("100.00"), null)
            testScheduler.advanceTimeBy(250L)
            val stateMin = viewModel.viewState.first { it.filterMinAmount == BigDecimal("100.00") }
            assertEquals(1, stateMin.matchCount)

            viewModel.onFilterApplied("", null, null, null, null, null, BigDecimal("100.00"))
            testScheduler.advanceTimeBy(250L)
            val stateMax = viewModel.viewState.first { it.filterMaxAmount == BigDecimal("100.00") }
            assertEquals(1, stateMax.matchCount)
        }

    @Test
    fun `filterByTag sets description and keeps start and end dates null for All time search`() =
        runTest(testDispatcher) {
            transactionsDao.insert(listOf(tx2020, tx2025))

            val viewModel = TransactionsViewModel(mainRepository, clock, timeZone)
            testScheduler.advanceTimeBy(250L)
            viewModel.viewState.first { !it.isLoading }

            viewModel.filterByTag("Store")
            testScheduler.advanceTimeBy(250L)
            val state = viewModel.viewState.first { it.description == "Store" }

            assertEquals("Store", state.description)
            assertNull(state.startDate)
            assertNull(state.endDate)
            assertNull(state.filterFromAccount)
            assertNull(state.filterToAccount)
            assertNull(state.filterMinAmount)
            assertNull(state.filterMaxAmount)
            assertEquals(2, state.matchCount)
        }

    private class FakeApi : Api {
        override suspend fun getAccounts(baseUrl: String): Result<List<Account>> = Result.success(emptyList())

        override suspend fun getTransactionChanges(
            baseUrl: String,
            sinceSeq: Long?,
            epoch: String?,
        ): Result<TransactionChangesResponse> =
            Result.success(
                TransactionChangesResponse(
                    epoch = "1",
                    latestSeq = 1L,
                    fullSyncRequired = false,
                    upserted = emptyList(),
                    deletedGuids = emptyList(),
                ),
            )

        override suspend fun getCurrentBalances(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<CurrentBalance>> =
            Result.success(
                emptyList(),
            )

        override suspend fun getReports(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<Report>> =
            Result.success(
                emptyList(),
            )

        override suspend fun getRunInfo(baseUrl: String): Result<RunInfo> =
            Result.success(
                RunInfo(kotlin.time.Instant.DISTANT_PAST, kotlin.time.Instant.DISTANT_PAST),
            )

        override suspend fun getClientConfig(baseUrl: String): Result<ClientConfig> = Result.success(ClientConfig())
    }
}
