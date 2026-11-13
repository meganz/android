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
        sortOrderMapper(megaLocalStorageGateway.getCloudSortOrder()).also {
            sortOrderFlow.emit(it)
        }
    }

    override suspend fun getLinksSortOrder(): SortOrder? =
        withContext(ioDispatcher) {
            sortOrderMapper(megaLocalStorageGateway.getLinksSortOrder())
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

    override suspend fun getOfflineSortOrder(): SortOrder? = withContext(ioDispatcher) {
        sortOrderMapper(megaLocalStorageGateway.getOfflineSortOrder())
    }

    override suspend fun setOfflineSortOrder(order: SortOrder) = withContext(ioDispatcher) {
        megaLocalStorageGateway.setOfflineSortOrder(sortOrderIntMapper(order))
        sortOrderFlow.emit(order)
    }

    override suspend fun setCameraSortOrder(order: SortOrder) = withContext(ioDispatcher) {
        accountPreferencesGateway.setCameraSortOrder(sortOrderIntMapper(order))
    }

    override suspend fun setCloudSortOrder(order: SortOrder) = withContext(ioDispatcher) {
        megaLocalStorageGateway.setCloudSortOrder(sortOrderIntMapper(order))
        sortOrderFlow.emit(order)
    }

    override suspend fun setOthersSortOrder(order: SortOrder) = withContext(ioDispatcher) {
        accountPreferencesGateway.setOthersSortOrder(sortOrderIntMapper(order))
        othersSortOrderFlow.emit(order)
    }
}
