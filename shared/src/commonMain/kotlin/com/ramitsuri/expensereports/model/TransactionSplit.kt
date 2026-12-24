package com.ramitsuri.expensereports.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
data class TransactionSplit(
    @SerialName("guid")
    val guid: String = "",
    @SerialName("tx_guid")
    val txGuid: String = "",
    @SerialName("account_guid")
    val accountGuid: String = "",
    @SerialName("account_name")
    val accountName: String = "",
    @SerialName("account_full_path")
    val accountFullPath: String = "",
    @SerialName("memo")
    val memo: String = "",
    @SerialName("action")
    val action: String = "",
    @SerialName("reconcile_state")
    val reconcileState: String = "",
    @SerialName("value_num")
    val valueNum: Long = 0L,
    @SerialName("value_denom")
    val valueDenom: Long = 100L,
    @SerialName("quantity_num")
    val quantityNum: Long = 0L,
    @SerialName("quantity_denom")
    val quantityDenom: Long = 100L,
) {
    constructor(accountName: String, amount: BigDecimal) : this(
        accountName = accountName,
        valueNum =
            try {
                amount.movePointRight(2).toLong()
            } catch (e: Exception) {
                0L
            },
        valueDenom = 100L,
        quantityNum =
            try {
                amount.movePointRight(2).toLong()
            } catch (e: Exception) {
                0L
            },
        quantityDenom = 100L,
    )

    val amount: BigDecimal
        get() =
            if (valueDenom != 0L) {
                BigDecimal(valueNum).setScale(2) / BigDecimal(valueDenom)
            } else {
                BigDecimal.ZERO
            }
}
