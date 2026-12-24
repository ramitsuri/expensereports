package com.ramitsuri.expensereports.ui.register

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
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.component.inject
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest : BaseTest() {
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
    fun `restores saved account guid from settings on init`() =
        runTest {
            val acc1 =
                Account(
                    guid = "acc-1",
                    name = "Checking",
                    accountType = "BANK",
                    fullPath = "Assets:Checking",
                    isSelectable = true,
                )
            val acc2 =
                Account(
                    guid = "acc-2",
                    name = "Savings",
                    accountType = "BANK",
                    fullPath = "Assets:Savings",
                    isSelectable = true,
                )
            accountsDao.insert(listOf(acc1, acc2))

            settings.setLastSelectedAccountGuid("acc-2")

            val viewModel = RegisterViewModel(mainRepository, settings)

            val state = viewModel.viewState.first { it.selectedAccountGuid == "acc-2" }
            assertEquals("acc-2", state.selectedAccountGuid)
            assertEquals("acc-2", settings.getLastSelectedAccountGuid())
        }

    @Test
    fun `keeps saved account guid when accounts are initially empty`() =
        runTest {
            settings.setLastSelectedAccountGuid("acc-2")

            val viewModel = RegisterViewModel(mainRepository, settings)
            // Wait until init reads saved guid while accounts are still empty
            viewModel.viewState.first { it.selectedAccountGuid == "acc-2" && it.selectableAccounts.isEmpty() }

            val acc1 =
                Account(
                    guid = "acc-1",
                    name = "Checking",
                    accountType = "BANK",
                    fullPath = "Assets:Checking",
                    isSelectable = true,
                )
            val acc2 =
                Account(
                    guid = "acc-2",
                    name = "Savings",
                    accountType = "BANK",
                    fullPath = "Assets:Savings",
                    isSelectable = true,
                )
            accountsDao.insert(listOf(acc1, acc2))

            val state = viewModel.viewState.first { it.selectableAccounts.size == 2 }
            assertEquals("acc-2", state.selectedAccountGuid)
            assertEquals("acc-2", settings.getLastSelectedAccountGuid())
        }

    @Test
    fun `falls back to first selectable account if saved guid is missing or not selectable`() =
        runTest {
            val acc1 =
                Account(
                    guid = "acc-1",
                    name = "Checking",
                    accountType = "BANK",
                    fullPath = "Assets:Checking",
                    isSelectable = true,
                )
            val acc2 =
                Account(guid = "acc-2", name = "Root", accountType = "ROOT", fullPath = "Root", isSelectable = false)
            accountsDao.insert(listOf(acc1, acc2))

            settings.setLastSelectedAccountGuid("acc-invalid")

            val viewModel = RegisterViewModel(mainRepository, settings)

            val state = viewModel.viewState.first { it.selectedAccountGuid == "acc-1" }
            assertEquals("acc-1", state.selectedAccountGuid)
            assertEquals("acc-1", settings.getLastSelectedAccountGuid())
        }

    @Test
    fun `selectAccount updates selectedAccountGuid and persists to settings`() =
        runTest {
            val acc1 =
                Account(
                    guid = "acc-1",
                    name = "Checking",
                    accountType = "BANK",
                    fullPath = "Assets:Checking",
                    isSelectable = true,
                )
            val acc2 =
                Account(
                    guid = "acc-2",
                    name = "Savings",
                    accountType = "BANK",
                    fullPath = "Assets:Savings",
                    isSelectable = true,
                )
            accountsDao.insert(listOf(acc1, acc2))

            val viewModel = RegisterViewModel(mainRepository, settings)
            viewModel.viewState.first { it.selectedAccountGuid == "acc-1" }

            viewModel.selectAccount("acc-2")

            val state = viewModel.viewState.first { it.selectedAccountGuid == "acc-2" }
            assertEquals("acc-2", state.selectedAccountGuid)
            assertEquals("acc-2", settings.getLastSelectedAccountGuid())
        }

    @Test
    fun `toggleSortOrder toggles sortDescending`() =
        runTest {
            val acc1 =
                Account(
                    guid = "acc-1",
                    name = "Checking",
                    accountType = "BANK",
                    fullPath = "Assets:Checking",
                    isSelectable = true,
                )
            accountsDao.insert(listOf(acc1))

            val viewModel = RegisterViewModel(mainRepository, settings)
            val initialState = viewModel.viewState.first { it.selectedAccountGuid == "acc-1" }
            assertTrue(initialState.sortDescending)

            viewModel.toggleSortOrder()

            val toggledState = viewModel.viewState.first { !it.sortDescending }
            assertFalse(toggledState.sortDescending)
        }

    @Test
    fun `onSearchTextChanged updates searchText`() =
        runTest {
            val acc1 =
                Account(
                    guid = "acc-1",
                    name = "Checking",
                    accountType = "BANK",
                    fullPath = "Assets:Checking",
                    isSelectable = true,
                )
            accountsDao.insert(listOf(acc1))

            val viewModel = RegisterViewModel(mainRepository, settings)
            viewModel.viewState.first { it.selectedAccountGuid == "acc-1" }

            viewModel.onSearchTextChanged("groceries")

            val state = viewModel.viewState.first { it.searchText == "groceries" }
            assertEquals("groceries", state.searchText)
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
