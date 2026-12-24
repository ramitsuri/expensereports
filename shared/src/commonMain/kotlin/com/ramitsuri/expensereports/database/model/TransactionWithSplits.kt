package com.ramitsuri.expensereports.database.model

import androidx.room.Embedded
import androidx.room.Relation
import com.ramitsuri.expensereports.model.Transaction
import com.ramitsuri.expensereports.model.TransactionSplit

internal data class TransactionWithSplits(
    @Embedded val transaction: DbTransaction,
    @Relation(
        parentColumn = "id",
        entityColumn = "tx_id",
    )
    val splits: List<DbTransactionSplit>,
) {
    fun toDomain(): Transaction =
        Transaction(
            id = transaction.id,
            date = transaction.date,
            postDate = transaction.postDate,
            enterDate = transaction.enterDate,
            num = transaction.num,
            description = transaction.description,
            sortKey = transaction.sortKey,
            splits = splits.map { it.toDomain() },
        )
}

internal fun DbTransactionSplit.toDomain(): TransactionSplit =
    TransactionSplit(
        guid = guid,
        txGuid = txId,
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

internal fun Transaction.toDbEntity(): DbTransaction =
    DbTransaction(
        id = id,
        date = date,
        postDate = postDate,
        enterDate = enterDate,
        num = num,
        description = description,
        sortKey = sortKey.ifEmpty { (postDate + enterDate + id).filter { it.isLetterOrDigit() } },
    )

internal fun TransactionSplit.toDbEntity(txId: String): DbTransactionSplit =
    DbTransactionSplit(
        guid = guid,
        txId = txId,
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
