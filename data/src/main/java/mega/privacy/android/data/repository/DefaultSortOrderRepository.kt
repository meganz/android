package mega.privacy.android.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.gateway.preferences.AccountPreferencesGateway
import mega.privacy.android.data.mapper.SortOrderIntMapper
import mega.privacy.android.data.mapper.SortOrderMapper
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.SortOrderRepository
import nz.mega.sdk.MegaApiJava.ORDER_CREATION_ASC
import nz.mega.sdk.MegaApiJava.ORDER_CREATION_DESC
import nz.mega.sdk.MegaApiJava.ORDER_DEFAULT_ASC
import nz.mega.sdk.MegaApiJava.ORDER_DEFAULT_DESC
import nz.mega.sdk.MegaApiJava.ORDER_LINK_CREATION_ASC
import nz.mega.sdk.MegaApiJava.ORDER_LINK_CREATION_DESC
import nz.mega.sdk.MegaApiJava.ORDER_MODIFICATION_ASC
import nz.mega.sdk.MegaApiJava.ORDER_MODIFICATION_DESC
import nz.mega.sdk.MegaApiJava.ORDER_SIZE_ASC
import nz.mega.sdk.MegaApiJava.ORDER_SIZE_DESC
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Default implementation of [SortOrderRepository]
 *
 * @property ioDispatcher
 * @property megaLocalStorageGateway
 * @property accountPreferencesGateway
 * @property sortOrderMapper
 * @property sortOrderIntMapper
 */
@Singleton
internal class DefaultSortOrderRepository @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val megaLocalStorageGateway: MegaLocalStorageGateway,
    private val accountPreferencesGateway: AccountPreferencesGateway,
    private val sortOrderMapper: SortOrderMapper,
    private val sortOrderIntMapper: SortOrderIntMapper,
) : SortOrderRepository {
    private val sortOrderFlow = MutableStateFlow<SortOrder?>(null)
    private val othersSortOrderFlow = MutableStateFlow<SortOrder?>(null)

    override suspend fun getCameraSortOrder(): SortOrder? = withContext(ioDispatcher) {
        val order = accountPreferencesGateway.getCameraSortOrder()
            ?: megaLocalStorageGateway.getCameraSortOrder().also { legacy ->
                runCatching { accountPreferencesGateway.setCameraSortOrder(legacy) }
                    .onFailure { Timber.w(it, "Failed to migrate camera sort order to DataStore") }
            }
        sortOrderMapper(order)
    }

    override fun monitorCloudSortOrder(): Flow<SortOrder?> =
        sortOrderFlow
            .asStateFlow()
            .onStart {
                if (sortOrderFlow.value == null) {
                    emit(getCloudSortOrder())
                }
            }
            .flowOn(ioDispatcher)

    override fun monitorOthersSortOrder(): Flow<SortOrder?> =
        othersSortOrderFlow
            .asStateFlow()
            .onStart {
                if (othersSortOrderFlow.value == null) {
                    emit(getOthersSortOrder())
                }
            }
            .flowOn(ioDispatcher)

    // Links sort order has no independent storage or setter: it is derived from the cloud sort order
    // (and persisted via setCloudSortOrder), so it changes exactly when the cloud sort order changes.
    override fun monitorLinksSortOrder(): Flow<SortOrder?> =
        monitorCloudSortOrder().map { getLinksSortOrder() }

    override suspend fun getCloudSortOrder(): SortOrder? = withContext(ioDispatcher) {
        sortOrderMapper(getCloudSortOrderValue()).also {
            sortOrderFlow.emit(it)
        }
    }

    override suspend fun getLinksSortOrder(): SortOrder? =
        withContext(ioDispatcher) {
            val order = when (val cloudOrder = getCloudSortOrderValue()) {
                ORDER_CREATION_ASC -> ORDER_LINK_CREATION_ASC
                ORDER_CREATION_DESC -> ORDER_LINK_CREATION_DESC
                else -> cloudOrder
            }
            sortOrderMapper(order)
        }

    override suspend fun getOthersSortOrder(): SortOrder? = withContext(ioDispatcher) {
        val order = accountPreferencesGateway.getOthersSortOrder()
            ?: megaLocalStorageGateway.getOthersSortOrder().also { legacy ->
                runCatching { accountPreferencesGateway.setOthersSortOrder(legacy) }
                    .onFailure { Timber.w(it, "Failed to migrate others sort order to DataStore") }
            }
        sortOrderMapper(order).also {
            othersSortOrderFlow.emit(it)
        }
    }

    /**
     * Offline nodes cannot be sorted by label or favourite, so these cloud orders become
     * ORDER_DEFAULT_ASC.
     */
    override suspend fun getOfflineSortOrder(): SortOrder? = withContext(ioDispatcher) {
        val order = when (val cloudOrder = getCloudSortOrderValue()) {
            ORDER_DEFAULT_ASC,
            ORDER_DEFAULT_DESC,
            ORDER_SIZE_ASC,
            ORDER_SIZE_DESC,
            ORDER_MODIFICATION_ASC,
            ORDER_MODIFICATION_DESC,
                -> cloudOrder

            else -> ORDER_DEFAULT_ASC
        }
        sortOrderMapper(order)
    }

    override suspend fun setOfflineSortOrder(order: SortOrder) = withContext(ioDispatcher) {
        accountPreferencesGateway.setCloudSortOrder(sortOrderIntMapper(order))
        sortOrderFlow.emit(order)
    }

    override suspend fun setCameraSortOrder(order: SortOrder) = withContext(ioDispatcher) {
        accountPreferencesGateway.setCameraSortOrder(sortOrderIntMapper(order))
    }

    override suspend fun setCloudSortOrder(order: SortOrder) = withContext(ioDispatcher) {
        accountPreferencesGateway.setCloudSortOrder(sortOrderIntMapper(order))
        sortOrderFlow.emit(order)
    }

    override suspend fun setOthersSortOrder(order: SortOrder) = withContext(ioDispatcher) {
        accountPreferencesGateway.setOthersSortOrder(sortOrderIntMapper(order))
        othersSortOrderFlow.emit(order)
    }

    private suspend fun getCloudSortOrderValue(): Int =
        accountPreferencesGateway.getCloudSortOrder()
            ?: megaLocalStorageGateway.getCloudSortOrder().also { legacy ->
                runCatching { accountPreferencesGateway.setCloudSortOrder(legacy) }
                    .onFailure { Timber.w(it, "Failed to migrate cloud sort order to DataStore") }
            }
}
