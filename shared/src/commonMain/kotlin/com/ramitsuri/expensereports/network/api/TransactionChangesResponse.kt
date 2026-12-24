package com.ramitsuri.expensereports.network.api

import com.ramitsuri.expensereports.model.Transaction
import com.ramitsuri.expensereports.model.TransactionSplit
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TransactionChangesResponse(
    val epoch: String,
    val latestSeq: Long,
    val fullSyncRequired: Boolean,
    val upserted: List<Transaction>,
    val deletedGuids: List<String> = emptyList(),
)

@Serializable
internal data class ApiTransactionChangesResponse(
    @SerialName("epoch") val epoch: String,
    @SerialName("latestSeq") val latestSeq: Long,
    @SerialName("fullSyncRequired") val fullSyncRequired: Boolean,
    @SerialName("upserted") val upserted: List<ApiTransaction> = emptyList(),
    @SerialName("deletedGuids") val deletedGuids: List<String> = emptyList(),
) {
    fun toDomain(): TransactionChangesResponse =
        TransactionChangesResponse(
            epoch = epoch,
            latestSeq = latestSeq,
            fullSyncRequired = fullSyncRequired,
            upserted = upserted.map { it.toDomain() },
            deletedGuids = deletedGuids,
        )
}

@Serializable
internal data class ApiTransaction(
    @SerialName("guid") val guid: String,
    @SerialName("postDate") val postDate: String = "",
    @SerialName("enterDate") val enterDate: String = "",
    @SerialName("num") val num: String = "",
    @SerialName("description") val description: String = "",
    @SerialName("splits") val splits: List<ApiTransactionSplit> = emptyList(),
) {
    fun toDomain(): Transaction {
        val parsedDate =
            try {
                LocalDate.parse(postDate.take(10))
            } catch (e: Exception) {
                LocalDate(1970, 1, 1)
            }
        val sortKeyStr = (postDate + enterDate + guid).filter { it.isLetterOrDigit() }
        return Transaction(
            id = guid,
            date = parsedDate,
            postDate = postDate,
            enterDate = enterDate,
            num = num,
            description = description,
            sortKey = sortKeyStr,
            splits = splits.map { it.toDomain() },
        )
    }
}

@Serializable
internal data class ApiTransactionSplit(
    @SerialName("guid") val guid: String = "",
    @SerialName("txGuid") val txGuid: String = "",
    @SerialName("accountGuid") val accountGuid: String = "",
    @SerialName("accountName") val accountName: String = "",
    @SerialName("accountFullPath") val accountFullPath: String = "",
    @SerialName("memo") val memo: String = "",
    @SerialName("action") val action: String = "",
    @SerialName("reconcileState") val reconcileState: String = "",
    @SerialName("valueNum") val valueNum: Long = 0L,
    @SerialName("valueDenom") val valueDenom: Long = 100L,
    @SerialName("quantityNum") val quantityNum: Long = 0L,
    @SerialName("quantityDenom") val quantityDenom: Long = 100L,
) {
    fun toDomain(): TransactionSplit =
        TransactionSplit(
            guid = guid,
            txGuid = txGuid,
            accountGuid = accountGuid,
            accountName = accountName,
            accountFullPath = accountFullPath,
            memo = memo,
            action = action,
            reconcileState = reconcileState,
            valueNum = valueNum,
            valueDenom = valueDenom,
            quantityNum = quantityNum,
            quantityDenom = quantityDenom,
        )
}
