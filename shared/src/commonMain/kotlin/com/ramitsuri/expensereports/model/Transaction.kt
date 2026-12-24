package com.ramitsuri.expensereports.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
data class Transaction(
    @SerialName("id")
    val id: String,
    @SerialName("date")
    val date: LocalDate,
    @SerialName("post_date")
    val postDate: String = "",
    @SerialName("enter_date")
    val enterDate: String = "",
    @SerialName("num")
    val num: String = "",
    @SerialName("description")
    val description: String = "",
    @SerialName("sort_key")
    val sortKey: String = "",
    @SerialName("splits")
    val splits: List<TransactionSplit> = emptyList(),
) {
    val total: BigDecimal
        get() = splits.filter { it.valueNum > 0 }.sumOf { it.amount.abs() }

    fun fromSplits(): List<TransactionSplit> {
        return splits.filter { it.valueNum < 0 }
    }

    fun toSplits(): List<TransactionSplit> {
        return splits.filter { it.valueNum > 0 }
    }

    val allSplits: List<TransactionSplit>
        get() = splits
}
