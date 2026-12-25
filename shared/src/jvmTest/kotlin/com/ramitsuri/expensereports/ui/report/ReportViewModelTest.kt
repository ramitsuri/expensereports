package com.ramitsuri.expensereports.ui.report

import com.ramitsuri.expensereports.database.dao.AccountsDao
import com.ramitsuri.expensereports.database.dao.CurrentBalancesDao
import com.ramitsuri.expensereports.database.dao.ReportsDao
import com.ramitsuri.expensereports.database.dao.TransactionsDao
import com.ramitsuri.expensereports.model.Account
import com.ramitsuri.expensereports.model.ClientConfig
import com.ramitsuri.expensereports.model.CurrentBalance
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Period
import com.ramitsuri.expensereports.model.Report
import com.ramitsuri.expensereports.model.ReportKind
import com.ramitsuri.expensereports.model.ReportNames
import com.ramitsuri.expensereports.model.RunInfo
import com.ramitsuri.expensereports.network.UnknownErrorException
import com.ramitsuri.expensereports.network.api.Api
import com.ramitsuri.expensereports.network.api.TransactionChangesResponse
import com.ramitsuri.expensereports.repository.MainRepository
import com.ramitsuri.expensereports.settings.Settings
import com.ramitsuri.expensereports.testutils.BaseTest
import com.ramitsuri.expensereports.testutils.TestClock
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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.component.inject
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReportViewModelTest : BaseTest() {
    private val settings by inject<Settings>()
    private val accountsDao by inject<AccountsDao>()
    private val transactionsDao by inject<TransactionsDao>()
    private val currentBalancesDao by inject<CurrentBalancesDao>()
    private val reportsDao by inject<ReportsDao>()
    private val clock by inject<TestClock>()
    private val timeZone by inject<TimeZone>()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mainRepository: MainRepository
    private lateinit var viewModel: ReportViewModel

    private val dec2025 = MonthYear(Month.DECEMBER, 2025)
    private val jan2026 = MonthYear(Month.JANUARY, 2026)
    private val feb2026 = MonthYear(Month.FEBRUARY, 2026)
    private val mar2026 = MonthYear(Month.MARCH, 2026)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        clock.timeZone = timeZone
        clock.nowLocal = "2026-03-15T12:00:00"
        mainRepository =
            MainRepository(
                api = FakeApi(),
                accountsDao = accountsDao,
                transactionsDao = transactionsDao,
                currentBalancesDao = currentBalancesDao,
                reportsDao = reportsDao,
                settings = settings,
                clock = clock,
                timeZone = timeZone,
            )
        viewModel =
            ReportViewModel(
                mainRepository = mainRepository,
                clock = clock,
                timeZone = timeZone,
            )
    }

    @After
    fun tearDownDispatcher() {
        Dispatchers.resetMain()
    }

    private suspend fun insertSampleReports() {
        reportsDao.insert(
            listOf(
                Report(
                    name = ReportNames.AfterDeductionsExpenses.name,
                    withCumulativeBalance = false,
                    accounts =
                        listOf(
                            Report.Account(
                                name = "Expenses",
                                order = 0,
                                monthTotals =
                                    mapOf(
                                        dec2025 to BigDecimal("900"),
                                        jan2026 to BigDecimal("1000"),
                                        feb2026 to BigDecimal("1200"),
                                        mar2026 to BigDecimal("1500"),
                                    ),
                            ),
                            Report.Account(
                                name = "Expenses:Food",
                                order = 1,
                                monthTotals =
                                    mapOf(
                                        dec2025 to BigDecimal("400"),
                                        jan2026 to BigDecimal("400"),
                                        feb2026 to BigDecimal("500"),
                                        mar2026 to BigDecimal("600"),
                                    ),
                            ),
                            Report.Account(
                                name = "Expenses:Food:Groceries",
                                order = 2,
                                monthTotals =
                                    mapOf(
                                        dec2025 to BigDecimal("300"),
                                        jan2026 to BigDecimal("300"),
                                        feb2026 to BigDecimal("350"),
                                        mar2026 to BigDecimal("400"),
                                    ),
                            ),
                            Report.Account(
                                name = "Expenses:Food:Dining",
                                order = 3,
                                monthTotals =
                                    mapOf(
                                        dec2025 to BigDecimal("100"),
                                        jan2026 to BigDecimal("100"),
                                        feb2026 to BigDecimal("150"),
                                        mar2026 to BigDecimal("200"),
                                    ),
                            ),
                        ),
                ),
                Report(
                    name = ReportNames.Assets.name,
                    withCumulativeBalance = true,
                    accounts =
                        listOf(
                            Report.Account(
                                name = "Assets",
                                order = 0,
                                monthTotals =
                                    mapOf(
                                        feb2026 to BigDecimal("10000"),
                                        mar2026 to BigDecimal("11500"),
                                    ),
                            ),
                        ),
                ),
                Report(
                    name = ReportNames.Income.name,
                    withCumulativeBalance = false,
                    accounts = emptyList(),
                ),
            ),
        )
    }

    @Test
    fun `drill down and breadcrumb navigation update current node and visible rows`() =
        runTest(testDispatcher) {
            runBlocking { insertSampleReports() }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            val initial = viewModel.viewState.first { !it.isLoading }
            assertNotNull(initial.tree)
            assertEquals(ReportKind.Flow, initial.tree.kind)
            assertEquals(emptyList(), initial.breadcrumbs)
            assertEquals(listOf("Food"), initial.visibleRows.map { it.displayName })

            viewModel.onDrillDown("Expenses:Food")
            runCurrent()
            val drilled = viewModel.viewState.first { it.breadcrumbs.size == 1 }
            assertEquals(listOf("Expenses:Food"), drilled.breadcrumbs)
            assertEquals("Food", drilled.currentNode?.displayName)
            assertEquals(listOf("Groceries", "Dining"), drilled.visibleRows.map { it.displayName })

            assertTrue(viewModel.onNavigateUp())
            runCurrent()
            val backAtRoot = viewModel.viewState.first { it.breadcrumbs.isEmpty() }
            assertEquals("Expenses", backAtRoot.currentNode?.displayName)
            assertFalse(viewModel.onNavigateUp())
        }

    @Test
    fun `single month selection loads trailing history for comparison delta`() =
        runTest(testDispatcher) {
            runBlocking { insertSampleReports() }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            viewModel.onPeriodSelected(Period.SingleMonth(mar2026))
            runCurrent()

            val state = viewModel.viewState.first { !it.isLoading && it.selectedPeriod == Period.SingleMonth(mar2026) }
            val tree = assertNotNull(state.tree)
            assertTrue(tree.isSingleMonth)
            assertEquals(0, tree.root.summary.totalOrEnding.compareTo(BigDecimal("1500")))
            // Mar (1500) - Feb (1200) = 300
            assertEquals(0, tree.root.summary.comparisonDelta!!.compareTo(BigDecimal("300")))
            assertEquals("vs prev mo", tree.root.summary.comparisonLabel)
        }

    @Test
    fun `onReportSelected string matches case and space insensitively and resets breadcrumbs`() =
        runTest(testDispatcher) {
            runBlocking { insertSampleReports() }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            viewModel.viewState.first { !it.isLoading }
            viewModel.onDrillDown("Expenses:Food")
            runCurrent()
            viewModel.viewState.first { it.breadcrumbs.size == 1 }

            viewModel.onReportSelected("after deduction expenses")
            runCurrent()
            assertEquals(ReportNames.AfterDeductionsExpenses, viewModel.viewState.value.selectedReport)

            viewModel.onReportSelected("assets")
            runCurrent()
            val assetsState = viewModel.viewState.first { !it.isLoading && it.selectedReport == ReportNames.Assets }
            assertEquals(ReportKind.Balance, assetsState.tree?.kind)
            assertEquals(emptyList(), assetsState.breadcrumbs)
        }

    @Test
    fun `empty report emits empty state without throwing`() =
        runTest(testDispatcher) {
            runBlocking { insertSampleReports() }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            viewModel.onReportSelected(ReportNames.Income)
            runCurrent()

            val state = viewModel.viewState.first { !it.isLoading && it.selectedReport == ReportNames.Income }
            assertTrue(state.isEmpty)
        }

    @Test
    fun `detail selection opens node and dismiss clears it`() =
        runTest(testDispatcher) {
            runBlocking { insertSampleReports() }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            viewModel.viewState.first { !it.isLoading }
            viewModel.onDetailSelected("Expenses:Food:Groceries")
            runCurrent()

            val selected = viewModel.viewState.first { it.detailState != null }
            assertEquals("Groceries", selected.detailState?.node?.displayName)
            assertEquals("Expenses:Food:Groceries", selected.detailState?.node?.fullPath)
            assertNull(selected.detailState?.focusedMonth)

            viewModel.onDismissDetail()
            runCurrent()

            val dismissed = viewModel.viewState.first { it.detailState == null }
            assertNull(dismissed.detailState)
        }

    @Test
    fun `toggle focused month highlights month, toggles off, and clears on dismiss or switch`() =
        runTest(testDispatcher) {
            runBlocking { insertSampleReports() }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            viewModel.viewState.first { !it.isLoading }
            viewModel.onDetailSelected("Expenses:Food:Groceries")
            runCurrent()
            viewModel.viewState.first { it.detailState != null }

            viewModel.onToggleFocusedMonth(feb2026)
            runCurrent()
            val focused = viewModel.viewState.first { it.detailState?.focusedMonth == feb2026 }
            assertEquals(feb2026, focused.detailState?.focusedMonth)

            // Tapping same month again clears focus
            viewModel.onToggleFocusedMonth(feb2026)
            runCurrent()
            val cleared = viewModel.viewState.first { it.detailState?.focusedMonth == null }
            assertNull(cleared.detailState?.focusedMonth)

            // Focus one month, then switch to another account -> focus clears
            viewModel.onToggleFocusedMonth(mar2026)
            runCurrent()
            viewModel.viewState.first { it.detailState?.focusedMonth == mar2026 }

            viewModel.onDetailSelected("Expenses:Food:Dining")
            runCurrent()
            val switched = viewModel.viewState.first { it.detailState?.node?.displayName == "Dining" }
            assertNull(switched.detailState?.focusedMonth)
        }

    @Test
    fun `detail resolves navigation target for balance, flow, and virtual or unmatched accounts`() =
        runTest(testDispatcher) {
            runBlocking {
                insertSampleReports()
                reportsDao.insert(
                    listOf(
                        Report(
                            name = ReportNames.Income.name,
                            withCumulativeBalance = false,
                            accounts =
                                listOf(
                                    Report.Account(
                                        name = "Income:Salary",
                                        order = 0,
                                        monthTotals = mapOf(mar2026 to BigDecimal("5000")),
                                    ),
                                ),
                        ),
                        Report(
                            name = ReportNames.NetWorth.name,
                            withCumulativeBalance = true,
                            accounts =
                                listOf(
                                    Report.Account(
                                        name = "Net Worth",
                                        order = 0,
                                        monthTotals = mapOf(mar2026 to BigDecimal("25000")),
                                    ),
                                ),
                        ),
                        Report(
                            name = ReportNames.Assets.name,
                            withCumulativeBalance = true,
                            accounts =
                                listOf(
                                    Report.Account(
                                        name = "Assets",
                                        order = 0,
                                        monthTotals = mapOf(mar2026 to BigDecimal("11500")),
                                    ),
                                    Report.Account(
                                        name = "Assets:Checking",
                                        order = 1,
                                        monthTotals = mapOf(mar2026 to BigDecimal("11500")),
                                    ),
                                ),
                        ),
                    ),
                )
                accountsDao.insert(
                    listOf(
                        Account(
                            guid = "acc-groceries",
                            name = "Groceries",
                            accountType = "EXPENSE",
                            fullPath = "Expenses:Food:Groceries",
                            isSelectable = false,
                        ),
                        Account(
                            guid = "acc-salary",
                            name = "Salary",
                            accountType = "INCOME",
                            fullPath = "Income:Salary",
                            isSelectable = false,
                        ),
                        Account(
                            guid = "acc-checking",
                            name = "Checking",
                            accountType = "BANK",
                            fullPath = "Assets:Checking",
                            isSelectable = true,
                        ),
                        Account(
                            guid = "acc-assets-root",
                            name = "Assets",
                            accountType = "ASSET",
                            fullPath = "Assets",
                            isSelectable = false,
                            placeholder = true,
                        ),
                    ),
                )
            }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            // Expense flow -> TransactionSearch with toAccount and selected period dates (YTD Jan-Mar 2026)
            viewModel.viewState.first { !it.isLoading }
            viewModel.onDetailSelected("Expenses:Food:Groceries")
            runCurrent()
            val expenseDetail =
                viewModel.viewState.first {
                    it.detailState?.node?.fullPath == "Expenses:Food:Groceries"
                }
            assertEquals(
                ReportNavigationTarget.TransactionSearch(
                    fromAccount = null,
                    toAccount = "Expenses:Food:Groceries",
                    startDate = LocalDate(2026, Month.JANUARY, 1),
                    endDate = LocalDate(2026, Month.MARCH, 31),
                ),
                expenseDetail.detailState?.navigationTarget,
            )

            // Income flow -> TransactionSearch with fromAccount
            viewModel.onReportSelected(ReportNames.Income)
            runCurrent()
            viewModel.viewState.first { !it.isLoading && it.selectedReport == ReportNames.Income }
            viewModel.onDetailSelected("Income:Salary")
            runCurrent()
            val incomeDetail = viewModel.viewState.first { it.detailState?.node?.fullPath == "Income:Salary" }
            assertEquals(
                ReportNavigationTarget.TransactionSearch(
                    fromAccount = "Income:Salary",
                    toAccount = null,
                    startDate = LocalDate(2026, Month.JANUARY, 1),
                    endDate = LocalDate(2026, Month.MARCH, 31),
                ),
                incomeDetail.detailState?.navigationTarget,
            )

            // Selectable balance account -> Register
            viewModel.onReportSelected(ReportNames.Assets)
            runCurrent()
            viewModel.viewState.first { !it.isLoading && it.selectedReport == ReportNames.Assets }
            viewModel.onDetailSelected("Assets:Checking")
            runCurrent()
            val checkingDetail = viewModel.viewState.first { it.detailState?.node?.fullPath == "Assets:Checking" }
            assertEquals(
                ReportNavigationTarget.Register(accountGuid = "acc-checking"),
                checkingDetail.detailState?.navigationTarget,
            )

            // Placeholder balance account -> null (cannot open in Register)
            viewModel.onDetailSelected("Assets")
            runCurrent()
            val assetsRootDetail = viewModel.viewState.first { it.detailState?.node?.fullPath == "Assets" }
            assertNull(assetsRootDetail.detailState?.navigationTarget)

            // Consolidated Net Worth row with no synced account -> null
            viewModel.onReportSelected(ReportNames.NetWorth)
            runCurrent()
            viewModel.viewState.first { !it.isLoading && it.selectedReport == ReportNames.NetWorth }
            viewModel.onDetailSelected("Net Worth")
            runCurrent()
            val netWorthDetail = viewModel.viewState.first { it.detailState?.node?.fullPath == "Net Worth" }
            assertNull(netWorthDetail.detailState?.navigationTarget)
        }

    @Test
    fun `savings rate view state exposes derived summary for period and single month`() =
        runTest(testDispatcher) {
            runBlocking {
                reportsDao.insert(
                    listOf(
                        Report(
                            name = ReportNames.SavingsRate.name,
                            withCumulativeBalance = false,
                            accounts =
                                listOf(
                                    Report.Account(
                                        name = "Income",
                                        order = 0,
                                        monthTotals =
                                            mapOf(
                                                jan2026 to BigDecimal("10000"),
                                                feb2026 to BigDecimal("10000"),
                                                mar2026 to BigDecimal("1000"),
                                            ),
                                    ),
                                    Report.Account(
                                        name = "Taxes",
                                        order = 1,
                                        monthTotals =
                                            mapOf(
                                                jan2026 to BigDecimal("2000"),
                                                feb2026 to BigDecimal("2000"),
                                                mar2026 to BigDecimal("1000"),
                                            ),
                                    ),
                                    Report.Account(
                                        name = "Expenses",
                                        order = 2,
                                        monthTotals =
                                            mapOf(
                                                jan2026 to BigDecimal("6000"),
                                                feb2026 to BigDecimal("4000"),
                                                mar2026 to BigDecimal("500"),
                                            ),
                                    ),
                                ),
                        ),
                    ),
                )
            }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            viewModel.onReportSelected(ReportNames.SavingsRate)
            runCurrent()

            val ytdState =
                viewModel.viewState.first {
                    !it.isLoading && it.selectedReport == ReportNames.SavingsRate
                }
            val ytdSummary = assertNotNull(ytdState.tree?.savingsRateSummary)
            // Jan-Mar: Income = 21000, Taxes = 5000 -> afterTax = 16000, Expenses = 10500 -> netSaved = 5500
            assertEquals(0, ytdSummary.afterTaxIncome.compareTo(BigDecimal("16000")))
            assertEquals(0, ytdSummary.netSaved.compareTo(BigDecimal("5500")))
            assertEquals(
                0,
                ytdSummary.savingsRatePercent
                    .setScale(2, java.math.RoundingMode.HALF_EVEN)
                    .compareTo(BigDecimal("34.38")),
            )

            // Single month with zero after-tax income (Mar: 1000 - 1000 = 0)
            viewModel.onPeriodSelected(Period.SingleMonth(mar2026))
            runCurrent()
            val marState =
                viewModel.viewState.first {
                    !it.isLoading &&
                        it.selectedReport == ReportNames.SavingsRate &&
                        it.selectedPeriod == Period.SingleMonth(mar2026)
                }
            val marSummary = assertNotNull(marState.tree?.savingsRateSummary)
            assertEquals(0, marSummary.afterTaxIncome.compareTo(BigDecimal.ZERO))
            assertEquals(0, marSummary.netSaved.compareTo(BigDecimal("-500")))
            assertEquals(0, marSummary.savingsRatePercent.compareTo(BigDecimal.ZERO))
        }

    @Test
    fun `net worth view state exposes single series summary and toggles focused month without detail sheet`() =
        runTest(testDispatcher) {
            runBlocking {
                reportsDao.insert(
                    listOf(
                        Report(
                            name = ReportNames.NetWorth.name,
                            withCumulativeBalance = true,
                            accounts =
                                listOf(
                                    Report.Account(
                                        name = "Net Worth",
                                        order = 0,
                                        monthTotals =
                                            mapOf(
                                                jan2026 to BigDecimal("100000"),
                                                feb2026 to BigDecimal("105000"),
                                                mar2026 to BigDecimal("112000"),
                                            ),
                                    ),
                                ),
                        ),
                    ),
                )
            }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            viewModel.onReportSelected(ReportNames.NetWorth)
            runCurrent()

            val state = viewModel.viewState.first { !it.isLoading && it.selectedReport == ReportNames.NetWorth }
            assertEquals(ReportKind.Balance, state.tree?.kind)
            assertEquals(0, state.tree!!.root.summary.totalOrEnding.compareTo(BigDecimal("112000")))
            assertEquals(0, state.tree.root.summary.periodChange!!.compareTo(BigDecimal("12000")))
            assertNull(state.detailState)
            assertNull(state.focusedMonth)

            viewModel.onToggleFocusedMonth(feb2026)
            runCurrent()
            val focused = viewModel.viewState.first { it.focusedMonth == feb2026 }
            assertEquals(feb2026, focused.focusedMonth)
            assertNull(focused.detailState)

            viewModel.onToggleFocusedMonth(feb2026)
            runCurrent()
            val cleared = viewModel.viewState.first { it.focusedMonth == null }
            assertNull(cleared.focusedMonth)
        }

    @Test
    fun `savings report with cumulative balance false aggregates contributions as flow in view model`() =
        runTest(testDispatcher) {
            runBlocking {
                reportsDao.insert(
                    listOf(
                        Report(
                            name = ReportNames.Savings.name,
                            withCumulativeBalance = false,
                            accounts =
                                listOf(
                                    Report.Account(
                                        name = "Savings",
                                        order = 0,
                                        monthTotals =
                                            mapOf(
                                                jan2026 to BigDecimal("1000"),
                                                feb2026 to BigDecimal("2000"),
                                                mar2026 to BigDecimal("3000"),
                                            ),
                                    ),
                                ),
                        ),
                    ),
                )
            }
            backgroundScope.launch { viewModel.viewState.collect {} }
            runCurrent()

            viewModel.onReportSelected(ReportNames.Savings)
            runCurrent()

            val state = viewModel.viewState.first { !it.isLoading && it.selectedReport == ReportNames.Savings }
            val tree = assertNotNull(state.tree)
            assertEquals(ReportKind.Flow, tree.kind)
            assertEquals(0, tree.root.summary.totalOrEnding.compareTo(BigDecimal("6000")))
            assertEquals(0, tree.root.summary.monthlyAvg!!.compareTo(BigDecimal("2000")))
        }

    private class FakeApi : Api {
        override suspend fun getAccounts(baseUrl: String): Result<List<Account>> = Result.success(emptyList())

        override suspend fun getTransactionChanges(
            baseUrl: String,
            sinceSeq: Long?,
            epoch: String?,
        ): Result<TransactionChangesResponse> = Result.failure(UnknownErrorException())

        override suspend fun getCurrentBalances(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<CurrentBalance>> = Result.success(emptyList())

        override suspend fun getReports(
            baseUrl: String,
            since: MonthYear,
        ): Result<List<Report>> = Result.success(emptyList())

        override suspend fun getRunInfo(baseUrl: String): Result<RunInfo> = Result.failure(UnknownErrorException())

        override suspend fun getClientConfig(baseUrl: String): Result<ClientConfig> = Result.success(ClientConfig())
    }
}
