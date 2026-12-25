package com.ramitsuri.expensereports.model

import com.ramitsuri.expensereports.utils.divideForCalculation
import java.math.BigDecimal

object ReportTreeBuilder {
    fun build(
        report: Report,
        periodMonths: List<MonthYear>,
    ): ReportTree {
        val kind = if (report.withCumulativeBalance) ReportKind.Balance else ReportKind.Flow
        val sortedPeriodMonths = periodMonths.distinct().sorted()
        val isSingleMonth = sortedPeriodMonths.size == 1

        val availableMonthsInReport =
            report.accounts
                .flatMap { it.monthTotals.keys }
                .filter { it in sortedPeriodMonths }
                .distinct()
                .sorted()

        if (report.accounts.isEmpty() || availableMonthsInReport.isEmpty()) {
            return emptyTree(report.name, kind, availableMonthsInReport, isSingleMonth)
        }

        val accountsByPath = report.accounts.associateBy { it.name }
        val nonZeroAccounts =
            report.accounts.filter { account ->
                availableMonthsInReport.any { month ->
                    (account.monthTotals[month] ?: BigDecimal.ZERO).compareTo(BigDecimal.ZERO) != 0
                }
            }

        if (nonZeroAccounts.isEmpty()) {
            return emptyTree(report.name, kind, availableMonthsInReport, isSingleMonth)
        }

        val nonZeroPaths = nonZeroAccounts.mapTo(mutableSetOf()) { it.name }
        val childrenByParent = mutableMapOf<String?, MutableList<Report.Account>>()

        for (account in nonZeroAccounts) {
            val parentPath = findParentPath(account.name, nonZeroPaths)
            childrenByParent.getOrPut(parentPath) { mutableListOf() }.add(account)
        }

        val topLevelAccounts = childrenByParent[null].orEmpty()
        val rootNode =
            if (topLevelAccounts.size == 1 && !accountsByPath.containsKey("")) {
                buildNode(
                    account = topLevelAccounts.single(),
                    depth = 0,
                    parentTotal = null,
                    kind = kind,
                    seriesMonths = availableMonthsInReport,
                    isSingleMonth = isSingleMonth,
                    childrenByParent = childrenByParent,
                )
            } else {
                val children =
                    topLevelAccounts
                        .map { account ->
                            buildNode(
                                account = account,
                                depth = 0,
                                parentTotal = null,
                                kind = kind,
                                seriesMonths = availableMonthsInReport,
                                isSingleMonth = isSingleMonth,
                                childrenByParent = childrenByParent,
                            )
                        }
                        .sortedWith(siblingComparator)
                ReportNode(
                    fullPath = "",
                    displayName = report.name,
                    order = 0,
                    depth = -1,
                    series = emptyList(),
                    summary = NodeSummary.Empty,
                    children = children,
                    isVirtual = true,
                )
            }

        return ReportTree(
            name = report.name,
            kind = kind,
            periodMonths = availableMonthsInReport,
            isSingleMonth = isSingleMonth,
            root = rootNode,
            hasData = true,
        )
    }

