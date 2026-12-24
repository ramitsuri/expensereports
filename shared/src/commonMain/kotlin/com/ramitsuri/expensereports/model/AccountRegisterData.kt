package com.ramitsuri.expensereports.model

data class AccountRegisterData(
    val account: Account? = null,
    val totalBalanceCents: Long = 0L,
    val totalTransactionCount: Int = 0,
    val matchingCount: Int = 0,
    val rows: List<RegisterRow> = emptyList(),
)
