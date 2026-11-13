package mega.privacy.android.data.repository

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.gateway.preferences.AccountPreferencesGateway
import mega.privacy.android.data.mapper.SortOrderIntMapper
import mega.privacy.android.data.mapper.SortOrderMapper
import mega.privacy.android.data.mapper.SortOrderMapperImpl
import mega.privacy.android.domain.entity.SortOrder
import nz.mega.sdk.MegaApiJava
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException
import java.util.stream.Stream

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class DefaultSortOrderRepositoryTest {
    private lateinit var underTest: DefaultSortOrderRepository

    private val megaLocalStorageGateway = mock<MegaLocalStorageGateway>()
    private val accountPreferencesGateway = mock<AccountPreferencesGateway>()
    private val sortOrderMapper = mock<SortOrderMapper>()
    private val sortOrderIntMapper = mock<SortOrderIntMapper>()

    @BeforeAll
    fun setUp() {
        initUnderTest()
    }

    private fun initUnderTest() {
        underTest = DefaultSortOrderRepository(
            ioDispatcher = UnconfinedTestDispatcher(),
            megaLocalStorageGateway = megaLocalStorageGateway,
            accountPreferencesGateway = accountPreferencesGateway,
            sortOrderMapper = sortOrderMapper,
            sortOrderIntMapper = sortOrderIntMapper,
        )
    }

    @BeforeEach
    fun resetMocks() = reset(
        megaLocalStorageGateway,
        accountPreferencesGateway,
        sortOrderMapper,
        sortOrderIntMapper,
    )

    @Test
    fun `test that getCameraSortOrder returns the account preferences value when it is stored`() =
        runTest {
            val order = MegaApiJava.ORDER_MODIFICATION_ASC
            whenever(accountPreferencesGateway.getCameraSortOrder()).thenReturn(order)
            whenever(sortOrderMapper(order)).thenReturn(SortOrder.ORDER_MODIFICATION_ASC)

            assertThat(underTest.getCameraSortOrder()).isEqualTo(SortOrder.ORDER_MODIFICATION_ASC)
            verify(megaLocalStorageGateway, never()).getCameraSortOrder()
            verify(accountPreferencesGateway, never()).setCameraSortOrder(any())
        }

    @Test
    fun `test that getCameraSortOrder returns and saves the legacy value when account preferences has none`() =
        runTest {
            val legacy = MegaApiJava.ORDER_MODIFICATION_ASC
            whenever(accountPreferencesGateway.getCameraSortOrder()).thenReturn(null)
            whenever(megaLocalStorageGateway.getCameraSortOrder()).thenReturn(legacy)
            whenever(sortOrderMapper(legacy)).thenReturn(SortOrder.ORDER_MODIFICATION_ASC)

            assertThat(underTest.getCameraSortOrder()).isEqualTo(SortOrder.ORDER_MODIFICATION_ASC)
            verify(accountPreferencesGateway).setCameraSortOrder(legacy)
        }

    @Test
    fun `test that getCameraSortOrder returns the legacy value when saving it fails`() = runTest {
        val legacy = MegaApiJava.ORDER_MODIFICATION_ASC
        whenever(accountPreferencesGateway.getCameraSortOrder()).thenReturn(null)
        whenever(megaLocalStorageGateway.getCameraSortOrder()).thenReturn(legacy)
        whenever(accountPreferencesGateway.setCameraSortOrder(legacy))
            .thenAnswer { throw IOException() }
        whenever(sortOrderMapper(legacy)).thenReturn(SortOrder.ORDER_MODIFICATION_ASC)

        assertThat(underTest.getCameraSortOrder()).isEqualTo(SortOrder.ORDER_MODIFICATION_ASC)
    }

    @Test
    fun `test that getCloudSortOrder returns the account preferences value when it is stored`() =
        runTest {
            val order = MegaApiJava.ORDER_DEFAULT_DESC
            whenever(accountPreferencesGateway.getCloudSortOrder()).thenReturn(order)
            whenever(sortOrderMapper(order)).thenReturn(SortOrder.ORDER_DEFAULT_DESC)

            assertThat(underTest.getCloudSortOrder()).isEqualTo(SortOrder.ORDER_DEFAULT_DESC)
            verify(megaLocalStorageGateway, never()).getCloudSortOrder()
            verify(accountPreferencesGateway, never()).setCloudSortOrder(any())
        }

    @Test
    fun `test that getCloudSortOrder returns and saves the legacy value when account preferences has none`() =
        runTest {
            val legacy = MegaApiJava.ORDER_DEFAULT_DESC
            whenever(accountPreferencesGateway.getCloudSortOrder()).thenReturn(null)
            whenever(megaLocalStorageGateway.getCloudSortOrder()).thenReturn(legacy)
            whenever(sortOrderMapper(legacy)).thenReturn(SortOrder.ORDER_DEFAULT_DESC)

            assertThat(underTest.getCloudSortOrder()).isEqualTo(SortOrder.ORDER_DEFAULT_DESC)
            verify(accountPreferencesGateway).setCloudSortOrder(legacy)
        }

    @Test
    fun `test that getCloudSortOrder returns the legacy value when saving it fails`() = runTest {
        val legacy = MegaApiJava.ORDER_DEFAULT_DESC
        whenever(accountPreferencesGateway.getCloudSortOrder()).thenReturn(null)
        whenever(megaLocalStorageGateway.getCloudSortOrder()).thenReturn(legacy)
        whenever(accountPreferencesGateway.setCloudSortOrder(legacy))
            .thenAnswer { throw IOException() }
        whenever(sortOrderMapper(legacy)).thenReturn(SortOrder.ORDER_DEFAULT_DESC)

        assertThat(underTest.getCloudSortOrder()).isEqualTo(SortOrder.ORDER_DEFAULT_DESC)
    }

    @ParameterizedTest(name = "cloud order {0} gives links order {1}")
    @MethodSource("linksSortOrderCases")
    fun `test that getLinksSortOrder derives the order from the cloud sort order`(
        cloudOrder: SortOrder,
        expected: SortOrder,
    ) = runTest {
        val repository = repositoryWithStoredCloudSortOrder(cloudOrder)

        assertThat(repository.getLinksSortOrder()).isEqualTo(expected)
    }

    private fun linksSortOrderCases() = Stream.of(
        Arguments.of(SortOrder.ORDER_CREATION_ASC, SortOrder.ORDER_LINK_CREATION_ASC),
        Arguments.of(SortOrder.ORDER_CREATION_DESC, SortOrder.ORDER_LINK_CREATION_DESC),
        Arguments.of(SortOrder.ORDER_SIZE_ASC, SortOrder.ORDER_SIZE_ASC),
        Arguments.of(SortOrder.ORDER_LABEL_ASC, SortOrder.ORDER_LABEL_ASC),
    )

    @Test
    fun `test that getLinksSortOrder migrates the legacy cloud sort order when account preferences has none`() =
        runTest {
            val legacy = MegaApiJava.ORDER_CREATION_ASC
            whenever(accountPreferencesGateway.getCloudSortOrder()).thenReturn(null)
            whenever(megaLocalStorageGateway.getCloudSortOrder()).thenReturn(legacy)

            underTest.getLinksSortOrder()

            verify(accountPreferencesGateway).setCloudSortOrder(legacy)
            verify(sortOrderMapper).invoke(MegaApiJava.ORDER_LINK_CREATION_ASC)
        }

    @Test
    fun `test that getOthersSortOrder returns the account preferences value when it is stored`() =
        runTest {
            val order = MegaApiJava.ORDER_SIZE_DESC
            whenever(accountPreferencesGateway.getOthersSortOrder()).thenReturn(order)
            whenever(sortOrderMapper(order)).thenReturn(SortOrder.ORDER_SIZE_DESC)

            assertThat(underTest.getOthersSortOrder()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
            verify(megaLocalStorageGateway, never()).getOthersSortOrder()
            verify(accountPreferencesGateway, never()).setOthersSortOrder(any())
        }

    @Test
    fun `test that getOthersSortOrder returns and saves the legacy value when account preferences has none`() =
        runTest {
            val legacy = MegaApiJava.ORDER_SIZE_DESC
            whenever(accountPreferencesGateway.getOthersSortOrder()).thenReturn(null)
            whenever(megaLocalStorageGateway.getOthersSortOrder()).thenReturn(legacy)
            whenever(sortOrderMapper(legacy)).thenReturn(SortOrder.ORDER_SIZE_DESC)

            assertThat(underTest.getOthersSortOrder()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
            verify(accountPreferencesGateway).setOthersSortOrder(legacy)
        }

    @Test
    fun `test that getOthersSortOrder returns the legacy value when saving it fails`() = runTest {
        val legacy = MegaApiJava.ORDER_SIZE_DESC
        whenever(accountPreferencesGateway.getOthersSortOrder()).thenReturn(null)
        whenever(megaLocalStorageGateway.getOthersSortOrder()).thenReturn(legacy)
        whenever(accountPreferencesGateway.setOthersSortOrder(legacy))
            .thenAnswer { throw IOException() }
        whenever(sortOrderMapper(legacy)).thenReturn(SortOrder.ORDER_SIZE_DESC)

        assertThat(underTest.getOthersSortOrder()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
    }

    @ParameterizedTest(name = "cloud order {0} gives offline order {1}")
    @MethodSource("offlineSortOrderCases")
    fun `test that getOfflineSortOrder derives the order from the cloud sort order`(
        cloudOrder: SortOrder,
        expected: SortOrder,
    ) = runTest {
        val repository = repositoryWithStoredCloudSortOrder(cloudOrder)

        assertThat(repository.getOfflineSortOrder()).isEqualTo(expected)
    }

    private fun offlineSortOrderCases() = Stream.of(
        Arguments.of(SortOrder.ORDER_DEFAULT_DESC, SortOrder.ORDER_DEFAULT_DESC),
        Arguments.of(SortOrder.ORDER_SIZE_ASC, SortOrder.ORDER_SIZE_ASC),
        Arguments.of(SortOrder.ORDER_MODIFICATION_DESC, SortOrder.ORDER_MODIFICATION_DESC),
        Arguments.of(SortOrder.ORDER_LABEL_ASC, SortOrder.ORDER_DEFAULT_ASC),
        Arguments.of(SortOrder.ORDER_FAV_ASC, SortOrder.ORDER_DEFAULT_ASC),
        Arguments.of(SortOrder.ORDER_CREATION_ASC, SortOrder.ORDER_DEFAULT_ASC),
    )

    @Test
    fun `test that setOfflineSortOrder saves the order as the cloud sort order in account preferences`() =
        runTest {
            val order = SortOrder.ORDER_CREATION_DESC
            val expected = MegaApiJava.ORDER_CREATION_DESC
            whenever(sortOrderIntMapper.invoke(order)).thenReturn(expected)
            underTest.setOfflineSortOrder(order)
            verify(accountPreferencesGateway).setCloudSortOrder(expected)
        }

    @Test
    fun `test that set offline sort order invokes sort order int mapper`() = runTest {
        val order = SortOrder.ORDER_CREATION_DESC
        val expected = MegaApiJava.ORDER_CREATION_DESC
        whenever(sortOrderIntMapper.invoke(order)).thenReturn(expected)
        underTest.setOfflineSortOrder(order)
        verify(sortOrderIntMapper).invoke(order)
    }

    @Test
    fun `test that setCameraSortOrder saves the value in account preferences`() = runTest {
        val order = SortOrder.ORDER_MODIFICATION_ASC
        val expected = MegaApiJava.ORDER_MODIFICATION_ASC
        whenever(sortOrderIntMapper.invoke(order)).thenReturn(expected)
        underTest.setCameraSortOrder(order)
        verify(accountPreferencesGateway).setCameraSortOrder(expected)
    }

    @Test
    fun `test that set camera sort order invokes sort order int mapper`() = runTest {
        val order = SortOrder.ORDER_MODIFICATION_ASC
        val expected = MegaApiJava.ORDER_MODIFICATION_ASC
        whenever(sortOrderIntMapper.invoke(order)).thenReturn(expected)
        underTest.setCameraSortOrder(order)
        verify(sortOrderIntMapper).invoke(order)
    }

    @Test
    fun `test that setCloudSortOrder saves the order to account preferences`() = runTest {
        val order = SortOrder.ORDER_MODIFICATION_DESC
        val expected = MegaApiJava.ORDER_MODIFICATION_DESC
        whenever(sortOrderIntMapper.invoke(order)).thenReturn(expected)
        underTest.setCloudSortOrder(order)
        verify(accountPreferencesGateway).setCloudSortOrder(expected)
    }

    @Test
    fun `test that set cloud sort order invokes sort order int mapper`() = runTest {
        val order = SortOrder.ORDER_MODIFICATION_DESC
        val expected = MegaApiJava.ORDER_MODIFICATION_DESC
        whenever(sortOrderIntMapper.invoke(order)).thenReturn(expected)
        underTest.setCloudSortOrder(order)
        verify(sortOrderIntMapper).invoke(order)
    }

    @Test
    fun `test that setOthersSortOrder saves the order to account preferences`() = runTest {
        val order = SortOrder.ORDER_DEFAULT_ASC
        val expected = MegaApiJava.ORDER_DEFAULT_ASC
        whenever(sortOrderIntMapper.invoke(order)).thenReturn(expected)
        underTest.setOthersSortOrder(order)
        verify(accountPreferencesGateway).setOthersSortOrder(expected)
    }

    @Test
    fun `test that set others sort order invokes sort order int mapper`() = runTest {
        val order = SortOrder.ORDER_DEFAULT_ASC
        val expected = MegaApiJava.ORDER_DEFAULT_ASC
        whenever(sortOrderIntMapper.invoke(order)).thenReturn(expected)
        underTest.setOthersSortOrder(order)
        verify(sortOrderIntMapper).invoke(order)
    }

    @Test
    fun `test that monitorCloudSortOrder is emit as expected`() = runTest {
        val order = SortOrder.ORDER_DEFAULT_ASC
        val expected = MegaApiJava.ORDER_DEFAULT_ASC
        whenever(accountPreferencesGateway.getCloudSortOrder()).thenReturn(expected)
        whenever(sortOrderMapper(expected)).thenReturn(order)

        initUnderTest()

        val flow = underTest.monitorCloudSortOrder()

        flow.test {
            val result = awaitItem()

            assertThat(result).isEqualTo(order)
            cancelAndIgnoreRemainingEvents()

            verify(sortOrderMapper).invoke(expected)
            verify(accountPreferencesGateway).getCloudSortOrder()
        }
    }

    @Test
    fun `test that monitorOthersSortOrder is emit as expected`() = runTest {
        val order = SortOrder.ORDER_SIZE_DESC
        val expected = MegaApiJava.ORDER_SIZE_DESC
        whenever(megaLocalStorageGateway.getOthersSortOrder()).thenReturn(expected)
        whenever(sortOrderMapper(expected)).thenReturn(order)

        initUnderTest()

        val flow = underTest.monitorOthersSortOrder()

        flow.test {
            val result = awaitItem()

            assertThat(result).isEqualTo(order)
            cancelAndIgnoreRemainingEvents()

            verify(sortOrderMapper).invoke(expected)
            verify(megaLocalStorageGateway).getOthersSortOrder()
        }
    }

    @Test
    fun `test that monitorOthersSortOrder emits the new value when the others sort order is set`() =
        runTest {
            val initial = MegaApiJava.ORDER_DEFAULT_ASC
            whenever(megaLocalStorageGateway.getOthersSortOrder()).thenReturn(initial)
            whenever(sortOrderMapper(initial)).thenReturn(SortOrder.ORDER_DEFAULT_ASC)
            whenever(sortOrderIntMapper(SortOrder.ORDER_SIZE_DESC))
                .thenReturn(MegaApiJava.ORDER_SIZE_DESC)

            initUnderTest()

            underTest.monitorOthersSortOrder().test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)

                underTest.setOthersSortOrder(SortOrder.ORDER_SIZE_DESC)

                assertThat(expectMostRecentItem()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that monitorCloudSortOrder emits the new value when the offline sort order is set`() =
        runTest {
            val initial = MegaApiJava.ORDER_DEFAULT_ASC
            whenever(accountPreferencesGateway.getCloudSortOrder()).thenReturn(initial)
            whenever(sortOrderMapper(initial)).thenReturn(SortOrder.ORDER_DEFAULT_ASC)
            whenever(sortOrderIntMapper(SortOrder.ORDER_SIZE_DESC))
                .thenReturn(MegaApiJava.ORDER_SIZE_DESC)

            initUnderTest()

            underTest.monitorCloudSortOrder().test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)

                underTest.setOfflineSortOrder(SortOrder.ORDER_SIZE_DESC)

                assertThat(expectMostRecentItem()).isEqualTo(SortOrder.ORDER_SIZE_DESC)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that monitorLinksSortOrder emits the links sort order derived from the cloud sort order`() =
        runTest {
            val repository = repositoryWithStoredCloudSortOrder(SortOrder.ORDER_CREATION_ASC)

            repository.monitorLinksSortOrder().test {
                assertThat(awaitItem()).isEqualTo(SortOrder.ORDER_LINK_CREATION_ASC)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @ParameterizedTest(name = "order {0}")
    @EnumSource(
        value = SortOrder::class,
        names = [
            "ORDER_LINK_CREATION_ASC",
            "ORDER_LINK_CREATION_DESC",
            "ORDER_SHARE_CREATION_ASC",
            "ORDER_SHARE_CREATION_DESC",
        ],
    )
    fun `test that getOthersSortOrder returns the stored order when setOthersSortOrder stores a link or share creation order`(
        order: SortOrder,
    ) = runTest {
        var storedOrder: Int? = null
        val gateway = mock<AccountPreferencesGateway> {
            onBlocking { setOthersSortOrder(any()) } doAnswer {
                storedOrder = it.getArgument(0)
            }
            onBlocking { getOthersSortOrder() } doAnswer { storedOrder }
        }
        val repository = DefaultSortOrderRepository(
            ioDispatcher = UnconfinedTestDispatcher(),
            megaLocalStorageGateway = megaLocalStorageGateway,
            accountPreferencesGateway = gateway,
            sortOrderMapper = SortOrderMapperImpl(),
            sortOrderIntMapper = SortOrderIntMapper(),
        )

        repository.setOthersSortOrder(order)

        assertThat(repository.getOthersSortOrder()).isEqualTo(order)
    }

    private fun repositoryWithStoredCloudSortOrder(
        cloudOrder: SortOrder,
    ): DefaultSortOrderRepository {
        val sortOrderIntMapper = SortOrderIntMapper()
        val gateway = mock<AccountPreferencesGateway> {
            onBlocking { getCloudSortOrder() } doReturn sortOrderIntMapper(cloudOrder)
        }
        return DefaultSortOrderRepository(
            ioDispatcher = UnconfinedTestDispatcher(),
            megaLocalStorageGateway = megaLocalStorageGateway,
            accountPreferencesGateway = gateway,
            sortOrderMapper = SortOrderMapperImpl(),
            sortOrderIntMapper = sortOrderIntMapper,
        )
    }
}