    private fun buildNode(
        account: Report.Account,
        depth: Int,
        parentTotal: BigDecimal?,
        kind: ReportKind,
        seriesMonths: List<MonthYear>,
        isSingleMonth: Boolean,
        childrenByParent: Map<String?, List<Report.Account>>,
    ): ReportNode {
        val series =
            seriesMonths.map { monthYear ->
                MonthPoint(
                    monthYear = monthYear,
                    value = account.monthTotals[monthYear] ?: BigDecimal.ZERO,
                )
            }

        val totalOrEnding =
            when (kind) {
                ReportKind.Flow -> series.fold(BigDecimal.ZERO) { acc, pt -> acc + pt.value }
                ReportKind.Balance -> series.lastOrNull()?.value ?: BigDecimal.ZERO
            }

        val monthlyAvg =
            when (kind) {
                ReportKind.Flow ->
                    if (series.isNotEmpty()) {
                        totalOrEnding.divideForCalculation(BigDecimal(series.size))
                    } else {
                        BigDecimal.ZERO
                    }
                ReportKind.Balance -> null
            }

        val (comparisonDelta, comparisonLabel) =
            if (isSingleMonth) {
                computeSingleMonthComparison(
                    selectedMonth = seriesMonths.single(),
                    currentValue = totalOrEnding,
                    fullHistory = account.monthTotals,
                )
            } else {
                null to null
            }

        val periodChange =
            when (kind) {
                ReportKind.Flow -> null
                ReportKind.Balance ->
                    if (series.size >= 2) {
                        series.last().value - series.first().value
                    } else if (series.size == 1) {
                        val priorValue = account.monthTotals[seriesMonths.single().previous()]
                        priorValue?.let { series.first().value - it }
                    } else {
                        null
                    }
            }

        val shareOfParent =
            if (parentTotal != null && parentTotal.compareTo(BigDecimal.ZERO) != 0) {
                totalOrEnding.abs().divideForCalculation(parentTotal.abs())
            } else {
                null
            }

        val summary =
            NodeSummary(
                totalOrEnding = totalOrEnding,
                monthlyAvg = monthlyAvg,
                periodChange = periodChange,
                peakPoint = series.maxByOrNull { it.value },
                lowPoint = series.minByOrNull { it.value },
                shareOfParent = shareOfParent,
                comparisonDelta = comparisonDelta,
                comparisonLabel = comparisonLabel,
            )

        val children =
            childrenByParent[account.name]
                .orEmpty()
                .map { child ->
                    buildNode(
                        account = child,
                        depth = depth + 1,
                        parentTotal = totalOrEnding,
                        kind = kind,
                        seriesMonths = seriesMonths,
                        isSingleMonth = isSingleMonth,
                        childrenByParent = childrenByParent,
                    )
                }
                .sortedWith(siblingComparator)

        return ReportNode(
            fullPath = account.name,
            displayName = account.name.substringAfterLast(':'),
            order = account.order,
            depth = depth,
            series = series,
            summary = summary,
            children = children,
        )
    }

    private fun computeSingleMonthComparison(
        selectedMonth: MonthYear,
        currentValue: BigDecimal,
        fullHistory: Map<MonthYear, BigDecimal>,
    ): Pair<BigDecimal?, String?> {
        val prev1 = selectedMonth.previous()
        val prev1Value = fullHistory[prev1]
        if (prev1Value != null) {
            return (currentValue - prev1Value) to "vs prev mo"
        }

        val trailingMonths = listOf(prev1.previous(), prev1.previous().previous())
        val trailingValues = trailingMonths.mapNotNull { fullHistory[it] }
        if (trailingValues.isNotEmpty()) {
            val avg =
                trailingValues
                    .fold(BigDecimal.ZERO) { acc, v -> acc + v }
                    .divideForCalculation(BigDecimal(trailingValues.size))
            return (currentValue - avg) to "vs 3m avg"
        }

        return null to null
    }

    private fun findParentPath(
        fullPath: String,
        availablePaths: Set<String>,
    ): String? {
        var candidate = fullPath
        while (candidate.contains(':')) {
            candidate = candidate.substringBeforeLast(':')
            if (candidate in availablePaths) {
                return candidate
            }
        }
        return null
    }

    private fun emptyTree(
        name: String,
        kind: ReportKind,
        periodMonths: List<MonthYear>,
        isSingleMonth: Boolean,
    ): ReportTree =
        ReportTree(
            name = name,
            kind = kind,
            periodMonths = periodMonths,
            isSingleMonth = isSingleMonth,
            root =
                ReportNode(
                    fullPath = "",
                    displayName = name,
                    order = 0,
                    depth = -1,
                    series = emptyList(),
                    summary = NodeSummary.Empty,
                    children = emptyList(),
                    isVirtual = true,
                ),
            hasData = false,
        )

    private val siblingComparator =
        compareByDescending<ReportNode> { it.summary.totalOrEnding.abs() }
            .thenBy { it.order }
}
