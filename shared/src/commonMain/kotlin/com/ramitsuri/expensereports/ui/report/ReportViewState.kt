package com.ramitsuri.expensereports.ui.report

import com.ramitsuri.expensereports.model.Period
import com.ramitsuri.expensereports.model.ReportNames
import com.ramitsuri.expensereports.model.ReportNode
import com.ramitsuri.expensereports.model.ReportTree

data class ReportViewState(
    val selectedReport: ReportNames,
    val selectedPeriod: Period,
    val tree: ReportTree? = null,
    val breadcrumbs: List<String> = emptyList(),
    val currentNode: ReportNode? = null,
    val visibleRows: List<ReportNode> = emptyList(),
    val isLoading: Boolean = true,
) {
    val isEmpty: Boolean
        get() = !isLoading && (tree == null || !tree.hasData)
}
