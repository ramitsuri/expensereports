package com.ramitsuri.expensereports.ui.report

import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Period
import com.ramitsuri.expensereports.model.ReportNames
import com.ramitsuri.expensereports.model.ReportNode
import com.ramitsuri.expensereports.model.ReportTree
import kotlinx.datetime.LocalDate

sealed interface ReportNavigationTarget {
    data class Register(val accountGuid: String) : ReportNavigationTarget

    data class TransactionSearch(
        val fromAccount: String?,
        val toAccount: String?,
        val startDate: LocalDate,
        val endDate: LocalDate,
    ) : ReportNavigationTarget
}

data class ReportDetailState(
    val node: ReportNode,
    val focusedMonth: MonthYear? = null,
    val navigationTarget: ReportNavigationTarget? = null,
)

data class ReportViewState(
    val selectedReport: ReportNames,
    val selectedPeriod: Period,
    val tree: ReportTree? = null,
    val breadcrumbs: List<String> = emptyList(),
    val currentNode: ReportNode? = null,
    val visibleRows: List<ReportNode> = emptyList(),
    val detailState: ReportDetailState? = null,
    val focusedMonth: MonthYear? = null,
    val isLoading: Boolean = true,
) {
    val isEmpty: Boolean
        get() = !isLoading && (tree == null || !tree.hasData)
}
