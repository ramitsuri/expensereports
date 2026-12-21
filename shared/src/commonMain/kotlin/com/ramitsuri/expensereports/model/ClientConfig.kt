package com.ramitsuri.expensereports.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ClientConfig(
    @SerialName("excluded_top_expense_accounts")
    val excludedTopExpenseAccounts: List<String> = listOf("Expenses:Apartment Rent"),
    @SerialName("cash_group_name")
    val cashGroupName: String = "Cash",
    @SerialName("credit_cards_group_name")
    val creditCardsGroupName: String = "Credit Cards",
    @SerialName("retirement_group_name")
    val retirementGroupName: String = "Retirement",
    @SerialName("travel_group_name")
    val travelGroupName: String = "Travel",
    @SerialName("top_expenses_limit")
    val topExpensesLimit: Int = 5,
    @SerialName("recent_transactions_limit")
    val recentTransactionsLimit: Int = 3,
)
