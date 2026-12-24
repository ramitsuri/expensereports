package com.ramitsuri.expensereports.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.ramitsuri.expensereports.model.Account
import kotlinx.coroutines.flow.Flow

@Dao
internal interface AccountsDao {
    @Query("SELECT * FROM db_account ORDER BY full_path ASC")
    fun getAll(): Flow<List<Account>>

    @Query("SELECT * FROM db_account WHERE guid = :guid")
    fun getByGuid(guid: String): Flow<Account?>

    @Query("DELETE FROM db_account")
    suspend fun deleteAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(accounts: List<Account>)

    @Transaction
    suspend fun replaceAll(accounts: List<Account>) {
        deleteAll()
        if (accounts.isNotEmpty()) {
            insert(accounts)
        }
    }
}
