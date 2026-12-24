package com.ramitsuri.expensereports.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "db_account")
data class Account(
    @SerialName("guid")
    @PrimaryKey
    @ColumnInfo(name = "guid")
    val guid: String,
    @SerialName("name")
    @ColumnInfo(name = "name")
    val name: String,
    @SerialName("accountType")
    @ColumnInfo(name = "account_type")
    val accountType: String,
    @SerialName("commodityGuid")
    @ColumnInfo(name = "commodity_guid")
    val commodityGuid: String = "",
    @SerialName("commodityScu")
    @ColumnInfo(name = "commodity_scu")
    val commodityScu: Long = 100L,
    @SerialName("parentGuid")
    @ColumnInfo(name = "parent_guid")
    val parentGuid: String? = null,
    @SerialName("code")
    @ColumnInfo(name = "code")
    val code: String = "",
    @SerialName("description")
    @ColumnInfo(name = "description")
    val description: String = "",
    @SerialName("placeholder")
    @ColumnInfo(name = "placeholder")
    val placeholder: Boolean = false,
    @SerialName("hidden")
    @ColumnInfo(name = "hidden")
    val hidden: Boolean = false,
    @SerialName("fullPath")
    @ColumnInfo(name = "full_path")
    val fullPath: String = "",
    @SerialName("displayName")
    @ColumnInfo(name = "display_name")
    val displayName: String = "",
    @SerialName("isSelectable")
    @ColumnInfo(name = "is_selectable")
    val isSelectable: Boolean = true,
) {
    val signMultiplier: Long
        get() =
            when (accountType.uppercase()) {
                "CREDIT", "LIABILITY", "PAYABLE", "INCOME", "EQUITY" -> -1L
                else -> 1L
            }
}
