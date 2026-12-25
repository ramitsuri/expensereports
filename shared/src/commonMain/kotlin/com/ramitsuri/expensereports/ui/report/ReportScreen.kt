package com.ramitsuri.expensereports.ui.report

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ramitsuri.expensereports.model.MonthPoint
import com.ramitsuri.expensereports.model.MonthYear
import com.ramitsuri.expensereports.model.Period
import com.ramitsuri.expensereports.model.ReportKind
import com.ramitsuri.expensereports.model.ReportNames
import com.ramitsuri.expensereports.model.ReportNode
import com.ramitsuri.expensereports.model.ReportTree
import com.ramitsuri.expensereports.model.SavingsRateSummary
import com.ramitsuri.expensereports.model.formatted
import com.ramitsuri.expensereports.utils.divideForCalculation
import com.ramitsuri.expensereports.utils.format
import com.ramitsuri.expensereports.utils.formatPercent
import com.ramitsuri.expensereports.utils.formatted
import expensereports.shared.generated.resources.Res
import expensereports.shared.generated.resources.after_tax_income_label
import expensereports.shared.generated.resources.cancel
import expensereports.shared.generated.resources.net_worth
import expensereports.shared.generated.resources.ok
import expensereports.shared.generated.resources.period_custom
import expensereports.shared.generated.resources.period_specific_month
import expensereports.shared.generated.resources.report_account_details
import expensereports.shared.generated.resources.report_accounts_count
import expensereports.shared.generated.resources.report_empty_body
import expensereports.shared.generated.resources.report_empty_title
import expensereports.shared.generated.resources.report_ending
import expensereports.shared.generated.resources.report_low
import expensereports.shared.generated.resources.report_monthly_avg
import expensereports.shared.generated.resources.report_net_change
import expensereports.shared.generated.resources.report_net_saved
import expensereports.shared.generated.resources.report_one_account_count
import expensereports.shared.generated.resources.report_open_in_register
import expensereports.shared.generated.resources.report_peak
import expensereports.shared.generated.resources.report_percent_of_parent
import expensereports.shared.generated.resources.report_period_change
import expensereports.shared.generated.resources.report_root
import expensereports.shared.generated.resources.report_select_month
import expensereports.shared.generated.resources.report_share_of_parent
import expensereports.shared.generated.resources.report_tap_month_hint
import expensereports.shared.generated.resources.report_total
import expensereports.shared.generated.resources.report_view_transactions
import expensereports.shared.generated.resources.savings_rate
import expensereports.shared.generated.resources.year
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.stringResource
import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    viewState: ReportViewState,
    onReportSelected: (ReportNames) -> Unit,
    onPeriodSelected: (Period) -> Unit,
    onDrillDown: (String) -> Unit,
    onBreadcrumbClick: (Int) -> Unit,
    onBack: () -> Unit,
    onRowClick: (ReportNode) -> Unit = {},
    onDismissDetail: () -> Unit = {},
    onToggleFocusedMonth: (MonthYear) -> Unit = {},
    onNavigateFromDetail: (ReportNavigationTarget) -> Unit = {},
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding(),
    ) {
        val scrollBehavior =
            TopAppBarDefaults.enterAlwaysScrollBehavior(
                rememberTopAppBarState(),
            )
        Toolbar(
            scrollBehavior = scrollBehavior,
            selectedReport = viewState.selectedReport,
            selectedPeriod = viewState.selectedPeriod,
            onReportSelected = onReportSelected,
            onPeriodSelected = onPeriodSelected,
            onBack = onBack,
        )
        when {
            viewState.isLoading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            viewState.isEmpty -> {
                EmptyReportState()
            }

            else -> {
                val tree = viewState.tree!!
                if (viewState.selectedReport == ReportNames.NetWorth) {
                    NetWorthFocusedContent(
                        node = tree.root,
                        focusedMonth = viewState.focusedMonth,
                        onToggleFocusedMonth = onToggleFocusedMonth,
                    )
                } else {
                    val currentNode = viewState.currentNode ?: tree.root
                    ReportDrillDownContent(
                        tree = tree,
                        currentNode = currentNode,
                        breadcrumbs = viewState.breadcrumbs,
                        rows = viewState.visibleRows,
                        onDrillDown = onDrillDown,
                        onBreadcrumbClick = onBreadcrumbClick,
                        onRowClick = onRowClick,
                    )
                }
            }
        }
    }

    val detailState = viewState.detailState
    val tree = viewState.tree
    if (detailState != null && tree != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissDetail,
            sheetState = sheetState,
        ) {
            ReportDetailSheetContent(
                detailState = detailState,
                kind = tree.kind,
                onToggleFocusedMonth = onToggleFocusedMonth,
                onNavigateFromDetail = { target ->
                    onDismissDetail()
                    onNavigateFromDetail(target)
                },
            )
        }
    }
}

