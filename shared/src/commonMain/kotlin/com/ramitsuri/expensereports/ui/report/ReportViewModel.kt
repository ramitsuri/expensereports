package com.ramitsuri.expensereports.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ramitsuri.expensereports.model.Account
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Period
import com.ramitsuri.expensereports.model.ReportNames
import com.ramitsuri.expensereports.model.ReportNode
import com.ramitsuri.expensereports.model.ReportTree
import com.ramitsuri.expensereports.model.ReportTreeBuilder
import com.ramitsuri.expensereports.repository.MainRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlin.time.Clock

class ReportViewModel(
    mainRepository: MainRepository,
    clock: Clock,
    timeZone: TimeZone,
) : ViewModel() {
    private val reportName: MutableStateFlow<ReportNames> = MutableStateFlow(ReportNames.AfterDeductionsExpenses)
    private val period: MutableStateFlow<Period> = MutableStateFlow(Period.ThisYear)
    private val breadcrumbs: MutableStateFlow<List<String>> = MutableStateFlow(emptyList())
    private val detailPath: MutableStateFlow<String?> = MutableStateFlow(null)
    private val focusedMonth: MutableStateFlow<MonthYear?> = MutableStateFlow(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val viewState =
        combine(
            reportName,
            period,
        ) { reportName, period ->
            reportName to period
        }.flatMapLatest { (reportName, period) ->
            val selectedMonths = period.toMonthYears(MonthYear.now(clock, timeZone))
            val queryMonths =
                if (selectedMonths.size == 1) {
                    val m = selectedMonths.single()
                    val prev1 = m.previous()
                    val prev2 = prev1.previous()
                    val prev3 = prev2.previous()
                    listOf(prev3, prev2, prev1, m)
                } else {
                    selectedMonths
                }

            combine(
                mainRepository.getReport(
                    reportName = reportName.name,
                    monthYears = queryMonths,
                ),
                mainRepository.getAccounts(),
                breadcrumbs,
                detailPath,
                focusedMonth,
            ) { report, accounts, rawBreadcrumbs, selectedDetailPath, currentFocusedMonth ->
                val tree =
                    report?.let {
                        ReportTreeBuilder.build(
                            report = it,
                            periodMonths = selectedMonths,
                        )
                    }
                val (validBreadcrumbs, currentNode) = resolveNavigation(tree, rawBreadcrumbs)
                val visibleRows =
                    if (currentNode == null) {
                        emptyList()
                    } else if (currentNode.children.isNotEmpty()) {
                        currentNode.children
                    } else if (!currentNode.isVirtual) {
                        listOf(currentNode)
                    } else {
                        emptyList()
                    }
                val detailNode =
                    selectedDetailPath?.let { path ->
                        tree?.findNode(path)
                    }
                val detailState =
                    detailNode?.let { node ->
                        ReportDetailState(
                            node = node,
                            focusedMonth = currentFocusedMonth,
                            navigationTarget =
                                resolveNavigationTarget(
                                    node = node,
                                    accounts = accounts,
                                    periodMonths = selectedMonths,
                                ),
                        )
                    }

                ReportViewState(
                    selectedReport = reportName,
                    selectedPeriod = period,
                    tree = tree,
                    breadcrumbs = validBreadcrumbs,
                    currentNode = currentNode,
                    visibleRows = visibleRows,
                    detailState = detailState,
                    focusedMonth = currentFocusedMonth,
                    isLoading = false,
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue =
                ReportViewState(
                    selectedReport = reportName.value,
                    selectedPeriod = period.value,
                ),
        )

    fun onReportSelected(reportName: ReportNames) {
        if (this.reportName.value != reportName) {
            this.reportName.value = reportName
            breadcrumbs.value = emptyList()
            detailPath.value = null
            focusedMonth.value = null
        }
    }

    fun onReportSelected(reportName: String) {
        ReportNames.all.firstOrNull {
            it.name.replace(" ", "").equals(reportName.replace(" ", ""), ignoreCase = true)
        }?.let {
            onReportSelected(it)
        }
    }

    fun onPeriodSelected(period: Period) {
        this.period.value = period
        focusedMonth.value = null
    }

    fun onDrillDown(fullPath: String) {
        val currentTree = viewState.value.tree ?: return
        val target = currentTree.findNode(fullPath) ?: return
        if (target.children.isEmpty()) return
        if (breadcrumbs.value.lastOrNull() == fullPath) return
        breadcrumbs.value = breadcrumbs.value + fullPath
    }

    fun onBreadcrumbClick(index: Int) {
        breadcrumbs.value =
            if (index < 0) {
                emptyList()
            } else {
                breadcrumbs.value.take(index + 1)
            }
    }

    fun onNavigateUp(): Boolean {
        return if (breadcrumbs.value.isNotEmpty()) {
            breadcrumbs.value = breadcrumbs.value.dropLast(1)
            true
        } else {
            false
        }
    }

    fun onDetailSelected(fullPath: String) {
        val currentTree = viewState.value.tree ?: return
        if (currentTree.findNode(fullPath) == null) return
        focusedMonth.value = null
        detailPath.value = fullPath
    }

    fun onDismissDetail() {
        detailPath.value = null
        focusedMonth.value = null
    }

    fun onToggleFocusedMonth(monthYear: MonthYear) {
        focusedMonth.value =
            if (focusedMonth.value == monthYear) {
                null
            } else {
                monthYear
            }
    }

    private fun resolveNavigation(
        tree: ReportTree?,
        rawBreadcrumbs: List<String>,
    ): Pair<List<String>, ReportNode?> {
        if (tree == null || !tree.hasData) {
            return emptyList<String>() to null
        }
        val valid = mutableListOf<String>()
        var current = tree.root
        for (path in rawBreadcrumbs) {
            val child = current.findNode(path) ?: break
            valid.add(path)
            current = child
        }
        return valid to current
    }

    private fun resolveNavigationTarget(
        node: ReportNode,
        accounts: List<Account>,
        periodMonths: List<MonthYear>,
    ): ReportNavigationTarget? {
        if (node.isVirtual || node.fullPath.isBlank()) return null

        val matchingAccount =
            accounts.firstOrNull { it.fullPath == node.fullPath }
                ?: accounts.firstOrNull { it.fullPath.equals(node.fullPath, ignoreCase = true) }
                ?: return null

        return when (matchingAccount.accountType.uppercase()) {
            "EXPENSE" -> {
                val (start, end) = periodDateRange(periodMonths) ?: return null
                ReportNavigationTarget.TransactionSearch(
                    fromAccount = null,
                    toAccount = matchingAccount.fullPath,
                    startDate = start,
                    endDate = end,
                )
            }

            "INCOME" -> {
                val (start, end) = periodDateRange(periodMonths) ?: return null
                ReportNavigationTarget.TransactionSearch(
                    fromAccount = matchingAccount.fullPath,
                    toAccount = null,
                    startDate = start,
                    endDate = end,
                )
            }

            "ASSET", "BANK", "CASH", "CREDIT", "LIABILITY", "PAYABLE", "RECEIVABLE", "STOCK", "MUTUAL" -> {
                if (matchingAccount.isSelectable) {
                    ReportNavigationTarget.Register(accountGuid = matchingAccount.guid)
                } else {
                    null
                }
            }

            else -> null
        }
    }

    private fun periodDateRange(periodMonths: List<MonthYear>): Pair<LocalDate, LocalDate>? {
        val startMonth = periodMonths.minOrNull() ?: return null
        val endMonth = periodMonths.maxOrNull() ?: return null
        val startDate = LocalDate(year = startMonth.year, month = startMonth.month, day = 1)
        val nextMonth = endMonth.next()
        val endDate = LocalDate(year = nextMonth.year, month = nextMonth.month, day = 1).minus(1, DateTimeUnit.DAY)
        return startDate to endDate
    }
}
