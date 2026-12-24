package com.ramitsuri.expensereports.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ramitsuri.expensereports.model.Account
import com.ramitsuri.expensereports.model.Transaction
import com.ramitsuri.expensereports.repository.MainRepository
import com.ramitsuri.expensereports.settings.Settings
import com.ramitsuri.expensereports.utils.combine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RegisterViewModel(
    private val mainRepository: MainRepository,
    private val settings: Settings,
) : ViewModel() {

    private val selectableAccounts = MutableStateFlow<List<Account>>(emptyList())
    private val selectedAccountGuid = MutableStateFlow<String?>(null)
    private val searchText = MutableStateFlow("")
    private val sortDescending = MutableStateFlow(true)
    private val isRefreshing = MutableStateFlow(false)
    private val selectedSplitTransaction = MutableStateFlow<Transaction?>(null)

    private data class RegisterParams(
        val accounts: List<Account>,
        val accountGuid: String?,
        val search: String,
        val sortDesc: Boolean,
        val refreshing: Boolean,
        val selectedTx: Transaction?,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val viewState: StateFlow<RegisterViewState> =
        combine(
            selectableAccounts,
            selectedAccountGuid,
            searchText,
            sortDescending,
            isRefreshing,
            selectedSplitTransaction,
        ) { accounts, accountGuid, search, sortDesc, refreshing, selectedTx ->
            RegisterParams(accounts, accountGuid, search, sortDesc, refreshing, selectedTx)
        }.flatMapLatest { params ->
            val accountGuid = params.accountGuid
            if (accountGuid == null) {
                flowOf(
                    RegisterViewState(
                        selectableAccounts = params.accounts,
                        selectedAccountGuid = null,
                        searchText = params.search,
                        sortDescending = params.sortDesc,
                        isRefreshing = params.refreshing,
                        selectedSplitTransaction = params.selectedTx,
                    ),
                )
            } else {
                mainRepository.getAccountRegister(
                    accountGuid = accountGuid,
                    orderDescending = params.sortDesc,
                    searchQuery = params.search.ifEmpty { null },
                ).map { registerData ->
                    RegisterViewState(
                        selectableAccounts = params.accounts,
                        selectedAccountGuid = accountGuid,
                        searchText = params.search,
                        sortDescending = params.sortDesc,
                        isRefreshing = params.refreshing,
                        registerData = registerData,
                        selectedSplitTransaction = params.selectedTx,
                    )
                }
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            RegisterViewState(),
        )

    init {
        viewModelScope.launch {
            val savedGuid = settings.getLastSelectedAccountGuid()
            selectedAccountGuid.value = savedGuid
            mainRepository.getSelectableAccounts().collect { accounts ->
                selectableAccounts.value = accounts
                if (accounts.isNotEmpty()) {
                    val currentGuid = selectedAccountGuid.value
                    if (currentGuid == null || accounts.none { it.guid == currentGuid }) {
                        val fallbackGuid = accounts.first().guid
                        selectedAccountGuid.value = fallbackGuid
                        settings.setLastSelectedAccountGuid(fallbackGuid)
                    }
                }
            }
        }
    }

    fun selectAccount(guid: String) {
        selectedAccountGuid.update { guid }
        viewModelScope.launch {
            settings.setLastSelectedAccountGuid(guid)
        }
    }

    fun toggleSortOrder() {
        sortDescending.update { !it }
    }

    fun onSearchTextChanged(query: String) {
        searchText.update { query }
    }

    fun refresh() {
        viewModelScope.launch {
            isRefreshing.update { true }
            try {
                mainRepository.refresh()
            } finally {
                isRefreshing.update { false }
            }
        }
    }

    fun onTransactionClicked(transaction: Transaction) {
        selectedSplitTransaction.update { transaction }
    }

    fun onDismissSplitDetail() {
        selectedSplitTransaction.update { null }
    }
}