@Composable
private fun ReportDrillDownContent(
    tree: ReportTree,
    currentNode: ReportNode,
    breadcrumbs: List<String>,
    rows: List<ReportNode>,
    onDrillDown: (String) -> Unit,
    onBreadcrumbClick: (Int) -> Unit,
    onRowClick: (ReportNode) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val savingsRateSummary = tree.savingsRateSummary
        if (savingsRateSummary != null) {
            item(key = "savings_rate_summary") {
                SavingsRateSummaryCard(summary = savingsRateSummary)
            }
        } else if (!currentNode.isVirtual) {
            item(key = "summary_strip") {
                SummaryStrip(
                    node = currentNode,
                    kind = tree.kind,
                    isSingleMonth = tree.isSingleMonth,
                )
            }
        }

        if (breadcrumbs.isNotEmpty()) {
            item(key = "breadcrumbs") {
                BreadcrumbBar(
                    rootLabel = tree.root.displayName.ifEmpty { stringResource(Res.string.report_root) },
                    breadcrumbs = breadcrumbs,
                    onBreadcrumbClick = onBreadcrumbClick,
                )
            }
        }

        items(
            items = rows,
            key = { it.fullPath },
        ) { node ->
            ReportAccountRow(
                node = node,
                kind = tree.kind,
                isSingleMonth = tree.isSingleMonth,
                onClick = {
                    if (node.children.isNotEmpty()) {
                        onDrillDown(node.fullPath)
                    } else {
                        onRowClick(node)
                    }
                },
                onDetailClick = { onRowClick(node) },
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(64.dp))
        }
    }
}

@Composable
private fun SavingsRateSummaryCard(summary: SavingsRateSummary) {
    val rateFormatted =
        if (summary.savingsRatePercent.compareTo(BigDecimal.ZERO) == 0) {
            "0%"
        } else {
            summary.savingsRatePercent.divideForCalculation(BigDecimal(100)).formatPercent()
        }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SummaryMetric(
                label = stringResource(Res.string.after_tax_income_label),
                value = summary.afterTaxIncome.format(),
            )
            SummaryMetric(
                label = stringResource(Res.string.report_net_saved),
                value = summary.netSaved.format(),
                valueColor = deltaColor(summary.netSaved, ReportKind.Balance),
            )
            SummaryMetric(
                label = stringResource(Res.string.savings_rate),
                value = rateFormatted,
                valueColor = deltaColor(summary.savingsRatePercent, ReportKind.Balance),
            )
        }
    }
}

