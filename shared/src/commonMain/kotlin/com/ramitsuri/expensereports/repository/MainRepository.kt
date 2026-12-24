package com.ramitsuri.expensereports.repository

import com.ramitsuri.expensereports.database.dao.AccountsDao
import com.ramitsuri.expensereports.database.dao.CurrentBalancesDao
import com.ramitsuri.expensereports.database.dao.ReportsDao
import com.ramitsuri.expensereports.database.dao.TransactionsDao
import com.ramitsuri.expensereports.log.logI
import com.ramitsuri.expensereports.model.Account
import com.ramitsuri.expensereports.model.AccountRegisterData
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.RegisterRow
import com.ramitsuri.expensereports.model.RunInfo
import com.ramitsuri.expensereports.model.Transaction
import com.ramitsuri.expensereports.network.api.Api
import com.ramitsuri.expensereports.settings.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.math.BigDecimal
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class MainRepository internal constructor(
    private val api: Api,
    private val accountsDao: AccountsDao,
    private val transactionsDao: TransactionsDao,
    private val currentBalancesDao: CurrentBalancesDao,
    private val reportsDao: ReportsDao,
    private val settings: Settings,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    private val refreshMutex = Mutex()

    suspend fun refresh(forced: Boolean = false) =
        refreshMutex.withLock {
            refreshAccounts()
            refreshTransactions(forced)

            val now = clock.now()
            val lastFetch = settings.getLastFetchTime()
            val fetchFromStart = (now.minus(settings.getLastFullFetchTime()) >= 21.days) || forced

            val shouldRefreshGated =
                if (!forced) {
                    val runInfo = getRunInfo()
                    if (runInfo == null) {
                        if (now.minus(lastFetch) < 6.hours) {
                            logI(TAG) { "Skipping gated refresh, less than 6 hours since last fetch" }
                            false
                        } else {
                            true
                        }
                    } else {
                        if (lastFetch > runInfo.lastRunTime) {
                            logI(TAG) { "Skipping gated refresh, last fetch time is after last run time" }
                            false
                        } else {
                            true
                        }
                    }
                } else {
                    true
                }

            val gatedResults =
                if (shouldRefreshGated) {
                    logI(TAG) { "Refreshing gated data, fetchFromStart: $fetchFromStart" }
                    listOf(
                        refreshCurrentBalances(fetchFromStart),
                        refreshReports(fetchFromStart),
                        refreshRunInfo(),
                        refreshClientConfig(),
                    )
                } else {
                    emptyList()
                }

            if (shouldRefreshGated && gatedResults.all { successful -> successful }) {
                val completedAt = clock.now()
                settings.setLastFetchTime(completedAt)
                if (fetchFromStart) {
                    settings.setLastFullFetchTime(completedAt)
                }
            }
        }

    fun getTransactions(
        description: String? = null,
        start: LocalDate? = null,
        end: LocalDate? = null,
        fromAccount: String? = null,
        toAccount: String? = null,
        minAmount: BigDecimal? = null,
        maxAmount: BigDecimal? = null,
    ): Flow<List<Transaction>> {
        val baseFlow =
            if (start != null && end != null) {
                transactionsDao.get(start = start, end = end)
            } else {
                transactionsDao.getAll()
            }
        return baseFlow.map { transactions ->
            transactions.filter { transaction ->
                val startMatch = start == null || transaction.date >= start
                val endMatch = end == null || transaction.date <= end

                val descQuery = description?.trim()
                val descriptionMatch =
                    descQuery.isNullOrEmpty() ||
                        transaction.description.contains(descQuery, ignoreCase = true) ||
                        transaction.num.contains(descQuery, ignoreCase = true) ||
                        transaction.splits.any { it.memo.contains(descQuery, ignoreCase = true) }

                val fromAccountMatch =
                    fromAccount.isNullOrEmpty() ||
                        transaction.fromSplits().any {
                            it.accountName.contains(fromAccount, ignoreCase = true) ||
                                it.accountFullPath.contains(fromAccount, ignoreCase = true)
                        }

                val toAccountMatch =
                    toAccount.isNullOrEmpty() ||
                        transaction.toSplits().any {
                            it.accountName.contains(toAccount, ignoreCase = true) ||
                                it.accountFullPath.contains(toAccount, ignoreCase = true)
                        }

                val totalAmount = transaction.total

                val minAmountMatch = minAmount == null || totalAmount >= minAmount
                val maxAmountMatch = maxAmount == null || totalAmount <= maxAmount

                startMatch &&
                    endMatch &&
                    descriptionMatch &&
                    fromAccountMatch &&
                    toAccountMatch &&
                    minAmountMatch &&
                    maxAmountMatch
            }
        }
    }

    fun getCurrentBalances() = currentBalancesDao.get()

    fun getReport(
        reportName: String,
        monthYears: List<MonthYear>,
    ) = reportsDao.get(reportName, monthYears)

    fun getAccounts(): Flow<List<Account>> = accountsDao.getAll()

    fun getSelectableAccounts(): Flow<List<Account>> =
        accountsDao.getAll().map { accounts ->
            accounts.filter { it.isSelectable }
        }

    fun getAccount(guid: String): Flow<Account?> = accountsDao.getByGuid(guid)

    fun getAccountRegister(
        accountGuid: String,
        orderDescending: Boolean = true,
        searchQuery: String? = null,
    ): Flow<AccountRegisterData> {
        return combine(
            getAccount(accountGuid),
            transactionsDao.getForAccountWithSplits(accountGuid),
        ) { account, txWithSplitsList ->
            val sortedAsc = txWithSplitsList.map { it.toDomain() }
            var runningBalance = 0L
            val rowsAsc =
                sortedAsc.map { tx ->
                    val netAmountCents =
                        tx.splits
                            .filter { it.accountGuid == accountGuid }
                            .sumOf { it.valueNum }
                    runningBalance += netAmountCents

                    val transferDisplay =
                        when {
                            tx.splits.size == 2 -> {
                                tx.splits.firstOrNull { it.accountGuid != accountGuid }?.accountFullPath
                                    ?: tx.splits.firstOrNull()?.accountFullPath ?: ""
                            }
                            tx.splits.size > 2 -> {
                                "${tx.splits.size} splits"
                            }
                            else -> {
                                tx.splits.firstOrNull { it.accountGuid != accountGuid }?.accountFullPath
                                    ?: tx.splits.firstOrNull()?.accountFullPath ?: ""
                            }
                        }

                    RegisterRow(
                        transaction = tx,
                        netAmountCents = netAmountCents,
                        runningBalanceCents = runningBalance,
                        transferAccountDisplay = transferDisplay,
                    )
                }

            val totalBalanceCents = runningBalance
            val totalCount = rowsAsc.size

            val orderedRows = if (orderDescending) rowsAsc.reversed() else rowsAsc

            val filteredRows =
                if (searchQuery.isNullOrBlank()) {
                    orderedRows
                } else {
                    val query = searchQuery.trim()
                    orderedRows.filter { row ->
                        row.transaction.description.contains(query, ignoreCase = true) ||
                            row.transaction.num.contains(query, ignoreCase = true) ||
                            row.transaction.splits.any { it.memo.contains(query, ignoreCase = true) }
                    }
                }

            AccountRegisterData(
                account = account,
                totalBalanceCents = totalBalanceCents,
                totalTransactionCount = totalCount,
                matchingCount = filteredRows.size,
                rows = filteredRows,
            )
        }
    }

    fun getAllAccountNames(): Flow<List<String>> {
        return accountsDao.getAll().map { accounts ->
            accounts
                .map { it.fullPath }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
        }
    }

    private suspend fun refreshAccounts(): Boolean {
        val baseUrl = settings.getBaseUrl()
        api.getAccounts(baseUrl = baseUrl).onSuccess { accounts ->
            accountsDao.replaceAll(accounts)
            return true
        }
        return false
    }

    private suspend fun refreshTransactions(forced: Boolean): Boolean {
        val baseUrl = settings.getBaseUrl()
        val sinceSeq = if (forced) null else settings.getLastTxSeq()
        val epoch = if (forced) null else settings.getTxSyncEpoch()

        api.getTransactionChanges(
            baseUrl = baseUrl,
            sinceSeq = sinceSeq,
            epoch = epoch,
        ).onSuccess { response ->
            transactionsDao.applySync(
                fullSyncRequired = response.fullSyncRequired,
                upserted = response.upserted,
                deletedGuids = response.deletedGuids,
            )
            settings.setTxSyncEpoch(response.epoch)
            settings.setLastTxSeq(response.latestSeq)
            settings.setLastTxFetchTime(clock.now())
            return true
        }
        return false
    }

    private suspend fun refreshCurrentBalances(fetchFromStart: Boolean): Boolean {
        val baseUrl = settings.getBaseUrl()
        api.getCurrentBalances(
            baseUrl = baseUrl,
            since = settings.getLastCurrentBalancesFetchTime().toSince(fetchFromStart),
        ).onSuccess {
            if (fetchFromStart) {
                currentBalancesDao.deleteAll()
            }
            currentBalancesDao.insert(it)
            settings.setLastCurrentBalancesFetchTime(clock.now())
            return true
        }
        return false
    }

    private suspend fun refreshReports(fetchFromStart: Boolean): Boolean {
        val baseUrl = settings.getBaseUrl()
        api.getReports(
            baseUrl = baseUrl,
            since = settings.getLastReportsFetchTime().toSince(fetchFromStart),
        ).onSuccess {
            if (fetchFromStart) {
                reportsDao.deleteAll()
            }
            reportsDao.insert(it)
            settings.setLastReportsFetchTime(clock.now())
            return true
        }
        return false
    }

    private suspend fun refreshRunInfo(): Boolean {
        val runInfo = getRunInfo()
        if (runInfo != null) {
            settings.setRunInfo(runInfo)
            return true
        } else {
            return false
        }
    }

    private suspend fun refreshClientConfig(): Boolean {
        val baseUrl = settings.getBaseUrl()
        api.getClientConfig(baseUrl = baseUrl).onSuccess { clientConfig ->
            settings.setClientConfig(clientConfig)
        }
        return true
    }

    private suspend fun getRunInfo(): RunInfo? {
        val baseUrl = settings.getBaseUrl()
        api.getRunInfo(
            baseUrl = baseUrl,
        ).onSuccess {
            return it
        }
        return null
    }

    private fun Instant.toSince(fetchFromStart: Boolean) =
        if (fetchFromStart) {
            MonthYear(Month.JANUARY, 2019)
        } else {
            toLocalDateTime(timeZone).let { MonthYear(it.month, it.year) }
        }

    companion object {
        private const val TAG = "MainRepository"
    }
}
