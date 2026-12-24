package com.ramitsuri.expensereports.ui.register

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ramitsuri.expensereports.model.Account
import com.ramitsuri.expensereports.model.RegisterRow
import com.ramitsuri.expensereports.model.Transaction
import com.ramitsuri.expensereports.model.TransactionSplit
import com.ramitsuri.expensereports.ui.theme.redColor
import com.ramitsuri.expensereports.utils.format
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewState: RegisterViewState,
    onAccountSelected: (String) -> Unit,
    onSearchTextChanged: (String) -> Unit,
    onToggleSortOrder: () -> Unit,
    onRefresh: () -> Unit,
    onSearchClick: () -> Unit,
    onTransactionClicked: (Transaction) -> Unit,
    onDismissSplitDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAccountPicker by remember { mutableStateOf(false) }

    val account = viewState.registerData.account
    val signMultiplier = account?.signMultiplier ?: 1L

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showAccountPicker = true }
                                .padding(vertical = 4.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text =
                                    account?.displayName?.ifEmpty { account.fullPath }
                                        ?: account?.fullPath
                                        ?: "Select Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (account != null && account.fullPath != account.displayName) {
                                Text(
                                    text = account.fullPath,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.ArrowDropDown,
                            contentDescription = "Select Account",
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onToggleSortOrder) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Sort",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (viewState.sortDescending) "Newest" else "Oldest")
                    }
                    IconButton(onClick = onSearchClick) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search Transactions",
                        )
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh",
                        )
                    }
                },
            )
        },
        modifier =
            modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding(),
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            // Summary Bar
            SummaryBar(
                account = account,
                totalBalanceCents = viewState.registerData.totalBalanceCents,
                totalTransactionCount = viewState.registerData.totalTransactionCount,
                matchingCount = viewState.registerData.matchingCount,
                signMultiplier = signMultiplier,
            )

            // Inline Filter Bar
            PaddingBox {
                OutlinedTextField(
                    value = viewState.searchText,
                    onValueChange = onSearchTextChanged,
                    placeholder = { Text("Filter description, num, memo...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        if (viewState.searchText.isNotEmpty()) {
                            IconButton(onClick = { onSearchTextChanged("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = "Clear search",
                                )
                            }
                        }
                    },
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Rows List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(
                    items = viewState.registerData.rows,
                    key = { it.transaction.id },
                ) { row ->
                    RegisterRowItem(
                        row = row,
                        signMultiplier = signMultiplier,
                        onClick = { onTransactionClicked(row.transaction) },
                    )
                }
            }
        }
    }

    if (showAccountPicker) {
        AccountPickerDialog(
            selectableAccounts = viewState.selectableAccounts,
            selectedAccountGuid = viewState.selectedAccountGuid,
            onAccountSelected = { guid ->
                onAccountSelected(guid)
                showAccountPicker = false
            },
            onDismiss = { showAccountPicker = false },
        )
    }

    if (viewState.selectedSplitTransaction != null) {
        SplitDetailSheet(
            transaction = viewState.selectedSplitTransaction,
            currentAccountGuid = viewState.selectedAccountGuid ?: "",
            onDismiss = onDismissSplitDetail,
        )
    }
}

@Composable
private fun PaddingBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        content()
    }
}

@Composable
private fun SummaryBar(
    account: Account?,
    totalBalanceCents: Long,
    totalTransactionCount: Int,
    matchingCount: Int,
    signMultiplier: Long,
) {
    val signedBalanceCents = totalBalanceCents * signMultiplier
    val balanceBigDecimal = BigDecimal(signedBalanceCents).movePointLeft(2)
    val balanceStr = balanceBigDecimal.format(stripZeros = false)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Total Balance",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = balanceStr,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (signedBalanceCents < 0) redColor else MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                if (account != null) {
                    Text(
                        text = account.accountType,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val countText =
                    if (matchingCount != totalTransactionCount) {
                        "$matchingCount of $totalTransactionCount txs"
                    } else {
                        "$totalTransactionCount txs"
                    }
                Text(
                    text = countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RegisterRowItem(
    row: RegisterRow,
    signMultiplier: Long,
    onClick: () -> Unit,
) {
    val signedNetCents = row.netAmountCents * signMultiplier
    val netBigDecimal = BigDecimal(signedNetCents).movePointLeft(2)
    val netStr = netBigDecimal.format(stripZeros = false)

    val signedRunningCents = row.runningBalanceCents * signMultiplier
    val runningBigDecimal = BigDecimal(signedRunningCents).movePointLeft(2)
    val runningStr = runningBigDecimal.format(stripZeros = false)

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clickable(onClick = onClick),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = row.transaction.description,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = netStr,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (signedNetCents < 0) redColor else MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = row.transaction.date.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (row.transferAccountDisplay.isNotEmpty()) {
                        val isMultiSplit = row.transaction.splits.size > 2
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color =
                                if (isMultiSplit) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                        ) {
                            Text(
                                text = row.transferAccountDisplay,
                                style = MaterialTheme.typography.labelSmall,
                                color =
                                    if (isMultiSplit) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Text(
                    text = "Bal: $runningStr",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountPickerDialog(
    selectableAccounts: List<Account>,
    selectedAccountGuid: String?,
    onAccountSelected: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredAccounts =
        remember(selectableAccounts, searchQuery) {
            if (searchQuery.isBlank()) {
                selectableAccounts
            } else {
                val q = searchQuery.trim()
                selectableAccounts.filter {
                    it.fullPath.contains(q, ignoreCase = true) ||
                        it.name.contains(q, ignoreCase = true) ||
                        it.displayName.contains(q, ignoreCase = true)
                }
            }
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
        ) {
            Text(
                text = "Select Account",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            PaddingBox {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search account path...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(360.dp),
            ) {
                items(
                    items = filteredAccounts,
                    key = { it.guid },
                ) { account ->
                    val isSelected = account.guid == selectedAccountGuid
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onAccountSelected(account.guid) }
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.displayName.ifEmpty { account.fullPath },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            )
                            Text(
                                text = account.fullPath,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SplitDetailSheet(
    transaction: Transaction,
    currentAccountGuid: String,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Text(
                text = transaction.description,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = transaction.date.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (transaction.num.isNotEmpty()) {
                    Text(
                        text = "Num: ${transaction.num}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Splits (${transaction.splits.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = transaction.splits,
                    key = { it.guid.ifEmpty { it.accountGuid + it.valueNum } },
                ) { split ->
                    SplitItem(
                        split = split,
                        isCurrentAccount = split.accountGuid == currentAccountGuid,
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitItem(
    split: TransactionSplit,
    isCurrentAccount: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color =
            if (isCurrentAccount) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = split.accountFullPath.ifEmpty { split.accountName },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrentAccount) FontWeight.Bold else FontWeight.Medium,
                )
                if (split.memo.isNotEmpty()) {
                    Text(
                        text = split.memo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = split.amount.format(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (split.valueNum < 0) redColor else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