@Composable
private fun NetWorthFocusedContent(
    node: ReportNode,
    focusedMonth: MonthYear?,
    onToggleFocusedMonth: (MonthYear) -> Unit,
) {
    val summary = node.summary
    val focusedPoint =
        focusedMonth?.let { month ->
            node.series.firstOrNull { it.monthYear == month }
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "net_worth_headline") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.net_worth),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = summary.totalOrEnding.format(),
                        style =
                            MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                    )
                    summary.periodChange?.let { change ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatSigned(change),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                color = deltaColor(change, ReportKind.Balance),
                            )
                            Text(
                                text = stringResource(Res.string.report_net_change),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (node.series.isNotEmpty()) {
            item(key = "net_worth_chart") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color =
                            if (focusedPoint != null) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (focusedPoint != null) {
                                Text(
                                    text = focusedPoint.monthYear.formatted(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = focusedPoint.value.format(),
                                    style =
                                        MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            } else {
                                Text(
                                    text = stringResource(Res.string.report_tap_month_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    InteractiveLineAreaChart(
                        points = node.series,
                        focusedMonth = focusedMonth,
                        onMonthTapped = onToggleFocusedMonth,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = node.series.first().monthYear.formatted(),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (node.series.size > 1) {
                            Text(
                                text = node.series.last().monthYear.formatted(),
                                style =
                                    MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item(key = "net_worth_peak_low") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailKpiCard(
                    label = stringResource(Res.string.report_peak),
                    value = summary.peakPoint?.value?.format() ?: "-",
                    subValue = summary.peakPoint?.monthYear?.formatted(),
                    modifier = Modifier.weight(1f),
                )
                DetailKpiCard(
                    label = stringResource(Res.string.report_low),
                    value = summary.lowPoint?.value?.format() ?: "-",
                    subValue = summary.lowPoint?.monthYear?.formatted(),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(64.dp))
        }
    }
}

@Composable
private fun SummaryStrip(
    node: ReportNode,
    kind: ReportKind,
    isSingleMonth: Boolean,
) {
    val summary = node.summary
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SummaryMetric(
                label =
                    stringResource(
                        if (kind == ReportKind.Flow) Res.string.report_total else Res.string.report_ending,
                    ),
                value = summary.totalOrEnding.format(),
            )

            if (isSingleMonth) {
                summary.comparisonDelta?.let { delta ->
                    SummaryMetric(
                        label = summary.comparisonLabel ?: "",
                        value = formatSigned(delta),
                        valueColor = deltaColor(delta, kind),
                    )
                }
            } else if (kind == ReportKind.Flow) {
                summary.monthlyAvg?.let { avg ->
                    SummaryMetric(
                        label = stringResource(Res.string.report_monthly_avg),
                        value = avg.format(),
                    )
                }
                summary.peakPoint?.let { peak ->
                    SummaryMetric(
                        label = stringResource(Res.string.report_peak),
                        value = peak.value.format(),
                        subValue = peak.monthYear.formatted(),
                    )
                }
            } else {
                summary.periodChange?.let { change ->
                    SummaryMetric(
                        label = stringResource(Res.string.report_period_change),
                        value = formatSigned(change),
                        valueColor = deltaColor(change, kind),
                    )
                }
                summary.peakPoint?.let { peak ->
                    SummaryMetric(
                        label = stringResource(Res.string.report_peak),
                        value = peak.value.format(),
                        subValue = peak.monthYear.formatted(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    subValue: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style =
                MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            color = valueColor,
        )
        if (subValue != null) {
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BreadcrumbBar(
    rootLabel: String,
    breadcrumbs: List<String>,
    onBreadcrumbClick: (Int) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = rootLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier =
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onBreadcrumbClick(-1) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
        )
        breadcrumbs.forEachIndexed { index, path ->
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val isLast = index == breadcrumbs.lastIndex
            val label = path.substringAfterLast(':')
            Text(
                text = label,
                style =
                    MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                color =
                    if (isLast) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(enabled = !isLast) { onBreadcrumbClick(index) }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ReportAccountRow(
    node: ReportNode,
    kind: ReportKind,
    isSingleMonth: Boolean,
    onClick: () -> Unit,
    onDetailClick: () -> Unit,
) {
    val hasChildren = node.children.isNotEmpty()
    val summary = node.summary
    val shareFraction = summary.shareOfParent?.toFloat()?.coerceIn(0f, 1f)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = node.displayName,
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (hasChildren) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (hasChildren) {
                val countText =
                    if (node.children.size == 1) {
                        stringResource(Res.string.report_one_account_count)
                    } else {
                        stringResource(Res.string.report_accounts_count, node.children.size)
                    }
                Text(
                    text = countText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (shareFraction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(shareFraction)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    val shareLabel = stringResource(Res.string.report_share_of_parent)
                    Text(
                        text = "${summary.shareOfParent.formatPercent()} $shareLabel",
                        style =
                            MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (!isSingleMonth && node.series.size >= 2) {
            InlineSparkline(
                points = node.series,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(width = 56.dp, height = 24.dp),
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = summary.totalOrEnding.format(),
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
            )

            val deltaText =
                if (isSingleMonth) {
                    summary.comparisonDelta?.let { delta ->
                        "${formatSigned(delta)} ${summary.comparisonLabel.orEmpty()}".trim()
                    }
                } else if (kind == ReportKind.Balance) {
                    summary.periodChange?.let { formatSigned(it) }
                } else {
                    summary.monthlyAvg?.let { "${it.format()}/mo" }
                }

            if (deltaText != null) {
                val color =
                    if (isSingleMonth && summary.comparisonDelta != null) {
                        deltaColor(summary.comparisonDelta, kind)
                    } else if (kind == ReportKind.Balance && summary.periodChange != null) {
                        deltaColor(summary.periodChange, kind)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                Text(
                    text = deltaText,
                    style =
                        MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    color = color,
                )
            }
        }

        if (hasChildren) {
            IconButton(
                onClick = onDetailClick,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(Res.string.report_account_details),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReportDetailSheetContent(
    detailState: ReportDetailState,
    kind: ReportKind,
    onToggleFocusedMonth: (MonthYear) -> Unit,
    onNavigateFromDetail: (ReportNavigationTarget) -> Unit,
) {
    val node = detailState.node
    val summary = node.summary
    val focusedPoint =
        detailState.focusedMonth?.let { month ->
            node.series.firstOrNull { it.monthYear == month }
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = node.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (node.fullPath.isNotBlank()) {
                Text(
                    text = node.fullPath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Focused month readout or hint
        if (node.series.isNotEmpty()) {
            Surface(
                color =
                    if (focusedPoint != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (focusedPoint != null) {
                        Text(
                            text = focusedPoint.monthYear.formatted(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = focusedPoint.value.format(),
                            style =
                                MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        Text(
                            text = stringResource(Res.string.report_tap_month_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (kind == ReportKind.Flow) {
                InteractiveBarChart(
                    points = node.series,
                    focusedMonth = detailState.focusedMonth,
                    onMonthTapped = onToggleFocusedMonth,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                )
            } else {
                InteractiveLineAreaChart(
                    points = node.series,
                    focusedMonth = detailState.focusedMonth,
                    onMonthTapped = onToggleFocusedMonth,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = node.series.first().monthYear.formatted(),
                    style =
                        MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (node.series.size > 1) {
                    Text(
                        text = node.series.last().monthYear.formatted(),
                        style =
                            MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Summary KPI grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailKpiCard(
                    label =
                        stringResource(
                            if (kind == ReportKind.Flow) Res.string.report_total else Res.string.report_ending,
                        ),
                    value = summary.totalOrEnding.format(),
                    modifier = Modifier.weight(1f),
                )
                if (kind == ReportKind.Flow) {
                    DetailKpiCard(
                        label = stringResource(Res.string.report_monthly_avg),
                        value = summary.monthlyAvg?.format() ?: "-",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    DetailKpiCard(
                        label = stringResource(Res.string.report_period_change),
                        value = summary.periodChange?.let { formatSigned(it) } ?: "-",
                        valueColor =
                            summary.periodChange?.let { deltaColor(it, kind) }
                                ?: MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailKpiCard(
                    label = stringResource(Res.string.report_peak),
                    value = summary.peakPoint?.value?.format() ?: "-",
                    subValue = summary.peakPoint?.monthYear?.formatted(),
                    modifier = Modifier.weight(1f),
                )
                DetailKpiCard(
                    label = stringResource(Res.string.report_low),
                    value = summary.lowPoint?.value?.format() ?: "-",
                    subValue = summary.lowPoint?.monthYear?.formatted(),
                    modifier = Modifier.weight(1f),
                )
            }
            if (summary.shareOfParent != null) {
                DetailKpiCard(
                    label = stringResource(Res.string.report_percent_of_parent),
                    value = summary.shareOfParent.formatPercent(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        val navigationTarget = detailState.navigationTarget
        if (navigationTarget != null) {
            Button(
                onClick = { onNavigateFromDetail(navigationTarget) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text =
                        stringResource(
                            when (navigationTarget) {
                                is ReportNavigationTarget.Register -> Res.string.report_open_in_register
                                is ReportNavigationTarget.TransactionSearch -> Res.string.report_view_transactions
                            },
                        ),
                )
            }
        }
    }
}

@Composable
private fun DetailKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subValue: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Card(
        modifier = modifier,
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                color = valueColor,
            )
            if (subValue != null) {
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun InteractiveBarChart(
    points: List<MonthPoint>,
    focusedMonth: MonthYear?,
    onMonthTapped: (MonthYear) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val dimmedColor = primaryColor.copy(alpha = 0.28f)
    val baselineColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier =
            modifier.pointerInput(points) {
                detectTapGestures { offset ->
                    if (points.isEmpty()) return@detectTapGestures
                    val slotWidth = size.width.toFloat() / points.size
                    val index = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                    onMonthTapped(points[index].monthYear)
                }
            },
    ) {
        if (points.isEmpty()) return@Canvas
        val values = points.map { it.value.toFloat() }
        val maxVal = maxOf(values.max(), 0f)
        val minVal = minOf(values.min(), 0f)
        val range = (maxVal - minVal).takeIf { it > 0f } ?: 1f
        val topPadding = 8.dp.toPx()
        val bottomPadding = 8.dp.toPx()
        val usableHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
        val zeroY = topPadding + (maxVal / range) * usableHeight

        drawLine(
            color = baselineColor,
            start = Offset(0f, zeroY),
            end = Offset(size.width, zeroY),
            strokeWidth = 1.dp.toPx(),
        )

        val slotWidth = size.width / points.size
        val barWidth = (slotWidth * 0.68f).coerceIn(4.dp.toPx(), 32.dp.toPx())
        val cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

        points.forEachIndexed { index, point ->
            val value = point.value.toFloat()
            val barColor =
                if (focusedMonth == null || focusedMonth == point.monthYear) {
                    primaryColor
                } else {
                    dimmedColor
                }
            val barHeight = (abs(value) / range) * usableHeight
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            val top = if (value >= 0f) zeroY - barHeight else zeroY
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight.coerceAtLeast(2.dp.toPx())),
                cornerRadius = cornerRadius,
            )
        }
    }
}

@Composable
private fun InteractiveLineAreaChart(
    points: List<MonthPoint>,
    focusedMonth: MonthYear?,
    onMonthTapped: (MonthYear) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val areaColor = primaryColor.copy(alpha = 0.16f)
    val guideColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier =
            modifier.pointerInput(points) {
                detectTapGestures { offset ->
                    if (points.isEmpty()) return@detectTapGestures
                    val index =
                        if (points.size == 1) {
                            0
                        } else {
                            val stepX = size.width.toFloat() / (points.size - 1)
                            (offset.x / stepX).roundToInt().coerceIn(0, points.lastIndex)
                        }
                    onMonthTapped(points[index].monthYear)
                }
            },
    ) {
        if (points.isEmpty()) return@Canvas
        val values = points.map { it.value.toFloat() }
        val minVal = values.min()
        val maxVal = values.max()
        val range = maxVal - minVal
        val topPadding = 12.dp.toPx()
        val bottomPadding = 12.dp.toPx()
        val usableHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
        val stepX = if (points.size == 1) 0f else size.width / (points.size - 1)

        val coords =
            points.mapIndexed { index, point ->
                val x = if (points.size == 1) size.width / 2f else index * stepX
                val normalizedY = if (range == 0f) 0.5f else 1f - ((point.value.toFloat() - minVal) / range)
                val y = topPadding + normalizedY * usableHeight
                Offset(x, y)
            }

        if (coords.size >= 2) {
            val linePath = Path()
            val areaPath = Path()
            coords.forEachIndexed { index, pt ->
                if (index == 0) {
                    linePath.moveTo(pt.x, pt.y)
                    areaPath.moveTo(pt.x, size.height)
                    areaPath.lineTo(pt.x, pt.y)
                } else {
                    linePath.lineTo(pt.x, pt.y)
                    areaPath.lineTo(pt.x, pt.y)
                }
            }
            areaPath.lineTo(coords.last().x, size.height)
            areaPath.close()

            drawPath(path = areaPath, color = areaColor)
            drawPath(
                path = linePath,
                color = primaryColor,
                style =
                    Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
            )
        }

        points.forEachIndexed { index, point ->
            val pt = coords[index]
            val isFocused = focusedMonth == point.monthYear
            if (isFocused) {
                drawLine(
                    color = guideColor,
                    start = Offset(pt.x, 0f),
                    end = Offset(pt.x, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            drawCircle(
                color = primaryColor,
                radius = if (isFocused) 5.5.dp.toPx() else 3.dp.toPx(),
                center = pt,
            )
        }
    }
}

@Composable
private fun InlineSparkline(
    points: List<MonthPoint>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val values = remember(points) { points.map { it.value.toFloat() } }
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.min()
        val maxVal = values.max()
        val range = maxVal - minVal
        val stepX = size.width / (values.size - 1)
        val verticalPadding = 2.dp.toPx()
        val usableHeight = (size.height - verticalPadding * 2).coerceAtLeast(1f)

        val path = Path()
        values.forEachIndexed { index, value ->
            val normalizedY =
                if (range == 0f) {
                    0.5f
                } else {
                    1f - ((value - minVal) / range)
                }
            val x = index * stepX
            val y = verticalPadding + normalizedY * usableHeight
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }

        drawPath(
            path = path,
            color = color,
            style =
                Stroke(
                    width = 1.75.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
        )

        val lastX = (values.size - 1) * stepX
        val lastNormalizedY = if (range == 0f) 0.5f else 1f - ((values.last() - minVal) / range)
        val lastY = verticalPadding + lastNormalizedY * usableHeight
        drawCircle(
            color = color,
            radius = 2.25.dp.toPx(),
            center = Offset(lastX, lastY),
        )
    }
}

@Composable
private fun EmptyReportState() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(Res.string.report_empty_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.report_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatSigned(value: BigDecimal): String {
    val sign = if (value > BigDecimal.ZERO) "+" else ""
    return "$sign${value.format()}"
}

@Composable
private fun deltaColor(
    value: BigDecimal,
    kind: ReportKind,
): Color {
    val cmp = value.compareTo(BigDecimal.ZERO)
    if (cmp == 0) return MaterialTheme.colorScheme.onSurfaceVariant
    // For flows like Expenses, higher isn't necessarily "good", so keep neutral onSurfaceVariant
    return when (kind) {
        ReportKind.Balance ->
            if (cmp > 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
        ReportKind.Flow -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Toolbar(
    selectedReport: ReportNames,
    selectedPeriod: Period,
    scrollBehavior: TopAppBarScrollBehavior,
    onReportSelected: (ReportNames) -> Unit,
    onPeriodSelected: (Period) -> Unit,
    onBack: () -> Unit,
) {
    TopAppBar(
        colors =
            TopAppBarDefaults
                .topAppBarColors()
                .copy(scrolledContainerColor = MaterialTheme.colorScheme.background),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ReportSelector(
                    selectedReport = selectedReport,
                    onReportSelected = onReportSelected,
                )
                Spacer(modifier = Modifier.weight(1f))
                PeriodSelector(
                    selectedPeriod = selectedPeriod,
                    onPeriodSelected = onPeriodSelected,
                )
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier =
                    Modifier
                        .size(48.dp)
                        .padding(4.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "",
                )
            }
        },
        actions = { },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun ReportSelector(
    selectedReport: ReportNames,
    onReportSelected: (ReportNames) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .clickable(onClick = { showMenu = true })
                    .padding(8.dp),
        ) {
            Text(text = selectedReport.name, style = MaterialTheme.typography.bodySmall)
            Icon(
                imageVector = Icons.Outlined.ArrowDropDown,
                contentDescription = "dropdown",
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
        ) {
            ReportNames.all.forEach {
                DropdownMenuItem(
                    text = { Text(it.name, style = MaterialTheme.typography.bodySmall) },
                    onClick = {
                        showMenu = false
                        onReportSelected(it)
                    },
                )
            }
        }
    }
}

@Composable
private fun PeriodSelector(
    selectedPeriod: Period,
    onPeriodSelected: (Period) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    var showCustomPeriodDialog by remember { mutableStateOf(false) }
    var showSpecificMonthDialog by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .clickable(onClick = { showMenu = true })
                    .padding(8.dp),
        ) {
            Text(text = selectedPeriod.formatted(), style = MaterialTheme.typography.bodySmall)
            Icon(
                imageVector = Icons.Outlined.ArrowDropDown,
                contentDescription = "dropdown",
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
        ) {
            Period.all.forEach { item ->
                val label =
                    when (item) {
                        is Period.SingleMonth -> stringResource(Res.string.period_specific_month)
                        is Period.Custom -> stringResource(Res.string.period_custom)
                        else -> item.formatted()
                    }
                DropdownMenuItem(
                    text = { Text(label, style = MaterialTheme.typography.bodySmall) },
                    onClick = {
                        showMenu = false
                        when (item) {
                            is Period.SingleMonth -> showSpecificMonthDialog = true
                            is Period.Custom -> showCustomPeriodDialog = true
                            else -> onPeriodSelected(item)
                        }
                    },
                )
            }
        }
    }
    SpecificMonthDialog(
        show = showSpecificMonthDialog,
        initialMonthYear =
            (selectedPeriod as? Period.SingleMonth)?.monthYear
                ?: MonthYear.now(),
        onMonthSelected = {
            onPeriodSelected(Period.SingleMonth(it))
            showSpecificMonthDialog = false
        },
        onDismiss = { showSpecificMonthDialog = false },
    )
    CustomPeriodDialog(
        show = showCustomPeriodDialog,
        onPeriodSet = {
            onPeriodSelected(it)
            showCustomPeriodDialog = false
        },
        onDismiss = { showCustomPeriodDialog = false },
    )
}

@Composable
private fun SpecificMonthDialog(
    show: Boolean,
    initialMonthYear: MonthYear,
    onMonthSelected: (MonthYear) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedMonth by remember(show, initialMonthYear) { mutableStateOf(initialMonthYear.month) }
    var selectedYear by remember(show, initialMonthYear) { mutableStateOf<Int?>(initialMonthYear.year) }

    if (show) {
        Dialog(onDismissRequest = onDismiss) {
            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(Res.string.report_select_month),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    MonthYearRow(
                        selectedMonth = selectedMonth,
                        selectedYear = selectedYear,
                        onYearSet = { selectedYear = it },
                        onMonthSet = { selectedMonth = it },
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(text = stringResource(Res.string.cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = {
                                val year = selectedYear ?: return@TextButton
                                onMonthSelected(MonthYear(selectedMonth, year))
                            },
                        ) {
                            Text(text = stringResource(Res.string.ok))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomPeriodDialog(
    show: Boolean,
    onPeriodSet: (Period.Custom) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var startMonth: Month by remember { mutableStateOf(Month.JANUARY) }
    var startYear: Int? by remember { mutableStateOf(null) }
    var endMonth: Month by remember { mutableStateOf(Month.DECEMBER) }
    var endYear: Int? by remember { mutableStateOf(null) }

    if (show) {
        Dialog(onDismissRequest = onDismiss) {
            Card {
                Column(modifier = modifier.padding(16.dp)) {
                    MonthYearRow(
                        selectedMonth = startMonth,
                        selectedYear = startYear,
                        onYearSet = { startYear = it },
                        onMonthSet = { startMonth = it },
                    )
                    Spacer(modifier = modifier.height(16.dp))
                    MonthYearRow(
                        selectedMonth = endMonth,
                        selectedYear = endYear,
                        onYearSet = { endYear = it },
                        onMonthSet = { endMonth = it },
                    )
                    Spacer(modifier = modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = modifier.fillMaxWidth(),
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(text = stringResource(Res.string.cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = {
                                val startMonthYear = startYear?.let { MonthYear(startMonth, it) }
                                val endMonthYear = endYear?.let { MonthYear(endMonth, it) }
                                if (startMonthYear == null || endMonthYear == null) return@TextButton
                                onPeriodSet(
                                    Period.Custom(
                                        start = startMonthYear,
                                        end = endMonthYear,
                                    ),
                                )
                            },
                        ) {
                            Text(text = stringResource(Res.string.ok))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthYearRow(
    selectedMonth: Month,
    selectedYear: Int?,
    onYearSet: (Int?) -> Unit,
    onMonthSet: (Month) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonthSelector(selectedMonth = selectedMonth, onMonthSet = onMonthSet)
        OutlinedTextField(
            value = selectedYear?.toString() ?: "",
            singleLine = true,
            label = {
                Text(stringResource(Res.string.year))
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            onValueChange = { onYearSet(it.take(4).toIntOrNull()) },
        )
    }
}

@Composable
private fun MonthSelector(
    selectedMonth: Month,
    onMonthSet: (Month) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .clickable(onClick = { showMenu = true })
                    .padding(8.dp),
        ) {
            Text(text = selectedMonth.formatted(), style = MaterialTheme.typography.bodyMedium)
            Icon(
                imageVector = Icons.Outlined.ArrowDropDown,
                contentDescription = "dropdown",
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
        ) {
            Month.entries.forEach {
                DropdownMenuItem(
                    text = { Text(it.formatted(), style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        showMenu = false
                        onMonthSet(it)
                    },
                )
            }
        }
    }
}
