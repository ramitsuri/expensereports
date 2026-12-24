package com.ramitsuri.expensereports.network.api.impl

import com.ramitsuri.expensereports.model.Account
import com.ramitsuri.expensereports.model.ClientConfig
import com.ramitsuri.expensereports.model.CurrentBalance
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Report
import com.ramitsuri.expensereports.model.RunInfo
import com.ramitsuri.expensereports.model.Transaction
import com.ramitsuri.expensereports.model.toList
import com.ramitsuri.expensereports.network.NotFoundException
import com.ramitsuri.expensereports.network.api.Api
import com.ramitsuri.expensereports.network.api.ApiTransactionChangesResponse
import com.ramitsuri.expensereports.network.api.TransactionChangesResponse
import com.ramitsuri.expensereports.network.apiRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

internal class ApiImpl(
    private val httpClient: HttpClient,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
    private val timeZone: TimeZone,
) : Api {
    override suspend fun getTransactions(
        baseUrl: String,
        since: MonthYear,
    ): Result<List<Transaction>> =
        coroutineScope {
            getMonthYears(since)
                .map { monthYear ->
                    async {
                        getTransactionsForMonthYear(baseUrl, monthYear)
                    }
                }
                .awaitAll()
                .let { result ->
                    if (result.all { it.isSuccess }) {
                        return@coroutineScope Result.success(
                            result
                                .map { it.getOrThrow() }
                                .flatten(),
                        )
                    }
                    val (successes, errors) =
                        result.partition {
                            it.getOrNull() != null
                        }
                    val errorsOtherThanNotFound =
                        errors.filterNot {
                            it.exceptionOrNull() is NotFoundException
                        }
                    if (errorsOtherThanNotFound.isEmpty()) {
                        return@coroutineScope Result.success(
                            successes
                                .map { it.getOrThrow() }
                                .flatten(),
                        )
                    }
                    Result.failure(errorsOtherThanNotFound.firstNotNullOf { it.exceptionOrNull() })
                }
        }

    override suspend fun getAccounts(baseUrl: String): Result<List<Account>> {
        val trimmed = baseUrl.trimEnd('/')
        return apiRequest(ioDispatcher) {
            httpClient.get("$trimmed/api/accounts")
        }
    }

    override suspend fun getTransactionChanges(
        baseUrl: String,
        sinceSeq: Long?,
        epoch: String?,
    ): Result<TransactionChangesResponse> {
        val trimmed = baseUrl.trimEnd('/')
        return apiRequest<ApiTransactionChangesResponse>(ioDispatcher) {
            httpClient.get("$trimmed/api/transactions/changes") {
                if (sinceSeq != null && !epoch.isNullOrBlank()) {
                    parameter("sinceSeq", sinceSeq)
                    parameter("epoch", epoch)
                }
            }
        }.map { response ->
            response.toDomain()
        }
    }

    override suspend fun getCurrentBalances(
        baseUrl: String,
        since: MonthYear,
    ): Result<List<CurrentBalance>> {
        return apiRequest(ioDispatcher) {
            httpClient.get("$baseUrl/current_balances/current_balances.json")
        }
    }

    override suspend fun getReports(
        baseUrl: String,
        since: MonthYear,
    ): Result<List<Report>> =
        coroutineScope {
            getMonthYears(since)
                .asSequence()
                .map { it.year }
                .distinct()
                .map { year -> getReportsRoutes(year) }
                .flatten()
                .map { route ->
                    async {
                        apiRequest<Report>(ioDispatcher) {
                            httpClient.get("$baseUrl/reports/$route")
                        }
                    }
                }
                .toList()
                .awaitAll()
                .let { result ->
                    if (result.all { it.isSuccess }) {
                        return@coroutineScope Result.success(result.map { it.getOrThrow() })
                    }
                    val (successes, errors) =
                        result.partition {
                            it.getOrNull() != null
                        }
                    val errorsOtherThanNotFound =
                        errors.filterNot {
                            it.exceptionOrNull() is NotFoundException
                        }
                    if (errorsOtherThanNotFound.isEmpty()) {
                        return@coroutineScope Result.success(successes.map { it.getOrThrow() })
                    }
                    Result.failure(errorsOtherThanNotFound.firstNotNullOf { it.exceptionOrNull() })
                }
        }

    override suspend fun getRunInfo(baseUrl: String): Result<RunInfo> {
        return apiRequest(ioDispatcher) {
            httpClient.get("$baseUrl/info.json")
        }
    }

    override suspend fun getClientConfig(baseUrl: String): Result<ClientConfig> {
        return apiRequest(ioDispatcher) {
            httpClient.get("$baseUrl/client_config.json")
        }
    }

    private suspend fun getTransactionsForMonthYear(
        baseUrl: String,
        monthYear: MonthYear,
    ) = apiRequest<List<Transaction>>(ioDispatcher) {
        httpClient.get("$baseUrl/transactions/${monthYear.asTxRoute()}")
    }

    // Fetch for next month included because there might be some data
    private fun getMonthYears(since: MonthYear) = (since..(MonthYear.now(clock, timeZone).next())).toList()

    private fun MonthYear.asTxRoute() = string().split("-").joinToString(separator = "/", postfix = ".json")

    private fun getReportsRoutes(forYear: Int) =
        listOf(
            "After_Deduction_Expenses.json",
            "Assets.json",
            "Expenses.json",
            "Income.json",
            "Income_Without_Gains.json",
            "Liabilities.json",
            "NetWorth.json",
            "Savings.json",
            "Savings_Rate.json",
        ).map { "$forYear/$it" }
}
