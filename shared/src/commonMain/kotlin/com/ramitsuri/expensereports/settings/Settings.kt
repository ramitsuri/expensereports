package com.ramitsuri.expensereports.settings

import com.ramitsuri.expensereports.model.ClientConfig
import com.ramitsuri.expensereports.model.RunInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlin.time.Instant

class Settings internal constructor(
    private val keyValueStore: KeyValueStore,
    private val json: Json,
) {
    suspend fun getLastTxFetchTime(): Instant {
        return keyValueStore
            .getString(Key.LAST_TX_FETCH_TIME, null)
            .let {
                if (it == null) {
                    distantPast
                } else {
                    Instant.parse(it)
                }
            }
    }

    suspend fun setLastTxFetchTime(time: Instant) {
        keyValueStore.putString(Key.LAST_TX_FETCH_TIME, time.toString())
    }

    suspend fun setLastReportsFetchTime(time: Instant) {
        keyValueStore.putString(Key.LAST_REPORTS_FETCH_TIME, time.toString())
    }

    suspend fun getLastReportsFetchTime(): Instant {
        return keyValueStore
            .getString(Key.LAST_REPORTS_FETCH_TIME, null)
            .let {
                if (it == null) {
                    distantPast
                } else {
                    Instant.parse(it)
                }
            }
    }

    suspend fun getLastCurrentBalancesFetchTime(): Instant {
        return keyValueStore
            .getString(Key.LAST_CURRENT_BALANCES_FETCH_TIME, null)
            .let {
                if (it == null) {
                    distantPast
                } else {
                    Instant.parse(it)
                }
            }
    }

    suspend fun setLastCurrentBalancesFetchTime(time: Instant) {
        keyValueStore.putString(Key.LAST_CURRENT_BALANCES_FETCH_TIME, time.toString())
    }

    suspend fun getLastFullFetchTime(): Instant {
        return getLastFullFetchTimeFlow().first() ?: distantPast
    }

    fun getLastFullFetchTimeFlow(): Flow<Instant?> {
        return keyValueStore
            .getStringFlow(Key.LAST_FULL_FETCH_TIME, null)
            .map {
                if (it == null) {
                    null
                } else {
                    Instant.parse(it)
                }
            }
    }

    suspend fun setLastFullFetchTime(time: Instant) {
        keyValueStore.putString(Key.LAST_FULL_FETCH_TIME, time.toString())
    }

    suspend fun getLastFetchTime(): Instant {
        return getLastFetchTimeFlow().first() ?: distantPast
    }

    fun getLastFetchTimeFlow(): Flow<Instant?> {
        return keyValueStore
            .getStringFlow(Key.LAST_FETCH_TIME, null)
            .map {
                if (it == null) {
                    null
                } else {
                    Instant.parse(it)
                }
            }
    }

    suspend fun setLastFetchTime(time: Instant) {
        keyValueStore.putString(Key.LAST_FETCH_TIME, time.toString())
    }

    suspend fun getBaseUrl(): String {
        return getBaseUrlFlow().first()
    }

    fun getBaseUrlFlow(): Flow<String> {
        return keyValueStore
            .getStringFlow(Key.BASE_URL, "")
            .map { it ?: "" }
    }

    suspend fun setBaseUrl(baseUrl: String) {
        keyValueStore.putString(Key.BASE_URL, baseUrl)
    }

    suspend fun getLastMonthEndIncomeExpensesNotification(): Instant? {
        return keyValueStore
            .getString(Key.LAST_MONTH_END_INCOME_EXPENSES_NOTIFICATION, null)
            .let {
                if (it == null) {
                    null
                } else {
                    Instant.parse(it)
                }
            }
    }

    suspend fun setLastMonthEndIncomeExpensesNotification(time: Instant) {
        keyValueStore
            .putString(Key.LAST_MONTH_END_INCOME_EXPENSES_NOTIFICATION, time.toString())
    }

    suspend fun setRunInfo(runInfo: RunInfo) {
        keyValueStore
            .putString(Key.RUN_INFO, json.encodeToString(RunInfo.serializer(), runInfo))
    }

    fun getRunInfoFlow(): Flow<RunInfo?> {
        return keyValueStore
            .getStringFlow(Key.RUN_INFO, null)
            .map {
                if (it == null) {
                    null
                } else {
                    json.decodeFromString(RunInfo.serializer(), it)
                }
            }
    }

    fun getIsPrivacyMaskedFlow(): Flow<Boolean> {
        return keyValueStore.getBooleanFlow(Key.IS_PRIVACY_MASKED, defaultValue = true)
    }

    suspend fun setIsPrivacyMasked(masked: Boolean) {
        keyValueStore.putBoolean(Key.IS_PRIVACY_MASKED, masked)
    }

    suspend fun setClientConfig(clientConfig: ClientConfig) {
        keyValueStore.putString(Key.CLIENT_CONFIG, json.encodeToString(ClientConfig.serializer(), clientConfig))
    }

    suspend fun getClientConfig(): ClientConfig {
        return getClientConfigFlow().first()
    }

    fun getClientConfigFlow(): Flow<ClientConfig> {
        return keyValueStore
            .getStringFlow(Key.CLIENT_CONFIG, null)
            .map {
                if (it == null) {
                    ClientConfig()
                } else {
                    try {
                        json.decodeFromString(ClientConfig.serializer(), it)
                    } catch (e: Exception) {
                        ClientConfig()
                    }
                }
            }
    }

    suspend fun getTxSyncEpoch(): String? {
        return keyValueStore.getString(Key.TX_SYNC_EPOCH, null)
    }

    suspend fun setTxSyncEpoch(epoch: String?) {
        keyValueStore.putString(Key.TX_SYNC_EPOCH, epoch)
    }

    fun getTxSyncEpochFlow(): Flow<String?> {
        return keyValueStore.getStringFlow(Key.TX_SYNC_EPOCH, null)
    }

    suspend fun getLastTxSeq(): Long? {
        return keyValueStore.getString(Key.LAST_TX_SEQ, null)?.toLongOrNull()
    }

    suspend fun setLastTxSeq(seq: Long?) {
        keyValueStore.putString(Key.LAST_TX_SEQ, seq?.toString())
    }

    fun getLastTxSeqFlow(): Flow<Long?> {
        return keyValueStore.getStringFlow(Key.LAST_TX_SEQ, null).map { it?.toLongOrNull() }
    }

    suspend fun getLastSelectedAccountGuid(): String? {
        return keyValueStore.getString(Key.LAST_SELECTED_ACCOUNT_GUID, null)
    }

    suspend fun setLastSelectedAccountGuid(guid: String?) {
        keyValueStore.putString(Key.LAST_SELECTED_ACCOUNT_GUID, guid)
    }

    fun getLastSelectedAccountGuidFlow(): Flow<String?> {
        return keyValueStore.getStringFlow(Key.LAST_SELECTED_ACCOUNT_GUID, null)
    }

    private val distantPast = Instant.parse("2000-01-01T12:00:00Z")
}
