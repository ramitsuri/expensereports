package com.ramitsuri.expensereports.repository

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
import com.ramitsuri.expensereports.network.UnknownErrorException
import com.ramitsuri.expensereports.network.api.Api
import com.ramitsuri.expensereports.network.api.TransactionChangesResponse
import com.ramitsuri.expensereports.settings.Settings
import com.ramitsuri.expensereports.testutils.BaseTest
import com.ramitsuri.expensereports.testutils.TestClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.component.inject
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MainRepositoryTest : BaseTest() {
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
    fun `refresh syncs accounts and transactions even when runInfo is null`() =
        runTest {
            val initialLastFetch = LocalDateTime.parse("2025-01-01T08:00:00").toInstant(timeZone)
            val initialFullFetch = LocalDateTime.parse("2024-12-01T08:00:00").toInstant(timeZone)
            settings.setLastFetchTime(initialLastFetch)
            settings.setLastFullFetchTime(initialFullFetch)
            fakeApi.getRunInfoResult = Result.failure(UnknownErrorException())

            mainRepository.refresh(forced = false)

            assertEquals(1, fakeApi.getAccountsCalls)
            assertEquals(1, fakeApi.getTransactionChangesCalls)
            assertEquals(1, fakeApi.getRunInfoCalls)
            assertEquals(0, fakeApi.getCurrentBalancesCalls)
            assertEquals(0, fakeApi.getReportsCalls)
            assertEquals(initialLastFetch, settings.getLastFetchTime())
            assertEquals(initialFullFetch, settings.getLastFullFetchTime())
        }

    @Test
    fun `refresh does not bump lastFetchTime or lastFullFetchTime when gated refresh is skipped`() =
        runTest {
            val initialLastFetch = LocalDateTime.parse("2025-01-01T12:00:00").toInstant(timeZone)
            val initialFullFetch = LocalDateTime.parse("2024-11-01T12:00:00").toInstant(timeZone)
            settings.setLastFetchTime(initialLastFetch)
            settings.setLastFullFetchTime(initialFullFetch)
            fakeApi.getRunInfoResult =
                Result.success(
                    RunInfo(
                        fileLastModifiedTime = LocalDateTime.parse("2025-01-01T10:00:00").toInstant(timeZone),
                        lastRunTime = LocalDateTime.parse("2025-01-01T10:00:00").toInstant(timeZone),
                    ),
                )

            mainRepository.refresh(forced = false)

            assertEquals(0, fakeApi.getCurrentBalancesCalls)
            assertEquals(0, fakeApi.getReportsCalls)
            assertEquals(initialLastFetch, settings.getLastFetchTime())
            assertEquals(initialFullFetch, settings.getLastFullFetchTime())
        }

    @Test
    fun `full sync populates database and updates epoch and lastTxSeq`() =
        runTest {
            val account =
                Account(
                    guid = "acc-1",
                    name = "Groceries",
                    accountType = "EXPENSE",
                    fullPath = "Expenses:Groceries",
                )
            val tx =
                Transaction(
                    id = "tx-1",
                    date = LocalDate(2025, 1, 1),
                    description = "Store",
                    splits =
                        listOf(
                            TransactionSplit(
                                guid = "s1",
                                accountGuid = "acc-1",
                                accountName = "Groceries",
                                valueNum = 5000L,
                                valueDenom = 100L,
                            ),
                            TransactionSplit(
                                guid = "s2",
                                accountGuid = "acc-bank",
                                accountName = "Checking",
                                valueNum = -5000L,
                                valueDenom = 100L,
                            ),
                        ),
                )

            fakeApi.getAccountsResult = Result.success(listOf(account))
            fakeApi.getTransactionChangesResult =
                Result.success(
                    TransactionChangesResponse(
                        epoch = "epoch-100",
                        latestSeq = 42L,
                        fullSyncRequired = true,
                        upserted = listOf(tx),
                        deletedGuids = emptyList(),
                    ),
                )

            mainRepository.refresh(forced = false)

            assertEquals("epoch-100", settings.getTxSyncEpoch())
            assertEquals(42L, settings.getLastTxSeq())

            val savedAccounts = mainRepository.getAccounts().first()
            assertEquals(1, savedAccounts.size)
            assertEquals("acc-1", savedAccounts[0].guid)

            val savedTxs = transactionsDao.getAll().first()
            assertEquals(1, savedTxs.size)
            assertEquals("tx-1", savedTxs[0].id)
            assertEquals(2, savedTxs[0].splits.size)
        }

    @Test
    fun `delta sync sends saved epoch and seq and applies upsert and tombstone delete`() =
        runTest {
            settings.setTxSyncEpoch("epoch-100")
            settings.setLastTxSeq(42L)

            val initialTx1 =
                Transaction(
                    id = "tx-1",
                    date = LocalDate(2025, 1, 1),
                    description = "Item 1",
                    splits = listOf(TransactionSplit(guid = "s1", valueNum = 1000L)),
                )
            val initialTx2 =
                Transaction(
                    id = "tx-2",
                    date = LocalDate(2025, 1, 2),
                    description = "Item 2",
                    splits = listOf(TransactionSplit(guid = "s2", valueNum = 2000L)),
                )
            transactionsDao.insert(listOf(initialTx1, initialTx2))

            val updatedTx2 =
                Transaction(
                    id = "tx-2",
                    date = LocalDate(2025, 1, 2),
                    description = "Item 2 Updated",
                    splits = listOf(TransactionSplit(guid = "s2-new", valueNum = 2500L)),
                )
            val newTx3 =
                Transaction(
                    id = "tx-3",
                    date = LocalDate(2025, 1, 3),
                    description = "Item 3",
                    splits = listOf(TransactionSplit(guid = "s3", valueNum = 3000L)),
                )

            fakeApi.getTransactionChangesResult =
                Result.success(
                    TransactionChangesResponse(
                        epoch = "epoch-100",
                        latestSeq = 45L,
                        fullSyncRequired = false,
                        upserted = listOf(updatedTx2, newTx3),
                        deletedGuids = listOf("tx-1"),
                    ),
                )

            mainRepository.refresh(forced = false)

            assertEquals(42L, fakeApi.lastSinceSeq)
            assertEquals("epoch-100", fakeApi.lastEpoch)
            assertEquals(45L, settings.getLastTxSeq())

            val savedTxs = transactionsDao.getAll().first()
            assertEquals(2, savedTxs.size)
            val ids = savedTxs.map { it.id }.toSet()
            assertTrue("tx-1" !in ids)
            assertTrue("tx-2" in ids)
            assertTrue("tx-3" in ids)

            val savedTx2 = savedTxs.first { it.id == "tx-2" }
            assertEquals("Item 2 Updated", savedTx2.description)
            assertEquals("s2-new", savedTx2.splits[0].guid)
        }

    @Test
    fun `epoch mismatch triggers full sync replacing all cached transactions`() =
        runTest {
            settings.setTxSyncEpoch("epoch-old")
            settings.setLastTxSeq(10L)

            val oldTx =
                Transaction(id = "old-tx", date = LocalDate(2025, 1, 1), description = "Old", splits = emptyList())
            transactionsDao.insert(listOf(oldTx))

            val newTx =
                Transaction(id = "new-tx", date = LocalDate(2025, 1, 2), description = "New", splits = emptyList())
            fakeApi.getTransactionChangesResult =
                Result.success(
                    TransactionChangesResponse(
                        epoch = "epoch-new",
                        latestSeq = 1L,
                        fullSyncRequired = true,
                        upserted = listOf(newTx),
                        deletedGuids = emptyList(),
                    ),
                )

            mainRepository.refresh(forced = false)

            assertEquals("epoch-new", settings.getTxSyncEpoch())
            assertEquals(1L, settings.getLastTxSeq())

            val savedTxs = transactionsDao.getAll().first()
            assertEquals(1, savedTxs.size)
            assertEquals("new-tx", savedTxs[0].id)
        }

    @Test
    fun `failed network response leaves cached data and sync cursor untouched`() =
        runTest {
            settings.setTxSyncEpoch("epoch-1")
            settings.setLastTxSeq(10L)

            val existingTx =
                Transaction(id = "tx-1", date = LocalDate(2025, 1, 1), description = "Tx", splits = emptyList())
            transactionsDao.insert(listOf(existingTx))

            fakeApi.getTransactionChangesResult = Result.failure(UnknownErrorException())

            mainRepository.refresh(forced = false)

            assertEquals("epoch-1", settings.getTxSyncEpoch())
            assertEquals(10L, settings.getLastTxSeq())

            val savedTxs = transactionsDao.getAll().first()
            assertEquals(1, savedTxs.size)
        }

    @Test
    fun `forced refresh sends null sinceSeq and epoch`() =
        runTest {
            settings.setTxSyncEpoch("epoch-1")
            settings.setLastTxSeq(10L)

            mainRepository.refresh(forced = true)

            assertNull(fakeApi.lastSinceSeq)
            assertNull(fakeApi.lastEpoch)
        }

    @Test
    fun `fromSplits and toSplits exclude 0-amount memo splits`() =
        runTest {
            val tx =
                Transaction(
                    id = "tx-splits",
                    date = LocalDate(2025, 1, 1),
                    description = "Multi-split",
                    splits =
                        listOf(
                            TransactionSplit(guid = "s1", accountName = "Bank", valueNum = -10000L),
                            TransactionSplit(guid = "s2", accountName = "Food", valueNum = 10000L),
                            TransactionSplit(guid = "s3", accountName = "Memo", valueNum = 0L),
                        ),
                )

            assertEquals(1, tx.fromSplits().size)
            assertEquals("Bank", tx.fromSplits()[0].accountName)

            assertEquals(1, tx.toSplits().size)
            assertEquals("Food", tx.toSplits()[0].accountName)

            assertEquals(3, tx.allSplits.size)
            assertEquals(BigDecimal("100.00"), tx.total)
        }

    @Test
    fun `getAccountRegister computes running balances ascending before reversing for orderDescending`() =
        runTest {
            val account =
                Account(
                    guid = "acc-bank",
                    name = "Checking",
                    accountType = "BANK",
                    fullPath = "Assets:Checking",
                )
            accountsDao.insert(listOf(account))

            val tx1 =
                Transaction(
                    id = "tx-1",
                    date = LocalDate(2025, 1, 1),
                    description = "Deposit",
                    sortKey = "20250101-tx1",
                    splits =
                        listOf(
                            TransactionSplit(
                                guid = "s1",
                                accountGuid = "acc-bank",
                                accountName = "Checking",
                                valueNum = 10000L,
                            ),
                            TransactionSplit(
                                guid = "s2",
                                accountGuid = "acc-income",
                                accountName = "Salary",
                                valueNum = -10000L,
                            ),
                        ),
                )
            val tx2 =
                Transaction(
                    id = "tx-2",
                    date = LocalDate(2025, 1, 2),
                    description = "Groceries",
                    sortKey = "20250102-tx2",
                    splits =
                        listOf(
                            TransactionSplit(
                                guid = "s3",
                                accountGuid = "acc-bank",
                                accountName = "Checking",
                                valueNum = -3000L,
                            ),
                            TransactionSplit(
                                guid = "s4",
                                accountGuid = "acc-exp",
                                accountName = "Groceries",
                                valueNum = 3000L,
                            ),
                        ),
                )
            transactionsDao.insert(listOf(tx1, tx2))

            val regDesc = mainRepository.getAccountRegister("acc-bank", orderDescending = true).first()
            assertEquals("acc-bank", regDesc.account?.guid)
            assertEquals(7000L, regDesc.totalBalanceCents)
            assertEquals(2, regDesc.totalTransactionCount)
            assertEquals(2, regDesc.matchingCount)
            assertEquals(2, regDesc.rows.size)

            assertEquals("tx-2", regDesc.rows[0].transaction.id)
            assertEquals(-3000L, regDesc.rows[0].netAmountCents)
            assertEquals(7000L, regDesc.rows[0].runningBalanceCents)

            assertEquals("tx-1", regDesc.rows[1].transaction.id)
            assertEquals(10000L, regDesc.rows[1].netAmountCents)
            assertEquals(10000L, regDesc.rows[1].runningBalanceCents)

            val regAsc = mainRepository.getAccountRegister("acc-bank", orderDescending = false).first()
            assertEquals("tx-1", regAsc.rows[0].transaction.id)
            assertEquals(10000L, regAsc.rows[0].runningBalanceCents)

            assertEquals("tx-2", regAsc.rows[1].transaction.id)
            assertEquals(7000L, regAsc.rows[1].runningBalanceCents)
        }

    @Test
    fun `getAccountRegister preserves true historical running balance when searchQuery is applied`() =
        runTest {
            val account =
                Account(
                    guid = "acc-bank",
                    name = "Checking",
                    accountType = "BANK",
                    fullPath = "Assets:Checking",
                )
            accountsDao.insert(listOf(account))

            val tx1 =
                Transaction(
                    id = "tx-1",
                    date = LocalDate(2025, 1, 1),
                    description = "Deposit Salary",
                    sortKey = "20250101-tx1",
                    splits =
                        listOf(
                            TransactionSplit(
                                guid = "s1",
                                accountGuid = "acc-bank",
                                accountName = "Checking",
                                valueNum = 10000L,
                            ),
                            TransactionSplit(
                                guid = "s2",
                                accountGuid = "acc-inc",
                                accountName = "Salary",
                                valueNum = -10000L,
                            ),
                        ),
                )
            val tx2 =
                Transaction(
                    id = "tx-2",
                    date = LocalDate(2025, 1, 2),
                    description = "Whole Foods",
                    sortKey = "20250102-tx2",
                    num = "101",
                    splits =
                        listOf(
                            TransactionSplit(
                                guid = "s3",
                                accountGuid = "acc-bank",
                                accountName = "Checking",
                                valueNum = -2000L,
                            ),
                            TransactionSplit(
                                guid = "s4",
                                accountGuid = "acc-exp",
                                accountName = "Groceries",
                                valueNum = 2000L,
                                memo = "Weekly groceries",
                            ),
                        ),
                )
            val tx3 =
                Transaction(
                    id = "tx-3",
                    date = LocalDate(2025, 1, 3),
                    description = "Electric Bill",
                    sortKey = "20250103-tx3",
                    splits =
                        listOf(
                            TransactionSplit(
                                guid = "s5",
                                accountGuid = "acc-bank",
                                accountName = "Checking",
                                valueNum = -1500L,
                            ),
                            TransactionSplit(
                                guid = "s6",
                                accountGuid = "acc-util",
                                accountName = "Utilities",
                                valueNum = 1500L,
                            ),
                        ),
                )
            transactionsDao.insert(listOf(tx1, tx2, tx3))

            val regFilteredByMemo = mainRepository.getAccountRegister("acc-bank", searchQuery = "weekly").first()
            assertEquals(3, regFilteredByMemo.totalTransactionCount)
            assertEquals(1, regFilteredByMemo.matchingCount)
            assertEquals(1, regFilteredByMemo.rows.size)
            assertEquals("tx-2", regFilteredByMemo.rows[0].transaction.id)
            assertEquals(8000L, regFilteredByMemo.rows[0].runningBalanceCents)

            val regFilteredByNum = mainRepository.getAccountRegister("acc-bank", searchQuery = "101").first()
            assertEquals(1, regFilteredByNum.matchingCount)
            assertEquals("tx-2", regFilteredByNum.rows[0].transaction.id)
            assertEquals(8000L, regFilteredByNum.rows[0].runningBalanceCents)

            val regFilteredByDesc = mainRepository.getAccountRegister("acc-bank", searchQuery = "salary").first()
            assertEquals(1, regFilteredByDesc.matchingCount)
            assertEquals("tx-1", regFilteredByDesc.rows[0].transaction.id)
            assertEquals(10000L, regFilteredByDesc.rows[0].runningBalanceCents)
        }

    private class FakeApi : Api {
        var getAccountsResult: Result<List<Account>> = Result.success(emptyList())
        var getTransactionChangesResult: Result<TransactionChangesResponse> =
            Result.success(
                TransactionChangesResponse(
                    epoch = "epoch-1",
                    latestSeq = 10L,
                    fullSyncRequired = true,
                    upserted = emptyList(),
                    deletedGuids = emptyList(),
                ),
            )
        var getCurrentBalancesResult: Result<List<CurrentBalance>> = Result.success(emptyList())
        var getReportsResult: Result<List<Report>> = Result.success(emptyList())
        var getRunInfoResult: Result<RunInfo> = Result.failure(UnknownErrorException())
        var getClientConfigResult: Result<ClientConfig> = Result.success(ClientConfig())

        var getAccountsCalls = 0
        var getTransactionChangesCalls = 0
        var getCurrentBalancesCalls = 0
        var getReportsCalls = 0
        var getRunInfoCalls = 0
        var getClientConfigCalls = 0

        var lastSinceSeq: Long? = null
        var lastEpoch: String? = null

        var getTransactionsDeferred: CompletableDeferred<Unit>? = null

        override suspend fun getAccounts(baseUrl: String): Result<List<Account>> {
            getAccountsCalls++
            return getAccountsResult
        }

        override suspend fun getTransactionChanges(
            baseUrl: String,
            sinceSeq: Long?,
            epoch: String?,
        ): Result<TransactionChangesResponse> {
            getTransactionChangesCalls++
            lastSinceSeq = sinceSeq
            lastEpoch = epoch
            getTransactionsDeferred?.await()
            return getTransactionChangesResult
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
