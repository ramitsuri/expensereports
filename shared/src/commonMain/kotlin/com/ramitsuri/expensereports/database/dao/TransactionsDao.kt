package com.ramitsuri.expensereports.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.ramitsuri.expensereports.database.model.DbTransaction
import com.ramitsuri.expensereports.database.model.DbTransactionSplit
import com.ramitsuri.expensereports.database.model.TransactionWithSplits
import com.ramitsuri.expensereports.database.model.toDbEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import com.ramitsuri.expensereports.model.Transaction as DomainTransaction

@Dao
internal interface TransactionsDao {
    @Transaction
    @Query("SELECT * FROM db_transaction WHERE date BETWEEN :start AND :end ORDER BY sort_key DESC")
    fun getWithSplits(
        start: LocalDate,
        end: LocalDate,
    ): Flow<List<TransactionWithSplits>>

    @Transaction
    @Query(
        "SELECT * FROM db_transaction WHERE description LIKE '%' || :description || '%' " +
            "AND date BETWEEN :start AND :end ORDER BY sort_key DESC",
    )
    fun getWithSplits(
        description: String,
        start: LocalDate,
        end: LocalDate,
    ): Flow<List<TransactionWithSplits>>

    @Transaction
    @Query("SELECT * FROM db_transaction ORDER BY sort_key DESC")
    fun getAllWithSplits(): Flow<List<TransactionWithSplits>>

    @Transaction
    @Query(
        "SELECT DISTINCT t.* FROM db_transaction t " +
            "INNER JOIN db_split s ON t.id = s.tx_id " +
            "WHERE s.account_guid = :accountGuid " +
            "ORDER BY t.sort_key ASC",
    )
    fun getForAccountWithSplits(accountGuid: String): Flow<List<TransactionWithSplits>>

    fun get(
        start: LocalDate,
        end: LocalDate,
    ): Flow<List<DomainTransaction>> = getWithSplits(start, end).map { list -> list.map { it.toDomain() } }

    fun get(
        description: String,
        start: LocalDate,
        end: LocalDate,
    ): Flow<List<DomainTransaction>> = getWithSplits(description, start, end).map { list -> list.map { it.toDomain() } }

    fun getAll(): Flow<List<DomainTransaction>> = getAllWithSplits().map { list -> list.map { it.toDomain() } }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<DbTransaction>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<DbTransactionSplit>)

    @Query("DELETE FROM db_transaction WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>): Int

    @Query("DELETE FROM db_transaction")
    suspend fun deleteAll(): Int

    @Transaction
    suspend fun insert(transactions: List<DomainTransaction>) {
        if (transactions.isEmpty()) return
        val dbTransactions = transactions.map { it.toDbEntity() }
        val dbSplits = transactions.flatMap { tx -> tx.splits.map { split -> split.toDbEntity(tx.id) } }
        insertTransactions(dbTransactions)
        if (dbSplits.isNotEmpty()) {
            insertSplits(dbSplits)
        }
    }

    @Transaction
    suspend fun applySync(
        fullSyncRequired: Boolean,
        upserted: List<DomainTransaction>,
        deletedGuids: List<String>,
    ) {
        if (fullSyncRequired) {
            deleteAll()
        } else {
            deletedGuids.chunked(500).forEach { deleteByIds(it) }
            upserted.map { it.id }.chunked(500).forEach { deleteByIds(it) }
        }
        if (upserted.isNotEmpty()) {
            insert(upserted)
        }
    }
}
