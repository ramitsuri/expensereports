package com.ramitsuri.expensereports.model

import kotlinx.datetime.Month
import org.junit.Test
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportTreeBuilderTest {
    private val jan2026 = MonthYear(Month.JANUARY, 2026)
    private val feb2026 = MonthYear(Month.FEBRUARY, 2026)
    private val mar2026 = MonthYear(Month.MARCH, 2026)

    @Test
    fun `builds hierarchy from colon-delimited names, preserves server parent totals, and sorts siblings`() {
        val report =
            Report(
                name = ReportNames.Expenses.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        // Server parent total (999) differs from sum of visible children (200 + 500 + 100 = 800)
                        Report.Account(
                            name = "Expenses",
                            order = 0,
                            monthTotals = mapOf(jan2026 to BigDecimal("999")),
                        ),
                        Report.Account(
                            name = "Expenses:Housing",
                            order = 1,
                            monthTotals = mapOf(jan2026 to BigDecimal("200")),
                        ),
                        Report.Account(
                            name = "Expenses:Food",
                            order = 2,
                            monthTotals = mapOf(jan2026 to BigDecimal("500")),
                        ),
                        // Tie on |totalOrEnding| with Housing (200), higher order comes after
                        Report.Account(
                            name = "Expenses:Utilities",
                            order = 3,
                            monthTotals = mapOf(jan2026 to BigDecimal("-200")),
                        ),
                        Report.Account(
                            name = "Expenses:Food:Groceries",
                            order = 4,
                            monthTotals = mapOf(jan2026 to BigDecimal("350")),
                        ),
                        Report.Account(
                            name = "Expenses:Food:Dining",
                            order = 5,
                            monthTotals = mapOf(jan2026 to BigDecimal("150")),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(jan2026))

        assertEquals(ReportNames.Expenses.name, tree.name)
        assertEquals(ReportKind.Flow, tree.kind)
        assertTrue(tree.hasData)

        val root = tree.root
        assertEquals("Expenses", root.fullPath)
        assertEquals("Expenses", root.displayName)
        assertEquals(0, root.depth)
        assertEquals(0, root.summary.totalOrEnding.compareTo(BigDecimal("999")))
        assertNull(root.summary.shareOfParent)

        // Sorted by |totalOrEnding| desc, then order asc: Food (500), Housing (200, order 1), Utilities (|-200|, order 3)
        assertEquals(listOf("Food", "Housing", "Utilities"), root.children.map { it.displayName })
        assertEquals(listOf(1, 1, 1), root.children.map { it.depth })

        val food = root.children[0]
        assertEquals("Expenses:Food", food.fullPath)
        assertEquals(listOf("Groceries", "Dining"), food.children.map { it.displayName })
        assertEquals(listOf(2, 2), food.children.map { it.depth })
        assertNotNull(tree.findNode("Expenses:Food:Groceries"))
    }

    @Test
    fun `flow report sums months and computes monthly avg, peak, low, and share of parent`() {
        val report =
            Report(
                name = ReportNames.Expenses.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        Report.Account(
                            name = "Expenses",
                            order = 0,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("1000"),
                                    feb2026 to BigDecimal("2000"),
                                    mar2026 to BigDecimal("1500"),
                                ),
                        ),
                        Report.Account(
                            name = "Expenses:Food",
                            order = 1,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("300"),
                                    feb2026 to BigDecimal("600"),
                                    mar2026 to BigDecimal("450"),
                                ),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(jan2026, feb2026, mar2026))
        val root = tree.root
        val food = root.children.single()

        assertEquals(ReportKind.Flow, tree.kind)
        assertEquals(0, root.summary.totalOrEnding.compareTo(BigDecimal("4500")))
        assertEquals(0, root.summary.monthlyAvg!!.compareTo(BigDecimal("1500")))
        assertNull(root.summary.periodChange)
        assertEquals(MonthPoint(feb2026, BigDecimal("2000")), root.summary.peakPoint)
        assertEquals(MonthPoint(jan2026, BigDecimal("1000")), root.summary.lowPoint)

        assertEquals(0, food.summary.totalOrEnding.compareTo(BigDecimal("1350")))
        assertEquals(0, food.summary.monthlyAvg!!.compareTo(BigDecimal("450")))
        // 1350 / 4500 = 0.3
        assertEquals(0, food.summary.shareOfParent!!.compareTo(BigDecimal("0.3")))
    }

    @Test
    fun `balance report uses ending balance and period change without summing`() {
        val report =
            Report(
                name = ReportNames.Assets.name,
                withCumulativeBalance = true,
                accounts =
                    listOf(
                        Report.Account(
                            name = "Assets",
                            order = 0,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("10000"),
                                    feb2026 to BigDecimal("11200"),
                                    mar2026 to BigDecimal("10800"),
                                ),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(jan2026, feb2026, mar2026))
        val root = tree.root

        assertEquals(ReportKind.Balance, tree.kind)
        assertEquals(0, root.summary.totalOrEnding.compareTo(BigDecimal("10800")))
        assertNull(root.summary.monthlyAvg)
        assertEquals(0, root.summary.periodChange!!.compareTo(BigDecimal("800")))
        assertEquals(MonthPoint(feb2026, BigDecimal("11200")), root.summary.peakPoint)
        assertEquals(MonthPoint(jan2026, BigDecimal("10000")), root.summary.lowPoint)
    }

    @Test
    fun `single month computes comparison delta vs prior month and falls back to trailing avg`() {
        val dec2025 = MonthYear(Month.DECEMBER, 2025)
        val jan2026 = MonthYear(Month.JANUARY, 2026)
        val feb2026 = MonthYear(Month.FEBRUARY, 2026)
        val mar2026 = MonthYear(Month.MARCH, 2026)

        val report =
            Report(
                name = ReportNames.Expenses.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        Report.Account(
                            name = "Expenses",
                            order = 0,
                            monthTotals =
                                mapOf(
                                    feb2026 to BigDecimal("400"),
                                    mar2026 to BigDecimal("550"),
                                ),
                        ),
                        // Missing Feb, has Dec (200) and Jan (400) -> avg 300
                        Report.Account(
                            name = "Expenses:Travel",
                            order = 1,
                            monthTotals =
                                mapOf(
                                    dec2025 to BigDecimal("200"),
                                    jan2026 to BigDecimal("400"),
                                    mar2026 to BigDecimal("450"),
                                ),
                        ),
                        // Missing Feb and Dec, only Jan (300) present
                        Report.Account(
                            name = "Expenses:Gifts",
                            order = 2,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("300"),
                                    mar2026 to BigDecimal("400"),
                                ),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(mar2026))
        assertTrue(tree.isSingleMonth)

        val root = tree.root
        assertEquals(0, root.summary.totalOrEnding.compareTo(BigDecimal("550")))
        assertEquals(0, root.summary.comparisonDelta!!.compareTo(BigDecimal("150")))
        assertEquals("vs prev mo", root.summary.comparisonLabel)

        val travel = root.children.first { it.displayName == "Travel" }
        assertEquals(0, travel.summary.comparisonDelta!!.compareTo(BigDecimal("150")))
        assertEquals("vs 2m avg", travel.summary.comparisonLabel)

        val gifts = root.children.first { it.displayName == "Gifts" }
        assertEquals(0, gifts.summary.comparisonDelta!!.compareTo(BigDecimal("100")))
        assertEquals("vs prev mo", gifts.summary.comparisonLabel)
    }

    @Test
    fun `single month balance report computes periodChange vs prior month`() {
        val report =
            Report(
                name = ReportNames.Assets.name,
                withCumulativeBalance = true,
                accounts =
                    listOf(
                        Report.Account(
                            name = "Assets",
                            order = 0,
                            monthTotals =
                                mapOf(
                                    feb2026 to BigDecimal("5000"),
                                    mar2026 to BigDecimal("5400"),
                                ),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(mar2026))
        assertEquals(0, tree.root.summary.totalOrEnding.compareTo(BigDecimal("5400")))
        assertEquals(0, tree.root.summary.periodChange!!.compareTo(BigDecimal("400")))
    }

    @Test
    fun `multiple top-level accounts use a virtual root with null child shareOfParent`() {
        val report =
            Report(
                name = ReportNames.SavingsRate.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        Report.Account("Income", 0, mapOf(jan2026 to BigDecimal("5000"))),
                        Report.Account("Taxes", 1, mapOf(jan2026 to BigDecimal("1000"))),
                        Report.Account("Expenses", 2, mapOf(jan2026 to BigDecimal("3000"))),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(jan2026))
        assertTrue(tree.root.isVirtual)
        assertEquals(listOf("Income", "Expenses", "Taxes"), tree.root.children.map { it.displayName })
        assertTrue(tree.root.children.all { it.summary.shareOfParent == null })
    }

    @Test
    fun `hides zero rows in period and returns empty state when report has no non-zero data`() {
        val reportWithZeroChild =
            Report(
                name = ReportNames.Expenses.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        Report.Account("Expenses", 0, mapOf(jan2026 to BigDecimal("100"))),
                        Report.Account("Expenses:Active", 1, mapOf(jan2026 to BigDecimal("100"))),
                        Report.Account("Expenses:Zero", 2, mapOf(jan2026 to BigDecimal.ZERO)),
                    ),
            )
        val nonEmptyTree = ReportTreeBuilder.build(reportWithZeroChild, listOf(jan2026))
        assertTrue(nonEmptyTree.hasData)
        assertEquals(listOf("Active"), nonEmptyTree.root.children.map { it.displayName })

        val allZeroReport =
            Report(
                name = ReportNames.Expenses.name,
                withCumulativeBalance = false,
                accounts = listOf(Report.Account("Expenses", 0, mapOf(jan2026 to BigDecimal.ZERO))),
            )
        val allZeroTree = ReportTreeBuilder.build(allZeroReport, listOf(jan2026))
        assertEquals(false, allZeroTree.hasData)

        val emptyReport =
            Report(
                name = ReportNames.Expenses.name,
                withCumulativeBalance = false,
                accounts = emptyList(),
            )
        val emptyTree = ReportTreeBuilder.build(emptyReport, listOf(jan2026))
        assertEquals(false, emptyTree.hasData)
    }

    @Test
    fun `savings rate computes derived summary and monthly series over multi-month period`() {
        val report =
            Report(
                name = ReportNames.SavingsRate.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        Report.Account(
                            name = "Income",
                            order = 0,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("10000"),
                                    feb2026 to BigDecimal("12000"),
                                ),
                        ),
                        Report.Account(
                            name = "Taxes",
                            order = 1,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("2000"),
                                    feb2026 to BigDecimal("2000"),
                                ),
                        ),
                        Report.Account(
                            name = "Expenses",
                            order = 2,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("6000"),
                                    feb2026 to BigDecimal("5000"),
                                ),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(jan2026, feb2026))
        val summary = assertNotNull(tree.savingsRateSummary)

        // Total income = 22000, taxes = 4000 -> afterTax = 18000, expenses = 11000 -> netSaved = 7000
        // savingsRatePercent = (7000 / 18000) * 100 = 38.8888...
        assertEquals(0, summary.afterTaxIncome.compareTo(BigDecimal("18000")))
        assertEquals(0, summary.netSaved.compareTo(BigDecimal("7000")))
        assertEquals(
            0,
            summary.savingsRatePercent
                .setScale(2, java.math.RoundingMode.HALF_EVEN)
                .compareTo(BigDecimal("38.89")),
        )

        // Monthly series: Jan = (8000-6000)/8000*100 = 25, Feb = (10000-5000)/10000*100 = 50
        assertEquals(2, summary.monthlySeries.size)
        assertEquals(jan2026, summary.monthlySeries[0].monthYear)
        assertEquals(0, summary.monthlySeries[0].value.compareTo(BigDecimal("25")))
        assertEquals(feb2026, summary.monthlySeries[1].monthYear)
        assertEquals(0, summary.monthlySeries[1].value.compareTo(BigDecimal("50")))
    }

    @Test
    fun `savings rate computes derived summary for single month`() {
        val report =
            Report(
                name = ReportNames.SavingsRate.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        Report.Account(
                            "Income",
                            0,
                            mapOf(jan2026 to BigDecimal("10000"), feb2026 to BigDecimal("8000")),
                        ),
                        Report.Account(
                            "Taxes",
                            1,
                            mapOf(jan2026 to BigDecimal("2000"), feb2026 to BigDecimal("2000")),
                        ),
                        Report.Account(
                            "Expenses",
                            2,
                            mapOf(jan2026 to BigDecimal("6000"), feb2026 to BigDecimal("4500")),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(feb2026))
        val summary = assertNotNull(tree.savingsRateSummary)

        // Feb: income = 8000, taxes = 2000 -> afterTax = 6000, expenses = 4500 -> netSaved = 1500 -> 25%
        assertEquals(0, summary.afterTaxIncome.compareTo(BigDecimal("6000")))
        assertEquals(0, summary.netSaved.compareTo(BigDecimal("1500")))
        assertEquals(0, summary.savingsRatePercent.compareTo(BigDecimal("25")))
        assertEquals(1, summary.monthlySeries.size)
        assertEquals(feb2026, summary.monthlySeries.single().monthYear)
        assertEquals(0, summary.monthlySeries.single().value.compareTo(BigDecimal("25")))
    }

    @Test
    fun `savings rate returns zero percent when after-tax income is zero`() {
        val report =
            Report(
                name = ReportNames.SavingsRate.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        Report.Account("Income", 0, mapOf(jan2026 to BigDecimal("1000"))),
                        Report.Account("Taxes", 1, mapOf(jan2026 to BigDecimal("1000"))),
                        Report.Account("Expenses", 2, mapOf(jan2026 to BigDecimal("500"))),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(jan2026))
        val summary = assertNotNull(tree.savingsRateSummary)

        assertEquals(0, summary.afterTaxIncome.compareTo(BigDecimal.ZERO))
        assertEquals(0, summary.netSaved.compareTo(BigDecimal("-500")))
        assertEquals(0, summary.savingsRatePercent.compareTo(BigDecimal.ZERO))
        assertEquals(0, summary.monthlySeries.single().value.compareTo(BigDecimal.ZERO))
    }

    @Test
    fun `net worth builds single balance series with ending balance, net change, peak, and low`() {
        val report =
            Report(
                name = ReportNames.NetWorth.name,
                withCumulativeBalance = true,
                accounts =
                    listOf(
                        Report.Account(
                            name = "Net Worth",
                            order = 0,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("100000"),
                                    feb2026 to BigDecimal("108000"),
                                    mar2026 to BigDecimal("105000"),
                                ),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(jan2026, feb2026, mar2026))

        assertEquals(ReportKind.Balance, tree.kind)
        assertNull(tree.savingsRateSummary)
        assertTrue(tree.hasData)
        assertEquals("Net Worth", tree.root.displayName)
        assertTrue(tree.root.children.isEmpty())
        assertEquals(0, tree.root.summary.totalOrEnding.compareTo(BigDecimal("105000")))
        assertEquals(0, tree.root.summary.periodChange!!.compareTo(BigDecimal("5000")))
        assertEquals(MonthPoint(feb2026, BigDecimal("108000")), tree.root.summary.peakPoint)
        assertEquals(MonthPoint(jan2026, BigDecimal("100000")), tree.root.summary.lowPoint)
    }

    @Test
    fun `savings with cumulative balance false aggregates as flow with sum and monthly average`() {
        val report =
            Report(
                name = ReportNames.Savings.name,
                withCumulativeBalance = false,
                accounts =
                    listOf(
                        Report.Account(
                            name = "Savings",
                            order = 0,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("1000"),
                                    feb2026 to BigDecimal("1500"),
                                    mar2026 to BigDecimal("2000"),
                                ),
                        ),
                        Report.Account(
                            name = "Savings:Retirement",
                            order = 1,
                            monthTotals =
                                mapOf(
                                    jan2026 to BigDecimal("600"),
                                    feb2026 to BigDecimal("900"),
                                    mar2026 to BigDecimal("1200"),
                                ),
                        ),
                    ),
            )

        val tree = ReportTreeBuilder.build(report = report, periodMonths = listOf(jan2026, feb2026, mar2026))

        assertEquals(ReportKind.Flow, tree.kind)
        assertNull(tree.savingsRateSummary)
        assertEquals(0, tree.root.summary.totalOrEnding.compareTo(BigDecimal("4500")))
        assertEquals(0, tree.root.summary.monthlyAvg!!.compareTo(BigDecimal("1500")))
        assertNull(tree.root.summary.periodChange)

        val retirement = tree.root.children.single()
        assertEquals(0, retirement.summary.totalOrEnding.compareTo(BigDecimal("2700")))
        assertEquals(0, retirement.summary.monthlyAvg!!.compareTo(BigDecimal("900")))
    }
}
