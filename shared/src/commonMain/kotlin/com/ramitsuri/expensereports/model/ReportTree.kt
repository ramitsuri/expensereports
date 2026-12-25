package com.ramitsuri.expensereports.model

import java.math.BigDecimal

enum class ReportKind {
    Flow,
    Balance,
}

data class MonthPoint(
    val monthYear: MonthYear,
    val value: BigDecimal,
)

data class NodeSummary(
    val totalOrEnding: BigDecimal,
    val monthlyAvg: BigDecimal?,
    val periodChange: BigDecimal?,
    val peakPoint: MonthPoint?,
    val lowPoint: MonthPoint?,
    val shareOfParent: BigDecimal?,
    val comparisonDelta: BigDecimal?,
    val comparisonLabel: String?,
) {
    companion object {
        val Empty =
            NodeSummary(
                totalOrEnding = BigDecimal.ZERO,
                monthlyAvg = null,
                periodChange = null,
                peakPoint = null,
                lowPoint = null,
                shareOfParent = null,
                comparisonDelta = null,
                comparisonLabel = null,
            )
    }
}

data class ReportNode(
    val fullPath: String,
    val displayName: String,
    val order: Int,
    val depth: Int,
    val series: List<MonthPoint>,
    val summary: NodeSummary,
    val children: List<ReportNode>,
    val isVirtual: Boolean = false,
) {
    fun findNode(path: String): ReportNode? {
        if (fullPath == path) return this
        for (child in children) {
            child.findNode(path)?.let { return it }
        }
        return null
    }
}

data class SavingsRateSummary(
    val afterTaxIncome: BigDecimal,
    val netSaved: BigDecimal,
    val savingsRatePercent: BigDecimal,
    val monthlySeries: List<MonthPoint> = emptyList(),
)

data class ReportTree(
    val name: String,
    val kind: ReportKind,
    val periodMonths: List<MonthYear>,
    val isSingleMonth: Boolean,
    val root: ReportNode,
    val hasData: Boolean,
    val savingsRateSummary: SavingsRateSummary? = null,
) {
    fun findNode(path: String): ReportNode? = root.findNode(path)
}
