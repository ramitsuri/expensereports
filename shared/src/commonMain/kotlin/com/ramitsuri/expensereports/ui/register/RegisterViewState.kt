package com.ramitsuri.expensereports.ui.register

import com.ramitsuri.expensereports.model.Account
import com.ramitsuri.expensereports.model.AccountRegisterData
import com.ramitsuri.expensereports.model.Transaction

data class RegisterViewState(
    val selectableAccounts: List<Account> = emptyList(),
    val selectedAccountGuid: String? = null,
    val searchText: String = "",
    val sortDescending: Boolean = true,
    val isRefreshing: Boolean = false,
    val registerData: AccountRegisterData = AccountRegisterData(),
    val selectedSplitTransaction: Transaction? = null,
)
