package com.ramitsuri.expensereports.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Period
import com.ramitsuri.expensereports.model.ReportNames
import com.ramitsuri.expensereports.repository.MainRepository
import com.ramitsuri.expensereports.settings.Settings
import com.ramitsuri.expensereports.utils.combine
import com.ramitsuri.expensereports.utils.nowLocal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

class DashboardViewModel(
    private val mainRepository: MainRepository,
    private val settings: Settings,
    val isDesktop: Boolean,
    private val clock: Clock,
    private val timeZone: TimeZone,
) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            try {
                mainRepository.refresh()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    private val dataStateFlow =
        run {
            val now = MonthYear.now(clock, timeZone)
            val monthYears =
                (Period.LastThreeYears.toMonthYears(now) + Period.ThisYear.toMonthYears(now)).distinct().sorted()
            val today = clock.nowLocal(timeZone).date
            // Look back ~2 months for recent transactions preview
            val startMonthYear = now.previous().previous()
            val startDate = LocalDate(year = startMonthYear.year, month = startMonthYear.month, day = 1)

            combine(
                mainRepository.getCurrentBalances(),
                mainRepository.getReport(
                    reportName = ReportNames.IncomeWithoutGains.name,
                    monthYears = monthYears,
                ),
                mainRepository.getReport(
                    reportName = ReportNames.AfterDeductionsExpenses.name,
                    monthYears = monthYears,
                ),
                mainRepository.getReport(
                    reportName = ReportNames.SavingsRate.name,
                    monthYears = monthYears,
                ),
                mainRepository.getTransactions(
                    description = null,
                    start = startDate,
                    end = today,
                    fromAccount = null,
                    toAccount = null,
                    minAmount = null,
                    maxAmount = null,
                ),
                mainRepository.getReport(
                    reportName = ReportNames.NetWorth.name,
                    monthYears = monthYears,
                ),
                settings.getIsPrivacyMaskedFlow(),
                settings.getClientConfigFlow(),
            ) {
                    currentBalances,
                    incomeReport,
                    expensesReport,
                    savingsReport,
                    transactions,
                    netWorthReport,
                    isMasked,
                    clientConfig,
                ->
                DashboardDataTransformer.transform(
                    currentMonthYear = now,
                    currentBalances = currentBalances,
                    incomeWithoutGainsReport = incomeReport,
                    afterDeductionExpensesReport = expensesReport,
                    savingsRateReport = savingsReport,
                    transactions = transactions,
                    netWorthReport = netWorthReport,
                    clientConfig = clientConfig,
                ).copy(
                    isSensitiveDataMasked = isMasked,
                )
            }
        }

    val viewState =
        combine(
            dataStateFlow,
            isRefreshing,
        ) { state, refreshing ->
            state.copy(isLoading = refreshing)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState.EMPTY,
        )

    fun onRefresh() {
        if (isRefreshing.value) return
        isRefreshing.value = true
        viewModelScope.launch {
            try {
                mainRepository.refresh(forced = true)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun togglePrivacyMask() {
        viewModelScope.launch {
            val current = viewState.value.isSensitiveDataMasked
            settings.setIsPrivacyMasked(!current)
        }
    }
}
