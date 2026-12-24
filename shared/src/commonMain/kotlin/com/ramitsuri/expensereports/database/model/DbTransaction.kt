package com.ramitsuri.expensereports.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.datetime.LocalDate

@Entity(tableName = "db_transaction")
internal data class DbTransaction(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "date")
    val date: LocalDate,

    @ColumnInfo(name = "post_date")
    val postDate: String,

    @ColumnInfo(name = "enter_date")
    val enterDate: String,

    @ColumnInfo(name = "num")
    val num: String,

    @ColumnInfo(name = "description")
    val description: String,

    @ColumnInfo(name = "sort_key")
    val sortKey: String,
)
