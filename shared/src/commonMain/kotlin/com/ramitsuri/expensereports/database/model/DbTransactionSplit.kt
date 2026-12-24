package com.ramitsuri.expensereports.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "db_split",
    foreignKeys = [
        ForeignKey(
            entity = DbTransaction::class,
            parentColumns = ["id"],
            childColumns = ["tx_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("tx_id"),
        Index("account_guid"),
    ],
)
internal data class DbTransactionSplit(
    @PrimaryKey
    @ColumnInfo(name = "guid")
    val guid: String,

    @ColumnInfo(name = "tx_id")
    val txId: String,

    @ColumnInfo(name = "account_guid")
    val accountGuid: String,

    @ColumnInfo(name = "account_name")
    val accountName: String,

    @ColumnInfo(name = "account_full_path")
    val accountFullPath: String,

    @ColumnInfo(name = "memo")
    val memo: String,

    @ColumnInfo(name = "action")
    val action: String,

    @ColumnInfo(name = "reconcile_state")
    val reconcileState: String,

    @ColumnInfo(name = "value_num")
    val valueNum: Long,

    @ColumnInfo(name = "value_denom")
    val valueDenom: Long,

    @ColumnInfo(name = "quantity_num")
    val quantityNum: Long,

    @ColumnInfo(name = "quantity_denom")
    val quantityDenom: Long,
)
