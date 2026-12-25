package com.ramitsuri.expensereports.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Period
import com.ramitsuri.expensereports.model.ReportNames
import com.ramitsuri.expensereports.model.ReportTreeBuilder
import com.ramitsuri.expensereports.repository.MainRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

class ReportViewModel(
    mainRepository: MainRepository,
    clock: Clock,
    timeZone: TimeZone,
) : ViewModel() {
    private val reportName: MutableStateFlow<ReportNames> = MutableStateFlow(ReportNames.AfterDeductionsExpenses)
    private val period: MutableStateFlow<Period> = MutableStateFlow(Period.ThisYear)
    private val breadcrumbs: MutableStateFlow<List<String>> = MutableStateFlow(emptyList())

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
                breadcrumbs,
            ) { report, rawBreadcrumbs ->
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

                ReportViewState(
                    selectedReport = reportName,
                    selectedPeriod = period,
                    tree = tree,
                    breadcrumbs = validBreadcrumbs,
                    currentNode = currentNode,
                    visibleRows = visibleRows,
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

    private fun resolveNavigation(
        tree: com.ramitsuri.expensereports.model.ReportTree?,
        rawBreadcrumbs: List<String>,
    ): Pair<List<String>, com.ramitsuri.expensereports.model.ReportNode?> {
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
}
