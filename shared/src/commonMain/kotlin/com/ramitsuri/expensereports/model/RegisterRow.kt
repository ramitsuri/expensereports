package com.ramitsuri.expensereports.model

data class RegisterRow(
    val transaction: Transaction,
    val netAmountCents: Long,
    val runningBalanceCents: Long,
    val transferAccountDisplay: String,
)
