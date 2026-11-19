package mega.privacy.android.app.menu.presentation

import android.R
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.navigation.contract.MainNavigationBarReconciler
import mega.privacy.android.app.menu.navigation.AchievementsItem
import mega.privacy.android.app.menu.navigation.ChatItem
import mega.privacy.android.app.menu.navigation.CurrentPlanItem
import mega.privacy.android.app.menu.navigation.DeviceCentreItem
import mega.privacy.android.app.menu.navigation.MenuItemPlaceholder
import mega.privacy.android.app.menu.navigation.OfflineFilesItem
import mega.privacy.android.app.menu.navigation.RubbishBinItem
import mega.privacy.android.app.menu.navigation.SharedItemsItem
import mega.privacy.android.app.menu.navigation.StorageItem
import mega.privacy.android.app.presentation.mapper.AccountTypeIconMapper
import mega.privacy.android.app.presentation.mapper.GetStringFromStringResMapper
import mega.privacy.android.app.presentation.mapper.file.FileSizeStringMapper
import mega.privacy.android.domain.entity.AccountSubscriptionCycle
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.Subscription
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.account.AccountStorageDetail
import mega.privacy.android.domain.entity.billing.RecommendedSubscriptionOffer
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.entity.user.UserCredentials
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetMyAvatarColorUseCase
import mega.privacy.android.domain.usecase.GetRubbishNodeUseCase
import mega.privacy.android.domain.usecase.GetUserFullNameUseCase
import mega.privacy.android.domain.usecase.MonitorMyAvatarFile
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.account.GetSpecificAccountDetailUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.account.MonitorAchievementsEnabledUseCase
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.domain.usecase.billing.DismissSubscriptionOfferMenuCampaignUseCase
import mega.privacy.android.domain.usecase.billing.MonitorDismissedSubscriptionOfferMenuCampaignsUseCase
import mega.privacy.android.domain.usecase.billing.MonitorSubscriptionOfferUseCase
import mega.privacy.android.domain.usecase.contact.GetCurrentUserEmail
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.login.CheckPasswordReminderUseCase
import mega.privacy.android.domain.usecase.login.GetAccountCredentialsUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.network.MonitorIsAvailableOfflineUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.notifications.MonitorNotSeenUserAlertsCountUseCase
import mega.privacy.android.domain.usecase.preference.MonitorNavigationItemsPreferenceUseCase
import mega.privacy.android.feature.myaccount.presentation.mapper.AccountTypeNameMapper
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.android.shared.account.presentation.mapper.AvatarContentMapper
import mega.privacy.android.shared.account.presentation.model.PhotoAvatarContent
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.NavDrawerItem
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.NavigationUiController
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.destination.ChatListNavKey
import mega.privacy.android.navigation.destination.OfflineNavKey
import mega.privacy.android.navigation.destination.RubbishBinNavKey
import mega.privacy.android.navigation.destination.SharesNavKey
import mega.privacy.android.shared.resources.R as SharedR
import mega.privacy.mobile.analytics.core.event.identifier.NavigationEventIdentifier
import mega.privacy.mobile.home.presentation.home.widget.banner.mapper.SubscriptionOfferBannerMapper
import mega.privacy.mobile.home.presentation.home.widget.banner.model.SubscriptionOfferBannerUiModel
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MenuViewModelTest {

    private lateinit var underTest: MenuViewModel
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val monitorAccountDetailUseCase = mock<MonitorAccountDetailUseCase>()
    private val monitorMyAvatarFile = mock<MonitorMyAvatarFile>()
    private val getMyAvatarColorUseCase = mock<GetMyAvatarColorUseCase>()
    private val getMyAvatarFileUseCase = mock<GetMyAvatarFileUseCase>()
    private val accountTypeNameMapper = mock<AccountTypeNameMapper>()
    private val accountTypeIconMapper = AccountTypeIconMapper()
    private val getStringFromStringResMapper = mock<GetStringFromStringResMapper>()
    private val fileSizeStringMapper = mock<FileSizeStringMapper>()
    private val getUserFullNameUseCase = mock<GetUserFullNameUseCase>()
    private val getCurrentUserEmail = mock<GetCurrentUserEmail>()
    private val monitorUserUpdates = mock<MonitorUserUpdates>()
    private val monitorAchievementsEnabledUseCase = mock<MonitorAchievementsEnabledUseCase>()
    private val checkPasswordReminderUseCase = mock<CheckPasswordReminderUseCase>()
    private val monitorNotSeenUserAlertsCountUseCase = mock<MonitorNotSeenUserAlertsCountUseCase>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()
    private val getRubbishNodeUseCase = mock<GetRubbishNodeUseCase>()
    private val getSpecificAccountDetailUseCase = mock<GetSpecificAccountDetailUseCase>()
    private val avatarContentMapper = mock<AvatarContentMapper>()
    private val monitorSubscriptionOfferUseCase = mock<MonitorSubscriptionOfferUseCase>()
    private val monitorDismissedSubscriptionOfferMenuCampaignsUseCase =
        mock<MonitorDismissedSubscriptionOfferMenuCampaignsUseCase>()
    private val dismissSubscriptionOfferMenuCampaignUseCase =
        mock<DismissSubscriptionOfferMenuCampaignUseCase>()
    private val subscriptionOfferBannerMapper = mock<SubscriptionOfferBannerMapper>()
    private val getEnabledFlaggedItemsUseCase = mock<GetEnabledFlaggedItemsUseCase>()
    private val monitorNavigationItemsPreferenceUseCase =
        mock<MonitorNavigationItemsPreferenceUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val monitorIsAvailableOfflineUseCase = mock<MonitorIsAvailableOfflineUseCase>()
    private val getAccountCredentialsUseCase = mock<GetAccountCredentialsUseCase>()
    private val mainNavigationBarReconciler = MainNavigationBarReconciler()
    private val testDispatcher = UnconfinedTestDispatcher()

    private object TestDestination : NavKey

    private object HomeTestNavKey : MainNavItemNavKey
    private object DriveTestNavKey : MainNavItemNavKey
    private object MediaTestNavKey : MainNavItemNavKey
    private object FavouritesTestNavKey : MainNavItemNavKey
    private object MenuTestNavKey : MainNavItemNavKey

    @BeforeAll
    fun initialisation() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterAll
    fun cleanUp() {
        Dispatchers.resetMain()
    }

    @BeforeEach
    fun setUp() {
        reset(
            monitorConnectivityUseCase,
            monitorAccountDetailUseCase,
            monitorMyAvatarFile,
            getMyAvatarColorUseCase,
            getMyAvatarFileUseCase,
            accountTypeNameMapper,
            getStringFromStringResMapper,
            fileSizeStringMapper,
            getUserFullNameUseCase,
            getCurrentUserEmail,
            monitorUserUpdates,
            monitorAchievementsEnabledUseCase,
            checkPasswordReminderUseCase,
            monitorNotSeenUserAlertsCountUseCase,
            monitorNodeUpdatesUseCase,
            getRubbishNodeUseCase,
            getSpecificAccountDetailUseCase,
            avatarContentMapper,
            monitorSubscriptionOfferUseCase,
            monitorDismissedSubscriptionOfferMenuCampaignsUseCase,
            dismissSubscriptionOfferMenuCampaignUseCase,
            subscriptionOfferBannerMapper,
            getEnabledFlaggedItemsUseCase,
            monitorNavigationItemsPreferenceUseCase,
            getFeatureFlagValueUseCase,
            monitorIsAvailableOfflineUseCase,
            getAccountCredentialsUseCase,
        )
        monitorIsAvailableOfflineUseCase.stub {
            on { invoke(any(), anyOrNull()) } doAnswer { flowOf(it.getArgument<Boolean>(0)) }
        }
        stubNoDismissedCampaign()
        whenever(monitorSubscriptionOfferUseCase()).thenReturn(flowOf(Result.success(null)))
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(false))
    }

    private fun stubOfflineFeature(feature: Feature, isEnabled: Boolean) {
        monitorIsAvailableOfflineUseCase.stub {
            on { invoke(false, feature) } doReturn flowOf(isEnabled)
        }
    }

    private fun stubNoDismissedCampaign() {
        whenever(monitorDismissedSubscriptionOfferMenuCampaignsUseCase())
            .thenReturn(flowOf(emptySet()))
    }

    private fun stubDismissedCampaigns(vararg campaigns: Long) {
        whenever(monitorDismissedSubscriptionOfferMenuCampaignsUseCase())
            .thenReturn(flowOf(campaigns.toSet()))
    }

    /**
     * Stubs an active offer and its banner mapping, returning the banner the state is expected to
     * expose.
     */
    private fun stubActiveOfferBanner(): SubscriptionOfferBannerUiModel {
        val subscription = mock<Subscription>()
        val offer = mock<RecommendedSubscriptionOffer> {
            on { this.subscription } doReturn subscription
        }
        val offerBanner = mock<SubscriptionOfferBannerUiModel> {
            on { campaignId } doReturn CAMPAIGN_ID
        }
        whenever(monitorSubscriptionOfferUseCase()).thenReturn(flowOf(Result.success(offer)))
        whenever(subscriptionOfferBannerMapper(eq(subscription), any())).thenReturn(offerBanner)
        return offerBanner
    }

    @Test
    fun `test that initial state contains empty menu items`() = runTest {
        monitorConnectivityUseCase.stub {
            on { invoke() }.thenReturn(flowOf(false))
        }
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(false))
        initUnderTest()

        val initialState = underTest.uiState.value
        assertThat(initialState.myAccountItems).isEmpty()
        assertThat(initialState.privacySuiteItems).isEmpty()
        assertThat(initialState.email).isNull()
        assertThat(initialState.name).isNull()
        assertThat(initialState.avatarContent).isNull()
        assertThat(initialState.isConnectedToNetwork).isFalse()
    }

    @Test
    fun `test that menu items are filtered correctly into account and privacy suite items`() =
        runTest {
            monitorConnectivityUseCase.stub {
                on { invoke() }.thenReturn(flowOf(true))
            }
            stubDefaultDependencies()

            val accountItem = NavDrawerItem.Account(
                destination = TestDestination,
                icon = Icons.Default.Home,
                title = R.string.ok,
                subTitle = null,
                actionLabel = null
            )

            val privacySuiteItem = NavDrawerItem.PrivacySuite(
                destination = TestDestination,
                icon = Icons.Default.Settings,
                title = R.string.cancel,
                subTitle = R.string.copy,
                link = "https://mega.app",
                appPackage = null
            )

            val menuItems = mapOf(
                1 to accountItem,
                2 to privacySuiteItem
            )

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems).hasSize(1)
                assertThat(state.privacySuiteItems).hasSize(1)
                assertThat(state.myAccountItems.single().title).isEqualTo(R.string.ok)
                assertThat(state.privacySuiteItems[2]?.title).isEqualTo(R.string.cancel)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @ParameterizedTest(name = "isConnected: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that connectivity status is monitored and updates state`(isConnected: Boolean) =
        runTest {
            stubDefaultDependencies()
            monitorConnectivityUseCase.stub {
                on { invoke() }.thenReturn(flowOf(isConnected))
            }

            initUnderTest()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isConnectedToNetwork).isEqualTo(isConnected)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that refresh methods are called with forceRefresh false when connectivity is false`() =
        runTest {
            stubDefaultDependencies()
            monitorConnectivityUseCase.stub {
                on { invoke() }.thenReturn(flowOf(false))
            }

            whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn("Test User")
            whenever(getUserFullNameUseCase(forceRefresh = false)).thenReturn("Test User")
            whenever(getCurrentUserEmail(true)).thenReturn("test@example.com")
            whenever(getCurrentUserEmail(false)).thenReturn("test@example.com")

            initUnderTest()

            // Wait for connectivity flow to process
            underTest.uiState.test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }

            // Verify refresh methods are called with forceRefresh = true on init
            verify(getUserFullNameUseCase).invoke(forceRefresh = true)
            verify(getCurrentUserEmail).invoke(true)
            // Verify refresh methods are also called with forceRefresh = false when connectivity is false
            verify(getUserFullNameUseCase).invoke(forceRefresh = false)
            verify(getCurrentUserEmail).invoke(false)
        }

    @Test
    fun `test that refresh methods are not called when connectivity is true`() = runTest {
        stubDefaultDependencies()
        monitorConnectivityUseCase.stub {
            on { invoke() }.thenReturn(flowOf(true))
        }

        whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn("Test User")
        whenever(getCurrentUserEmail(true)).thenReturn("test@example.com")

        initUnderTest()

        // Wait for connectivity flow to process
        underTest.uiState.test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        // Verify refresh methods are called with forceRefresh = true only on init
        verify(getUserFullNameUseCase).invoke(forceRefresh = true)
        verify(getCurrentUserEmail).invoke(true)
        // Verify they are NOT called with forceRefresh = false when connectivity is true
        verify(getUserFullNameUseCase, times(0)).invoke(forceRefresh = false)
        verify(getCurrentUserEmail, times(0)).invoke(false)
    }

    @Test
    fun `test that refresh methods are called when connectivity changes from true to false`() =
        runTest {
            stubDefaultDependencies()
            val connectivityFlow = MutableStateFlow(true)

            monitorConnectivityUseCase.stub {
                on { invoke() }.thenReturn(connectivityFlow)
            }

            whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn("Test User")
            whenever(getUserFullNameUseCase(forceRefresh = false)).thenReturn("Test User")
            whenever(getCurrentUserEmail(true)).thenReturn("test@example.com")
            whenever(getCurrentUserEmail(false)).thenReturn("test@example.com")

            initUnderTest()

            // Wait for initial state
            underTest.uiState.test {
                awaitItem()
            }

            // Verify initial calls with forceRefresh = true
            verify(getUserFullNameUseCase).invoke(forceRefresh = true)
            verify(getCurrentUserEmail).invoke(true)
            // Verify no calls with forceRefresh = false yet
            verify(getUserFullNameUseCase, times(0)).invoke(forceRefresh = false)
            verify(getCurrentUserEmail, times(0)).invoke(false)

            // Change connectivity to false
            connectivityFlow.emit(false)

            // Wait for state update
            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isConnectedToNetwork).isFalse()
                cancelAndIgnoreRemainingEvents()
            }

            // Verify refresh methods are now called with forceRefresh = false when connectivity becomes false
            verify(getUserFullNameUseCase).invoke(forceRefresh = false)
            verify(getCurrentUserEmail).invoke(false)
        }

    @Test
    fun `test that refresh methods are not called when connectivity changes from false to true`() =
        runTest {
            stubDefaultDependencies()
            val connectivityFlow = MutableStateFlow(false)

            monitorConnectivityUseCase.stub {
                on { invoke() }.thenReturn(connectivityFlow)
            }

            whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn("Test User")
            whenever(getUserFullNameUseCase(forceRefresh = false)).thenReturn("Test User")
            whenever(getCurrentUserEmail(true)).thenReturn("test@example.com")
            whenever(getCurrentUserEmail(false)).thenReturn("test@example.com")

            initUnderTest()

            // Wait for initial state (connectivity is false, so refresh methods are called)
            underTest.uiState.test {
                awaitItem()
            }

            // Verify initial calls: once with forceRefresh = true and once with forceRefresh = false
            verify(getUserFullNameUseCase).invoke(forceRefresh = true)
            verify(getUserFullNameUseCase).invoke(forceRefresh = false)
            verify(getCurrentUserEmail).invoke(true)
            verify(getCurrentUserEmail).invoke(false)

            // Change connectivity to true
            connectivityFlow.emit(true)

            // Wait for state update
            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isConnectedToNetwork).isTrue()
                cancelAndIgnoreRemainingEvents()
            }

            // Verify refresh methods are NOT called again when connectivity becomes true
            // Total calls should still be 1 for each forceRefresh value
            verify(getUserFullNameUseCase, times(1)).invoke(forceRefresh = true)
            verify(getUserFullNameUseCase, times(1)).invoke(forceRefresh = false)
            verify(getCurrentUserEmail, times(1)).invoke(true)
            verify(getCurrentUserEmail, times(1)).invoke(false)
        }

    @Test
    fun `test that avatar content is mapped and updates state when name and file are available`() =
        runTest {
            stubDefaultDependencies()
            val avatarFile = File("/path/to/avatar.jpg")
            val expectedContent = PhotoAvatarContent(
                path = avatarFile.absolutePath,
                size = 1234L,
                showBorder = false,
            )

            whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn("Test User")
            monitorMyAvatarFile.stub {
                on { invoke() }.thenReturn(flowOf(avatarFile))
            }
            whenever(getMyAvatarFileUseCase(false)).thenReturn(avatarFile)
            whenever(getMyAvatarFileUseCase(true)).thenReturn(avatarFile)
            whenever(getMyAvatarColorUseCase()).thenReturn(-16711936)
            whenever(avatarContentMapper(any(), any(), any(), any(), any())).thenReturn(
                expectedContent
            )

            initUnderTest()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.avatarContent).isEqualTo(expectedContent)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that avatar content mapper is invoked with correct parameters`() = runTest {
        stubDefaultDependencies()
        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flow { awaitCancellation() })
        }
        val avatarFile = File("/path/to/avatar.jpg")
        val expectedContent = TextAvatarContent(
            avatarText = "J",
            backgroundColor = 0,
            showBorder = false,
            textSize = 18.sp,
        )

        whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn("John Doe")
        monitorMyAvatarFile.stub {
            on { invoke() }.thenReturn(flowOf(avatarFile))
        }
        whenever(getMyAvatarFileUseCase(false)).thenReturn(avatarFile)
        whenever(getMyAvatarFileUseCase(true)).thenReturn(avatarFile)
        whenever(getMyAvatarColorUseCase()).thenReturn(0)
        whenever(avatarContentMapper(any(), any(), any(), any(), any())).thenReturn(expectedContent)

        initUnderTest()

        underTest.uiState.test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        verify(avatarContentMapper).invoke(
            "John Doe",
            avatarFile,
            false,
            18.sp,
            0,
        )
    }

    @Test
    fun `test that avatar color is re-fetched when account detail emits`() = runTest {
        stubDefaultDependencies()
        val accountDetailFlow = MutableStateFlow(AccountDetail())
        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(accountDetailFlow)
        }
        whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn("Test User")
        val initialContent = TextAvatarContent(
            avatarText = "T",
            backgroundColor = 0,
            showBorder = false,
            textSize = 18.sp,
        )
        val updatedContent = TextAvatarContent(
            avatarText = "T",
            backgroundColor = -16711936,
            showBorder = false,
            textSize = 18.sp,
        )
        whenever(avatarContentMapper(any(), anyOrNull(), any(), any(), any())).thenReturn(
            initialContent
        )

        initUnderTest()

        underTest.uiState.test {
            var state = awaitItem()
            while (state.avatarContent == null) {
                state = awaitItem()
            }
            assertThat(state.avatarContent).isEqualTo(initialContent)
            whenever(getMyAvatarColorUseCase()).thenReturn(-16711936)
            whenever(avatarContentMapper(any(), anyOrNull(), any(), any(), any())).thenReturn(
                updatedContent
            )
            accountDetailFlow.emit(createAccountDetail())
            // Skip intermediate states (e.g. setMenuItems reacting to the new accountType)
            // until we see the avatarContent actually updated by the combine.
            var updatedState = awaitItem()
            while (updatedState.avatarContent != updatedContent) {
                updatedState = awaitItem()
            }
            assertThat(updatedState.avatarContent).isEqualTo(updatedContent)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that avatar content is not updated when name is null or empty`() = runTest {
        stubDefaultDependencies()
        whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn(null)

        initUnderTest()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.avatarContent).isNull()
            verify(avatarContentMapper, times(0)).invoke(any(), any(), any(), any(), any())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that account detail monitoring handles errors gracefully`() = runTest {
        stubDefaultDependencies()
        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flow { throw RuntimeException("Account detail error") })
        }

        initUnderTest()

        // Should not crash despite error in account detail monitoring
        val state = underTest.uiState.value
        assertThat(state).isNotNull()
    }

    @Test
    fun `test that avatar file monitoring handles errors gracefully`() = runTest {
        stubDefaultDependencies()
        monitorMyAvatarFile.stub {
            on { invoke() }.thenReturn(flow { throw RuntimeException("Avatar file error") })
        }

        initUnderTest()

        // Should not crash despite error in avatar file monitoring
        val state = underTest.uiState.value
        assertThat(state.avatarContent).isNull()
    }

    @Test
    fun `test that avatarContentMapper throwing in transform does not crash`() = runTest {
        stubDefaultDependencies()
        val avatarFile = File("/path/to/avatar.jpg")
        whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn("Test User")
        whenever(getMyAvatarFileUseCase(false)).thenReturn(avatarFile)
        whenever(getMyAvatarFileUseCase(true)).thenReturn(avatarFile)
        monitorMyAvatarFile.stub {
            on { invoke() }.thenReturn(flowOf(avatarFile))
        }
        whenever(getMyAvatarColorUseCase()).thenReturn(0)
        whenever(avatarContentMapper(any(), any(), any(), any(), any())).thenThrow(
            RuntimeException("Mapper error")
        )

        initUnderTest()

        val state = underTest.uiState.value
        assertThat(state).isNotNull()
        assertThat(state.avatarContent).isNull()
    }

    @Test
    fun `test that account details are processed correctly and update subtitle flows`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(
            usedStorage = 2000000L,
            totalStorage = 4000000L,
            usedRubbish = 2000000L,
            accountType = AccountType.PRO_I
        )

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val mockStorageString = "2 MB"
        val mockTotalStorageString = "4 MB"
        val mockRubbishString = "2 MB"
        val mockAccountTypeName = R.string.ok

        fileSizeStringMapper.stub {
            on { invoke(2000000L) }.thenReturn(mockStorageString)
            on { invoke(4000000L) }.thenReturn(mockTotalStorageString)
            on { invoke(2000000L) }.thenReturn(mockRubbishString)
        }

        accountTypeNameMapper.stub {
            on { invoke(AccountType.PRO_I) }.thenReturn(mockAccountTypeName)
        }

        getStringFromStringResMapper.stub {
            on { invoke(mockAccountTypeName) }.thenReturn("Pro I")
        }

        val menuItems = mapOf(
            10 to CurrentPlanItem,
            20 to StorageItem,
            90 to RubbishBinItem
        )

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()

            assertThat(state.myAccountItems).hasSize(3)
            assertThat(state.myAccountItems.itemFor(CurrentPlanItem)).isNotNull()
            assertThat(state.myAccountItems.itemFor(StorageItem)).isNotNull()
            assertThat(state.myAccountItems.itemFor(RubbishBinItem)).isNotNull()

            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            val storageItem = state.myAccountItems.itemFor(StorageItem)
            val rubbishBinItem = state.myAccountItems.itemFor(RubbishBinItem)

            currentPlanItem?.subTitle?.test {
                assertThat(awaitItem()).isEqualTo("Pro I")
            }

            storageItem?.subTitle?.test {
                assertThat(awaitItem()).isEqualTo("$mockStorageString/$mockTotalStorageString")
            }

            rubbishBinItem?.subTitle?.test {
                assertThat(awaitItem()).isEqualTo(mockRubbishString)
            }
            cancelAndIgnoreRemainingEvents()
        }
    }


    @Test
    fun `test that storageSubtitle shows used storage only when account type is BUSINESS`() =
        runTest {
            stubDefaultDependencies()

            val accountDetail = createAccountDetail(
                usedStorage = 10737418240L,
                totalStorage = Long.MAX_VALUE,
                usedRubbish = 0L,
                accountType = AccountType.BUSINESS
            )

            monitorAccountDetailUseCase.stub {
                on { invoke() }.thenReturn(flowOf(accountDetail))
            }

            val mockUsedStorageString = "10 GB"
            val mockAccountTypeName = R.string.ok

            fileSizeStringMapper.stub {
                on { invoke(10737418240L) }.thenReturn(mockUsedStorageString)
            }

            accountTypeNameMapper.stub {
                on { invoke(AccountType.BUSINESS) }.thenReturn(mockAccountTypeName)
            }

            getStringFromStringResMapper.stub {
                on { invoke(mockAccountTypeName) }.thenReturn("Business")
                on {
                    invoke(
                        SharedR.string.navigation_drawer_used_space_only,
                        mockUsedStorageString
                    )
                }.thenReturn("[A]10 GB[/A] used")
            }

            val menuItems = mapOf(20 to StorageItem)

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()

                state.myAccountItems.itemFor(StorageItem)?.subTitle?.test {
                    assertThat(awaitItem()).isEqualTo("10 GB used")
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that storageSubtitle shows used storage only when account type is PRO_FLEXI`() =
        runTest {
            stubDefaultDependencies()

            val accountDetail = createAccountDetail(
                usedStorage = 5368709120L,
                totalStorage = Long.MAX_VALUE,
                usedRubbish = 0L,
                accountType = AccountType.PRO_FLEXI
            )

            monitorAccountDetailUseCase.stub {
                on { invoke() }.thenReturn(flowOf(accountDetail))
            }

            val mockUsedStorageString = "5 GB"
            val mockAccountTypeName = R.string.ok

            fileSizeStringMapper.stub {
                on { invoke(5368709120L) }.thenReturn(mockUsedStorageString)
            }

            accountTypeNameMapper.stub {
                on { invoke(AccountType.PRO_FLEXI) }.thenReturn(mockAccountTypeName)
            }

            getStringFromStringResMapper.stub {
                on { invoke(mockAccountTypeName) }.thenReturn("Pro Flexi")
                on {
                    invoke(
                        SharedR.string.navigation_drawer_used_space_only,
                        mockUsedStorageString
                    )
                }.thenReturn("[A]5 GB[/A] used")
            }

            val menuItems = mapOf(20 to StorageItem)

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()

                state.myAccountItems.itemFor(StorageItem)?.subTitle?.test {
                    assertThat(awaitItem()).isEqualTo("5 GB used")
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that current plan and storage subtitles are the offline placeholder when level detail is null and the device is offline`() =
        runTest {
            stubDefaultDependencies()

            val accountDetail = createAccountDetail(
                usedStorage = 100L,
                totalStorage = 200L,
                usedRubbish = 50L,
                levelDetail = null
            )

            monitorAccountDetailUseCase.stub {
                on { invoke() }.thenReturn(flowOf(accountDetail))
            }

            fileSizeStringMapper.stub {
                on { invoke(50L) }.thenReturn("50B")
            }

            val menuItems = mapOf(
                10 to CurrentPlanItem,
                20 to StorageItem,
                90 to RubbishBinItem
            )

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()

                verify(accountTypeNameMapper, never()).invoke(AccountType.FREE)

                assertThat(state.myAccountItems).hasSize(3)

                state.myAccountItems.itemFor(CurrentPlanItem)?.subTitle?.test {
                    assertThat(awaitItem()).isEqualTo(OFFLINE_SUBTITLE_PLACEHOLDER)
                }

                state.myAccountItems.itemFor(StorageItem)?.subTitle?.test {
                    assertThat(awaitItem()).isEqualTo(OFFLINE_SUBTITLE_PLACEHOLDER)
                }

                state.myAccountItems.itemFor(RubbishBinItem)?.subTitle?.test {
                    assertThat(awaitItem()).isEqualTo("50B")
                }

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that current plan row hides the upgrade action when level detail is null`() = runTest {
        stubDefaultDependencies()

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(createAccountDetail(levelDetail = null)))
        }

        initUnderTest(menuItems = mapOf(10 to CurrentPlanItem))

        underTest.uiState.test {
            val state = awaitItem()

            assertThat(state.myAccountItems.itemFor(CurrentPlanItem)?.actionLabel).isEqualTo(0)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that all subtitles are the offline placeholder when storage and level details are null and the device is offline`() =
        runTest {
            stubDefaultDependencies()

            monitorAccountDetailUseCase.stub {
                on { invoke() }.thenReturn(flowOf(AccountDetail()))
            }

            val menuItems = mapOf(
                10 to CurrentPlanItem,
                20 to StorageItem,
                90 to RubbishBinItem
            )

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()

                state.myAccountItems.itemFor(CurrentPlanItem)?.subTitle?.test {
                    assertThat(awaitItem()).isEqualTo(OFFLINE_SUBTITLE_PLACEHOLDER)
                }

                state.myAccountItems.itemFor(StorageItem)?.subTitle?.test {
                    assertThat(awaitItem()).isEqualTo(OFFLINE_SUBTITLE_PLACEHOLDER)
                }

                state.myAccountItems.itemFor(RubbishBinItem)?.subTitle?.test {
                    assertThat(awaitItem()).isEqualTo(OFFLINE_SUBTITLE_PLACEHOLDER)
                }

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that all subtitles stay null when storage and level details are null and the device is connected`() =
        runTest {
            stubDefaultDependencies()

            monitorConnectivityUseCase.stub {
                on { invoke() }.thenReturn(flowOf(true))
            }

            monitorAccountDetailUseCase.stub {
                on { invoke() }.thenReturn(flowOf(AccountDetail()))
            }

            val menuItems = mapOf(
                10 to CurrentPlanItem,
                20 to StorageItem,
                90 to RubbishBinItem
            )

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()

                state.myAccountItems.itemFor(CurrentPlanItem)?.subTitle?.test {
                    assertThat(awaitItem()).isNull()
                }

                state.myAccountItems.itemFor(StorageItem)?.subTitle?.test {
                    assertThat(awaitItem()).isNull()
                }

                state.myAccountItems.itemFor(RubbishBinItem)?.subTitle?.test {
                    assertThat(awaitItem()).isNull()
                }

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that account details with zero storage values are handled correctly`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(
            usedStorage = 0L,
            totalStorage = 1000000000L,
            usedRubbish = 0L,
            accountType = AccountType.FREE
        )

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val mockZeroSizeString = "0 B"
        val mock1GBString = "1 GB"
        val mockAccountTypeName = R.string.ok

        fileSizeStringMapper.stub {
            on { invoke(0L) }.thenReturn(mockZeroSizeString)
            on { invoke(1000000000L) }.thenReturn(mock1GBString)
        }

        accountTypeNameMapper.stub {
            on { invoke(AccountType.FREE) }.thenReturn(mockAccountTypeName)
        }

        getStringFromStringResMapper.stub {
            on { invoke(mockAccountTypeName) }.thenReturn("Free")
        }

        val menuItems = mapOf(
            10 to CurrentPlanItem,
            20 to StorageItem,
            90 to RubbishBinItem
        )

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()

            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            val storageItem = state.myAccountItems.itemFor(StorageItem)
            val rubbishBinItem = state.myAccountItems.itemFor(RubbishBinItem)

            verify(fileSizeStringMapper, times(2)).invoke(0L)
            verify(accountTypeNameMapper).invoke(AccountType.FREE)
            verify(getStringFromStringResMapper).invoke(mockAccountTypeName)

            assertThat(state.myAccountItems).hasSize(3)

            currentPlanItem?.subTitle?.test {
                assertThat(awaitItem()).isEqualTo("Free")
            }

            storageItem?.subTitle?.test {
                assertThat(awaitItem()).isEqualTo("$mockZeroSizeString/$mock1GBString")
            }

            rubbishBinItem?.subTitle?.test {
                assertThat(awaitItem()).isEqualTo(mockZeroSizeString)
            }

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that unread alerts count is monitored and updates state`() = runTest {
        val initial = 4
        val update = 6
        stubDefaultDependencies()
        val flow = MutableStateFlow(initial)
        monitorNotSeenUserAlertsCountUseCase.stub {
            on { invoke() }.thenReturn(flow)
        }

        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().unreadNotificationsCount).isEqualTo(initial)
            flow.emit(update)
            assertThat(awaitItem().unreadNotificationsCount).isEqualTo(update)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun createAccountDetail(
        usedStorage: Long = 0L,
        totalStorage: Long = 0L,
        usedRubbish: Long = 0L,
        accountType: AccountType = AccountType.FREE,
        storageDetail: AccountStorageDetail? = AccountStorageDetail(
            usedCloudDrive = 0L,
            usedRubbish = usedRubbish,
            usedIncoming = 0L,
            totalStorage = totalStorage,
            usedStorage = usedStorage,
        ),
        levelDetail: AccountLevelDetail? = AccountLevelDetail(
            accountType = accountType,
            subscriptionStatus = null,
            subscriptionRenewTime = 0L,
            accountSubscriptionCycle = AccountSubscriptionCycle.UNKNOWN,
            proExpirationTime = 0L,
            accountPlanDetail = null,
            accountSubscriptionDetailList = emptyList(),
            subscriptionMethodId = 0,
        ),
    ): AccountDetail {
        return AccountDetail(
            storageDetail = storageDetail,
            levelDetail = levelDetail,
            sessionDetail = null,
            transferDetail = null
        )
    }

    private suspend fun stubDefaultDependencies() {
        monitorConnectivityUseCase.stub {
            on { invoke() }.thenReturn(flowOf(false))
        }

        monitorNotSeenUserAlertsCountUseCase.stub {
            on { invoke() }.thenReturn(flowOf(0))
        }

        monitorMyAvatarFile.stub {
            on { invoke() }.thenReturn(flowOf(null))
        }

        whenever(getMyAvatarFileUseCase(false)).thenReturn(null)
        whenever(getMyAvatarFileUseCase(true)).thenReturn(null)

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flow { emit(AccountDetail()) })
        }

        whenever(getMyAvatarColorUseCase()).thenReturn(0)

        whenever(getUserFullNameUseCase(forceRefresh = false)).thenReturn("Test User")
        whenever(getCurrentUserEmail()).thenReturn("test@example.com")

        monitorUserUpdates.stub {
            on { invoke() }.thenReturn(flow { awaitCancellation() })
        }

        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(true))

        monitorNodeUpdatesUseCase.stub {
            on { invoke() }.thenReturn(flow { awaitCancellation() })
        }

        whenever(getRubbishNodeUseCase()).thenReturn(null)

        fileSizeStringMapper.stub {
            on { invoke(any()) }.thenReturn("")
        }

        getStringFromStringResMapper.stub {
            on { invoke(any()) }.thenReturn("")
            on { invoke(any(), any()) }.thenReturn("")
        }

        whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
            .thenReturn(false)

        getEnabledFlaggedItemsUseCase.stub {
            on { invoke(any<Set<MainNavItem>>()) }.thenAnswer { invocation ->
                flowOf(invocation.arguments[0])
            }
        }

        monitorNavigationItemsPreferenceUseCase.stub {
            on { invoke() }.thenReturn(flowOf(null))
        }
    }

    @Test
    fun `test that init emits the offer banner when a subscription with an offer exists`() =
        runTest {
            stubDefaultDependencies()
            val offerBanner = stubActiveOfferBanner()

            initUnderTest()

            underTest.uiState.test {
                assertThat(awaitItem().offerBanner).isEqualTo(offerBanner)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that init emits no offer banner when no subscription carries an offer`() = runTest {
        stubDefaultDependencies()
        whenever(monitorSubscriptionOfferUseCase()).thenReturn(flowOf(Result.success(null)))

        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().offerBanner).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that init emits no offer banner when the offer lookup fails`() = runTest {
        stubDefaultDependencies()
        whenever(monitorSubscriptionOfferUseCase())
            .thenReturn(flowOf(Result.failure(RuntimeException("Billing unavailable"))))

        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().offerBanner).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that init emits no offer banner when its campaign was already dismissed`() = runTest {
        stubDefaultDependencies()
        stubActiveOfferBanner()
        stubDismissedCampaigns(CAMPAIGN_ID)

        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().offerBanner).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that init emits the offer banner when only another campaign was dismissed`() =
        runTest {
            stubDefaultDependencies()
            val offerBanner = stubActiveOfferBanner()
            stubDismissedCampaigns(OTHER_CAMPAIGN_ID)

            initUnderTest()

            underTest.uiState.test {
                assertThat(awaitItem().offerBanner).isEqualTo(offerBanner)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the offer banner is removed when the offer goes away after an upgrade`() =
        runTest {
            stubDefaultDependencies()
            val subscription = mock<Subscription>()
            val offer = mock<RecommendedSubscriptionOffer> {
                on { this.subscription } doReturn subscription
            }
            val offerBanner = mock<SubscriptionOfferBannerUiModel>()
            val offers = MutableStateFlow<Result<RecommendedSubscriptionOffer?>>(
                Result.success(offer)
            )
            whenever(monitorSubscriptionOfferUseCase()).thenReturn(offers)
            whenever(subscriptionOfferBannerMapper(eq(subscription), any()))
                .thenReturn(offerBanner)

            initUnderTest()

            underTest.uiState.test {
                assertThat(awaitItem().offerBanner).isEqualTo(offerBanner)

                offers.value = Result.success(null)

                assertThat(awaitItem().offerBanner).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that dismissOfferBanner removes the offer banner from the state`() = runTest {
        stubDefaultDependencies()
        val offerBanner = stubActiveOfferBanner()

        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().offerBanner).isEqualTo(offerBanner)
            underTest.dismissOfferBanner()
            assertThat(awaitItem().offerBanner).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that dismissOfferBanner persists the dismissal of its campaign`() = runTest {
        stubDefaultDependencies()
        stubActiveOfferBanner()

        initUnderTest()
        underTest.dismissOfferBanner()

        verify(dismissSubscriptionOfferMenuCampaignUseCase).invoke(CAMPAIGN_ID)
    }

    @Test
    fun `test that dismissOfferBanner hides the banner when persisting fails`() = runTest {
        stubDefaultDependencies()
        val offerBanner = stubActiveOfferBanner()
        whenever(dismissSubscriptionOfferMenuCampaignUseCase(CAMPAIGN_ID))
            .thenAnswer { throw RuntimeException("Datastore unavailable") }

        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().offerBanner).isEqualTo(offerBanner)
            underTest.dismissOfferBanner()
            assertThat(awaitItem().offerBanner).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @ParameterizedTest(name = "offline feature enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that a menu row is available offline only when its offline feature is enabled`(
        isOfflineFeatureEnabled: Boolean,
    ) = runTest {
        stubDefaultDependencies()
        stubOfflineFeature(ApiFeatures.OfflineModePhase1, isOfflineFeatureEnabled)
        val accountItem = NavDrawerItem.Account(
            destination = TestDestination,
            icon = Icons.Default.Home,
            title = R.string.ok,
            offlineFeature = ApiFeatures.OfflineModePhase1,
        )

        initUnderTest(menuItems = mapOf(1 to accountItem))

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.offlineAvailableDestinations.contains(TestDestination::class))
                .isEqualTo(isOfflineFeatureEnabled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * The Menu rebuilds the rows that carry a subtitle, so a row that declares an offline feature
     * keeps it only while that rebuild copies the field across. The rows above are built here, so
     * they never cover the rebuilt ones.
     */
    @Test
    fun `test that a rebuilt menu row keeps the offline feature of the row it was built from`() =
        runTest {
            stubDefaultDependencies()
            stubOfflineFeature(ApiFeatures.OfflineModeMenusPhase1, isEnabled = true)

            initUnderTest(menuItems = mapOf(1 to RubbishBinItem))

            underTest.uiState.test {
                assertThat(awaitItem().offlineAvailableDestinations)
                    .contains(RubbishBinNavKey::class)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @ParameterizedTest(name = "offline feature enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that a hidden section row is available offline only when its offline feature is enabled`(
        isOfflineFeatureEnabled: Boolean,
    ) = runTest {
        stubDefaultDependencies()
        whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
            .thenReturn(true)
        stubOfflineFeature(ApiFeatures.OfflineModePhase1, isOfflineFeatureEnabled)
        val mainNavItems = createMainNavItems(
            favouritesOfflineFeature = ApiFeatures.OfflineModePhase1,
        )

        initUnderTest(
            menuItems = mapOf(56 to MenuItemPlaceholder, 60 to DeviceCentreItem),
            mainNavItems = mainNavItems,
        )

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.myAccountItems.map { it.destination })
                .contains(FavouritesTestNavKey)
            assertThat(state.offlineAvailableDestinations.contains(FavouritesTestNavKey::class))
                .isEqualTo(isOfflineFeatureEnabled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that a menu row without an offline feature is never available offline`() = runTest {
        stubDefaultDependencies()
        val accountItem = NavDrawerItem.Account(
            destination = TestDestination,
            icon = Icons.Default.Home,
            title = R.string.ok,
        )

        initUnderTest(menuItems = mapOf(1 to accountItem))

        underTest.uiState.test {
            assertThat(awaitItem().offlineAvailableDestinations).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun initUnderTest(
        menuItems: Map<Int, NavDrawerItem> = emptyMap(),
        mainNavItems: Set<MainNavItem> = emptySet(),
    ) {
        underTest = MenuViewModel(
            menuItems = menuItems,
            mainNavItems = mainNavItems,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            monitorIsAvailableOfflineUseCase = monitorIsAvailableOfflineUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            monitorMyAvatarFile = monitorMyAvatarFile,
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            accountTypeNameMapper = accountTypeNameMapper,
            accountTypeIconMapper = accountTypeIconMapper,
            getStringFromStringResMapper = getStringFromStringResMapper,
            fileSizeStringMapper = fileSizeStringMapper,
            getUserFullNameUseCase = getUserFullNameUseCase,
            getCurrentUserEmail = getCurrentUserEmail,
            monitorUserUpdates = monitorUserUpdates,
            monitorAchievementsEnabledUseCase = monitorAchievementsEnabledUseCase,
            checkPasswordReminderUseCase = checkPasswordReminderUseCase,
            monitorNotSeenUserAlertsCountUseCase = monitorNotSeenUserAlertsCountUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            getRubbishNodeUseCase = getRubbishNodeUseCase,
            getSpecificAccountDetailUseCase = getSpecificAccountDetailUseCase,
            avatarContentMapper = avatarContentMapper,
            monitorSubscriptionOfferUseCase = monitorSubscriptionOfferUseCase,
            monitorDismissedSubscriptionOfferMenuCampaignsUseCase = monitorDismissedSubscriptionOfferMenuCampaignsUseCase,
            dismissSubscriptionOfferMenuCampaignUseCase = dismissSubscriptionOfferMenuCampaignUseCase,
            subscriptionOfferBannerMapper = subscriptionOfferBannerMapper,
            getEnabledFlaggedItemsUseCase = getEnabledFlaggedItemsUseCase,
            monitorNavigationItemsPreferenceUseCase = monitorNavigationItemsPreferenceUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            mainNavigationBarReconciler = mainNavigationBarReconciler,
            getAccountCredentialsUseCase = getAccountCredentialsUseCase,
            ioDispatcher = testDispatcher,
        )
    }

    /**
     * Finds the rendered account row that originated from [original], matched by destination. The
     * view model re-wraps some items into fresh instances, so identity/type checks don't hold; the
     * destination is stable across the wrapping.
     */
    private fun ImmutableList<NavDrawerItem.Account>.itemFor(
        original: NavDrawerItem.Account,
    ): NavDrawerItem.Account? = firstOrNull { it.destination == original.destination }

    @Test
    fun `test that getUserFullNameUseCase is called and updates state correctly`() = runTest {
        stubDefaultDependencies()
        val expectedName = "John Doe"

        whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn(expectedName)

        initUnderTest()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.name).isEqualTo(expectedName)
            verify(getUserFullNameUseCase).invoke(forceRefresh = true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that getCurrentUserEmail is called and updates state correctly`() = runTest {
        stubDefaultDependencies()
        val expectedEmail = "user@example.com"

        whenever(getCurrentUserEmail()).thenReturn(expectedEmail)

        initUnderTest()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.email).isEqualTo(expectedEmail)
            verify(getCurrentUserEmail).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that monitorUserChanges responds to firstname changes`() = runTest {
        stubDefaultDependencies()
        val updatedName = "Jane Smith"
        val avatarFile = File("/path/to/avatar.jpg")

        whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn(updatedName)
        whenever(getMyAvatarFileUseCase(isForceRefresh = true)).thenReturn(avatarFile)

        monitorUserUpdates.stub {
            on { invoke() }.thenReturn(flowOf(UserChanges.Firstname))
        }

        initUnderTest()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.name).isEqualTo(updatedName)
            verify(getUserFullNameUseCase, times(2)).invoke(forceRefresh = true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that monitorUserChanges responds to lastname changes`() = runTest {
        stubDefaultDependencies()
        val updatedName = "John Doe Jr."
        val avatarFile = File("/path/to/new_avatar.jpg")

        whenever(getUserFullNameUseCase(forceRefresh = true)).thenReturn(updatedName)
        whenever(getMyAvatarFileUseCase(isForceRefresh = true)).thenReturn(avatarFile)

        monitorUserUpdates.stub {
            on { invoke() }.thenReturn(flowOf(UserChanges.Lastname))
        }

        initUnderTest()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.name).isEqualTo(updatedName)
            verify(getUserFullNameUseCase, times(2)).invoke(forceRefresh = true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that monitorUserChanges responds to email changes`() = runTest {
        stubDefaultDependencies()
        val updatedEmail = "newemail@example.com"

        whenever(getCurrentUserEmail()).thenReturn(updatedEmail)

        monitorUserUpdates.stub {
            on { invoke() }.thenReturn(flowOf(UserChanges.Email))
        }

        initUnderTest()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.email).isEqualTo(updatedEmail)
            verify(getCurrentUserEmail, times(2)).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that monitorUserChanges ignores other user changes`() = runTest {
        stubDefaultDependencies()

        monitorUserUpdates.stub {
            on { invoke() }.thenReturn(flowOf(UserChanges.Avatar))
        }

        initUnderTest()

        // Should not trigger refreshUserName or refreshCurrentUserEmail for Avatar changes
        verify(
            getUserFullNameUseCase,
            times(1)
        ).invoke(forceRefresh = true) // Only initial call
        verify(getCurrentUserEmail, times(1)).invoke() // Only initial call
    }

    @Test
    fun `test that monitorUserChanges handles exceptions gracefully`() = runTest {
        stubDefaultDependencies()

        monitorUserUpdates.stub {
            on { invoke() }.thenReturn(flow { throw RuntimeException("User updates error") })
        }

        initUnderTest()

        // Should not crash despite error in user updates monitoring
        val state = underTest.uiState.value
        assertThat(state).isNotNull()
        verify(getUserFullNameUseCase, times(1)).invoke(true) // Only initial call
    }

    @Test
    fun `test that getUserFullNameUseCase handles exceptions gracefully`() = runTest {
        stubDefaultDependencies()

        whenever(getUserFullNameUseCase(forceRefresh = false)).thenThrow(RuntimeException("Get full name error"))

        initUnderTest()

        val state = underTest.uiState.value
        assertThat(state.name).isNull()
    }

    @Test
    fun `test that getCurrentUserEmail handles exceptions gracefully`() = runTest {
        stubDefaultDependencies()

        whenever(getCurrentUserEmail()).thenThrow(RuntimeException("Get email error"))

        initUnderTest()

        // Should not crash despite error in getting email
        val state = underTest.uiState.value
        assertThat(state.email).isNull()
    }

    @Test
    fun `test that achievements item is included when achievements are enabled`() = runTest {
        stubDefaultDependencies()
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(true))

        val menuItems = mapOf(
            10 to CurrentPlanItem,
            20 to StorageItem,
            40 to AchievementsItem,
            90 to RubbishBinItem
        )

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.myAccountItems).hasSize(4)
            assertThat(state.myAccountItems.itemFor(CurrentPlanItem)).isNotNull()
            assertThat(state.myAccountItems.itemFor(StorageItem)).isNotNull()
            assertThat(state.myAccountItems.itemFor(AchievementsItem)).isNotNull() // AchievementsItem should be included
            assertThat(state.myAccountItems.itemFor(RubbishBinItem)).isNotNull()
            verify(monitorAchievementsEnabledUseCase).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that achievements item is filtered out when achievements are disabled`() = runTest {
        stubDefaultDependencies()
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(false))

        val menuItems = mapOf(
            10 to CurrentPlanItem,
            20 to StorageItem,
            40 to AchievementsItem,
            90 to RubbishBinItem
        )

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.myAccountItems).hasSize(3)
            assertThat(state.myAccountItems.itemFor(CurrentPlanItem)).isNotNull()
            assertThat(state.myAccountItems.itemFor(StorageItem)).isNotNull()
            assertThat(state.myAccountItems.itemFor(AchievementsItem)).isNull() // AchievementsItem should be filtered out
            assertThat(state.myAccountItems.itemFor(RubbishBinItem)).isNotNull()
            verify(monitorAchievementsEnabledUseCase).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that achievements item is not included when MonitorAchievementsEnabled throws exception`() =
        runTest {
            stubDefaultDependencies()
            whenever(monitorAchievementsEnabledUseCase()).thenReturn(flow { throw RuntimeException("Achievements check failed") })

            val menuItems = mapOf(
                10 to CurrentPlanItem,
                20 to StorageItem,
                40 to AchievementsItem,
                90 to RubbishBinItem
            )

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()
                // Should default to enabled (true) when exception occurs
                assertThat(state.myAccountItems).hasSize(3)
                assertThat(state.myAccountItems.itemFor(CurrentPlanItem)).isNotNull()
                assertThat(state.myAccountItems.itemFor(StorageItem)).isNotNull()
                assertThat(state.myAccountItems.itemFor(AchievementsItem)).isNull() // AchievementsItem should not be included
                assertThat(state.myAccountItems.itemFor(RubbishBinItem)).isNotNull()
                verify(monitorAchievementsEnabledUseCase).invoke()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that achievements item is not included when MonitorAchievementsEnabled emits false`() =
        runTest {
            stubDefaultDependencies()
            whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(false))

            val menuItems = mapOf(
                10 to CurrentPlanItem,
                20 to StorageItem,
                40 to AchievementsItem,
                90 to RubbishBinItem
            )

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()
                // Should default to enabled (false) when null is returned
                assertThat(state.myAccountItems).hasSize(3)
                assertThat(state.myAccountItems.itemFor(CurrentPlanItem)).isNotNull()
                assertThat(state.myAccountItems.itemFor(StorageItem)).isNotNull()
                assertThat(state.myAccountItems.itemFor(AchievementsItem)).isNull() // AchievementsItem should not be included
                assertThat(state.myAccountItems.itemFor(RubbishBinItem)).isNotNull()
                verify(monitorAchievementsEnabledUseCase).invoke()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that achievements filtering works with only achievements item`() = runTest {
        stubDefaultDependencies()
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(false))

        val menuItems = mapOf(
            40 to AchievementsItem
        )

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.myAccountItems).isEmpty() // AchievementsItem should be filtered out
            verify(monitorAchievementsEnabledUseCase).invoke()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that achievements filtering works with achievements enabled and only achievements item`() =
        runTest {
            stubDefaultDependencies()
            whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(true))

            val menuItems = mapOf(
                40 to AchievementsItem
            )

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems).hasSize(1)
                assertThat(state.myAccountItems.itemFor(AchievementsItem)).isNotNull() // AchievementsItem should be included
                verify(monitorAchievementsEnabledUseCase).invoke()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that achievements item is added when achievements become enabled`() = runTest {
        stubDefaultDependencies()
        val isAchievementsEnabled = MutableStateFlow(false)
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(isAchievementsEnabled)

        initUnderTest(menuItems = mapOf(40 to AchievementsItem))

        underTest.uiState.test {
            assertThat(awaitItem().myAccountItems.itemFor(AchievementsItem)).isNull()

            isAchievementsEnabled.value = true

            assertThat(expectMostRecentItem().myAccountItems.itemFor(AchievementsItem))
                .isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that logout triggers test password screen event when password reminder is required`() =
        runTest {
            stubDefaultDependencies()
            whenever(checkPasswordReminderUseCase(true)).thenReturn(true)
            initUnderTest()

            underTest.logout()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.showTestPasswordScreenEvent).isEqualTo(triggered)
                assertThat(state.showLogoutConfirmationEvent).isEqualTo(consumed)
                verify(checkPasswordReminderUseCase).invoke(true)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that logout triggers logout confirmation event when password reminder is not required`() =
        runTest {
            stubDefaultDependencies()
            whenever(checkPasswordReminderUseCase(true)).thenReturn(false)
            initUnderTest()

            underTest.logout()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.showTestPasswordScreenEvent).isEqualTo(consumed)
                assertThat(state.showLogoutConfirmationEvent).isEqualTo(triggered)
                verify(checkPasswordReminderUseCase).invoke(true)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @ParameterizedTest(name = "when the feature flag is {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isSwitchAccountEnabled matches the multi-account switch feature flag`(
        isEnabled: Boolean,
    ) = runTest {
        stubDefaultDependencies()
        whenever(getFeatureFlagValueUseCase(AppFeatures.MultiAccountSwitch)).thenReturn(isEnabled)
        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().isSwitchAccountEnabled).isEqualTo(isEnabled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isSwitchAccountEnabled is false when the feature flag cannot be read`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(AppFeatures.MultiAccountSwitch))
                .thenThrow(RuntimeException())
            initUnderTest()

            underTest.uiState.test {
                assertThat(awaitItem().isSwitchAccountEnabled).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that showSwitchAccountSheet shows the sheet in the loading state until the account is loaded`() =
        runTest {
            stubSwitchAccountDependencies()
            val credentials = CompletableDeferred<UserCredentials?>()
            whenever(getAccountCredentialsUseCase()).doSuspendableAnswer { credentials.await() }
            initUnderTest()

            underTest.showSwitchAccountSheet()

            underTest.uiState.test {
                val loading = awaitItem()
                assertThat(loading.isSwitchAccountSheetVisible).isTrue()
                assertThat(loading.isLoadingRegisteredAccounts).isTrue()

                credentials.complete(userCredentials())

                val loaded = awaitItem()
                assertThat(loaded.isLoadingRegisteredAccounts).isFalse()
                assertThat(loaded.registeredAccounts.map { it.handle }).containsExactly(HANDLE)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that showSwitchAccountSheet lists the current account with the name, email and avatar of Menu`() =
        runTest {
            stubSwitchAccountDependencies()
            initUnderTest()

            underTest.showSwitchAccountSheet()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.currentAccountHandle).isEqualTo(HANDLE)
                val account = state.registeredAccounts.single()
                assertThat(account.handle).isEqualTo(HANDLE)
                assertThat(account.displayName).isEqualTo(USER_NAME)
                assertThat(account.email).isEqualTo(USER_EMAIL)
                assertThat(account.avatar).isEqualTo(switchAccountAvatar)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that showSwitchAccountSheet uses the email as the name when the name is blank`() =
        runTest {
            stubSwitchAccountDependencies()
            whenever(getUserFullNameUseCase(any())).thenReturn("")
            val emailAvatar = TextAvatarContent(avatarText = "E", backgroundColor = 0)
            whenever(
                avatarContentMapper(
                    fullName = eq(USER_EMAIL),
                    localFile = anyOrNull(),
                    showBorder = any(),
                    textSize = any(),
                    backgroundColor = any(),
                )
            ).thenReturn(emailAvatar)
            initUnderTest()

            underTest.showSwitchAccountSheet()

            underTest.uiState.test {
                val account = awaitItem().registeredAccounts.single()
                assertThat(account.displayName).isEqualTo(USER_EMAIL)
                assertThat(account.avatar).isEqualTo(emailAvatar)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that showSwitchAccountSheet shows no account when the name and the email are not loaded`() =
        runTest {
            stubSwitchAccountDependencies()
            whenever(getUserFullNameUseCase(any())).thenReturn(null)
            whenever(getCurrentUserEmail(any())).thenReturn(null)
            initUnderTest()

            underTest.showSwitchAccountSheet()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isLoadingRegisteredAccounts).isFalse()
                assertThat(state.registeredAccounts).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that showSwitchAccountSheet shows no account when the credentials have no handle`() =
        runTest {
            stubSwitchAccountDependencies()
            whenever(getAccountCredentialsUseCase()).thenReturn(userCredentials(handle = null))
            initUnderTest()

            underTest.showSwitchAccountSheet()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isLoadingRegisteredAccounts).isFalse()
                assertThat(state.registeredAccounts).isEmpty()
                assertThat(state.currentAccountHandle).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that showSwitchAccountSheet shows no account when the credentials cannot be read`() =
        runTest {
            stubSwitchAccountDependencies()
            whenever(getAccountCredentialsUseCase()).thenThrow(RuntimeException())
            initUnderTest()

            underTest.showSwitchAccountSheet()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isSwitchAccountSheetVisible).isTrue()
                assertThat(state.isLoadingRegisteredAccounts).isFalse()
                assertThat(state.registeredAccounts).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that hideSwitchAccountSheet hides the sheet`() = runTest {
        stubSwitchAccountDependencies()
        initUnderTest()
        underTest.showSwitchAccountSheet()

        underTest.hideSwitchAccountSheet()

        underTest.uiState.test {
            assertThat(awaitItem().isSwitchAccountSheetVisible).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onAccountSelected hides the sheet when the current account is selected`() =
        runTest {
            stubSwitchAccountDependencies()
            initUnderTest()
            underTest.showSwitchAccountSheet()

            underTest.onAccountSelected(HANDLE)

            underTest.uiState.test {
                assertThat(awaitItem().isSwitchAccountSheetVisible).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onAccountSelected keeps the sheet when another account is selected`() =
        runTest {
            stubSwitchAccountDependencies()
            initUnderTest()
            underTest.showSwitchAccountSheet()

            underTest.onAccountSelected("other")

            underTest.uiState.test {
                assertThat(awaitItem().isSwitchAccountSheetVisible).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onRemoveAccountClicked sets the account pending removal`() = runTest {
        stubDefaultDependencies()
        initUnderTest()

        underTest.onRemoveAccountClicked("other")

        underTest.uiState.test {
            assertThat(awaitItem().accountHandlePendingRemoval).isEqualTo("other")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that dismissRemoveAccountDialog clears the account pending removal`() = runTest {
        stubDefaultDependencies()
        initUnderTest()
        underTest.onRemoveAccountClicked("other")

        underTest.dismissRemoveAccountDialog()

        underTest.uiState.test {
            assertThat(awaitItem().accountHandlePendingRemoval).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val switchAccountAvatar = TextAvatarContent(avatarText = "T", backgroundColor = 0)

    private suspend fun stubSwitchAccountDependencies() {
        stubDefaultDependencies()
        whenever(getUserFullNameUseCase(any())).thenReturn(USER_NAME)
        whenever(getCurrentUserEmail(any())).thenReturn(USER_EMAIL)
        whenever(avatarContentMapper(any(), anyOrNull(), any(), any(), any()))
            .thenReturn(switchAccountAvatar)
        whenever(getAccountCredentialsUseCase()).thenReturn(userCredentials())
    }

    private fun userCredentials(handle: String? = HANDLE) = UserCredentials(
        email = USER_EMAIL,
        session = "session",
        firstName = null,
        lastName = null,
        myHandle = handle,
    )

    @Test
    fun `test that logout handles password reminder check failure gracefully`() = runTest {
        stubDefaultDependencies()
        whenever(checkPasswordReminderUseCase(true)).thenThrow(RuntimeException("Password check failed"))
        initUnderTest()

        underTest.logout()

        underTest.uiState.test {
            val state = awaitItem()
            // Should not trigger any events on failure
            assertThat(state.showTestPasswordScreenEvent).isEqualTo(consumed)
            assertThat(state.showLogoutConfirmationEvent).isEqualTo(consumed)
            verify(checkPasswordReminderUseCase).invoke(true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that resetTestPasswordScreenEvent updates state correctly`() = runTest {
        stubDefaultDependencies()
        initUnderTest()

        // First, trigger the test password screen event
        whenever(checkPasswordReminderUseCase(true)).thenReturn(true)
        underTest.logout()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.showTestPasswordScreenEvent).isEqualTo(triggered)
            cancelAndIgnoreRemainingEvents()
        }

        // Now reset the event
        underTest.resetTestPasswordScreenEvent()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.showTestPasswordScreenEvent).isEqualTo(consumed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that resetTestPasswordScreenEvent works when event is already consumed`() = runTest {
        stubDefaultDependencies()
        initUnderTest()

        // Reset the event when it's already consumed
        underTest.resetTestPasswordScreenEvent()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.showTestPasswordScreenEvent).isEqualTo(consumed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that initial state has correct default event values`() = runTest {
        stubDefaultDependencies()
        initUnderTest()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.showTestPasswordScreenEvent).isEqualTo(consumed)
            assertThat(state.showLogoutConfirmationEvent).isEqualTo(consumed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that resetLogoutConfirmationEvent updates state correctly`() = runTest {
        stubDefaultDependencies()
        initUnderTest()

        // First, trigger the logout confirmation event
        whenever(checkPasswordReminderUseCase(true)).thenReturn(false)
        underTest.logout()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.showLogoutConfirmationEvent).isEqualTo(triggered)
            cancelAndIgnoreRemainingEvents()
        }

        // Now reset the event
        underTest.resetLogoutConfirmationEvent()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.showLogoutConfirmationEvent).isEqualTo(consumed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that resetLogoutConfirmationEvent works when event is already consumed`() = runTest {
        stubDefaultDependencies()
        initUnderTest()

        // Reset the event when it's already consumed
        underTest.resetLogoutConfirmationEvent()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.showLogoutConfirmationEvent).isEqualTo(consumed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that rubbish bin node id is fetched when monitoring node updates`() = runTest {
        stubDefaultDependencies()
        val rubbishBinNodeId = NodeId(100L)
        val rubbishBinNode = mock<FolderNode> {
            on { id } doReturn rubbishBinNodeId
        }

        whenever(getRubbishNodeUseCase()).thenReturn(rubbishBinNode)

        monitorNodeUpdatesUseCase.stub {
            on { invoke() }.thenReturn(flow { awaitCancellation() })
        }

        initUnderTest()

        verify(getRubbishNodeUseCase).invoke()
    }

    @Test
    fun `test that node updates monitoring handles null rubbish bin node gracefully`() = runTest {
        stubDefaultDependencies()
        whenever(getRubbishNodeUseCase()).thenReturn(null)

        monitorNodeUpdatesUseCase.stub {
            on { invoke() }.thenReturn(flow { awaitCancellation() })
        }

        initUnderTest()

        // Should not crash when rubbish bin node is null
        val state = underTest.uiState.value
        assertThat(state).isNotNull()
        verify(getRubbishNodeUseCase).invoke()
        // Should not start monitoring when rubbish bin node is null
        verify(monitorNodeUpdatesUseCase, times(0)).invoke()
    }

    @Test
    fun `test that node updates monitoring handles rubbish bin node fetch exceptions gracefully`() =
        runTest {
            stubDefaultDependencies()
            whenever(getRubbishNodeUseCase()).thenThrow(RuntimeException("Rubbish bin node error"))

            initUnderTest()

            // Should not crash despite error
            val state = underTest.uiState.value
            assertThat(state).isNotNull()
            verify(getRubbishNodeUseCase).invoke()
            // Should not start monitoring when rubbish bin node fetch fails
            verify(monitorNodeUpdatesUseCase, times(0)).invoke()
        }

    @Test
    fun `test that node updates are monitored when rubbish bin node is available`() = runTest {
        stubDefaultDependencies()
        val rubbishBinNodeId = NodeId(100L)
        val rubbishBinNode = mock<FolderNode> {
            on { id } doReturn rubbishBinNodeId
        }

        whenever(getRubbishNodeUseCase()).thenReturn(rubbishBinNode)

        val testNode = mock<FolderNode> {
            on { id } doReturn NodeId(1L)
            on { parentId } doReturn NodeId(0L)
        }
        val nodeUpdate = NodeUpdate(mapOf(testNode to listOf(NodeChanges.Attributes)))

        monitorNodeUpdatesUseCase.stub {
            on { invoke() }.thenReturn(flowOf(nodeUpdate))
        }

        initUnderTest()

        verify(getRubbishNodeUseCase).invoke()
        verify(monitorNodeUpdatesUseCase).invoke()
    }

    @Test
    fun `test that account storage details are refreshed on init`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(
            usedStorage = 2000000L,
            totalStorage = 4000000L,
            usedRubbish = 1000000L,
        )

        whenever(getSpecificAccountDetailUseCase(storage = true, transfer = false, pro = false))
            .thenReturn(accountDetail)

        initUnderTest()

        verify(getSpecificAccountDetailUseCase).invoke(
            storage = true,
            transfer = false,
            pro = false
        )
    }

    @Test
    fun `test that account storage details are refreshed when rubbish bin node is updated`() =
        runTest {
            stubDefaultDependencies()
            val rubbishBinNodeId = NodeId(100L)
            val rubbishBinNode = mock<FolderNode> {
                on { id } doReturn rubbishBinNodeId
            }

            whenever(getRubbishNodeUseCase()).thenReturn(rubbishBinNode)


            val accountDetail = createAccountDetail(
                usedStorage = 2000000L,
                totalStorage = 4000000L,
                usedRubbish = 1000000L,
            )

            whenever(getSpecificAccountDetailUseCase(storage = true, transfer = false, pro = false))
                .thenReturn(accountDetail)

            val updatedRubbishBinNode = mock<FolderNode> {
                on { id } doReturn rubbishBinNodeId
                on { parentId } doReturn NodeId(0L)
            }
            val nodeUpdate = NodeUpdate(
                mapOf(updatedRubbishBinNode to listOf(NodeChanges.Attributes))
            )

            monitorNodeUpdatesUseCase.stub {
                on { invoke() }.thenReturn(flowOf(nodeUpdate))
            }

            initUnderTest()

            //Called on init and after node update
            verify(getSpecificAccountDetailUseCase, times(2)).invoke(
                storage = true,
                transfer = false,
                pro = false
            )
        }

    @Test
    fun `test that account storage details are refreshed when child of rubbish bin is updated`() =
        runTest {
            stubDefaultDependencies()
            val rubbishBinNodeId = NodeId(100L)
            val rubbishBinNode = mock<FolderNode> {
                on { id } doReturn rubbishBinNodeId
            }

            whenever(getRubbishNodeUseCase()).thenReturn(rubbishBinNode)

            val childNode = mock<FolderNode> {
                on { id } doReturn NodeId(101L)
                on { parentId } doReturn rubbishBinNodeId
            }
            val nodeUpdate = NodeUpdate(
                mapOf(childNode to listOf(NodeChanges.Remove))
            )

            monitorNodeUpdatesUseCase.stub {
                on { invoke() }.thenReturn(flowOf(nodeUpdate))
            }

            val accountDetail = createAccountDetail(
                usedStorage = 2000000L,
                totalStorage = 4000000L,
                usedRubbish = 500000L,
            )

            whenever(getSpecificAccountDetailUseCase(storage = true, transfer = false, pro = false))
                .thenReturn(accountDetail)

            initUnderTest()

            //Called on init and after node update
            verify(getSpecificAccountDetailUseCase, times(2)).invoke(
                storage = true,
                transfer = false,
                pro = false
            )
        }

    @Test
    fun `test that account storage details are not refreshed for unrelated node updates`() =
        runTest {
            stubDefaultDependencies()
            val rubbishBinNodeId = NodeId(100L)
            val rubbishBinNode = mock<FolderNode> {
                on { id } doReturn rubbishBinNodeId
            }

            whenever(getRubbishNodeUseCase()).thenReturn(rubbishBinNode)

            val unrelatedNode = mock<FolderNode> {
                on { id } doReturn NodeId(200L)
                on { parentId } doReturn NodeId(0L)
            }
            val nodeUpdate = NodeUpdate(
                mapOf(unrelatedNode to listOf(NodeChanges.Attributes))
            )

            monitorNodeUpdatesUseCase.stub {
                on { invoke() }.thenReturn(flowOf(nodeUpdate))
            }

            initUnderTest()

            //Called only on init and not after node update
            verify(getSpecificAccountDetailUseCase, times(1)).invoke(
                storage = true,
                transfer = false,
                pro = false
            )
        }

    @Test
    fun `test that account storage refresh handles exceptions gracefully`() = runTest {
        stubDefaultDependencies()
        val rubbishBinNodeId = NodeId(100L)
        val rubbishBinNode = mock<FolderNode> {
            on { id } doReturn rubbishBinNodeId
        }

        whenever(getRubbishNodeUseCase()).thenReturn(rubbishBinNode)

        val updatedRubbishBinNode = mock<FolderNode> {
            on { id } doReturn rubbishBinNodeId
            on { parentId } doReturn NodeId(0L)
        }
        val nodeUpdate = NodeUpdate(
            mapOf(updatedRubbishBinNode to listOf(NodeChanges.Attributes))
        )

        monitorNodeUpdatesUseCase.stub {
            on { invoke() }.thenReturn(flowOf(nodeUpdate))
        }

        whenever(getSpecificAccountDetailUseCase(storage = true, transfer = false, pro = false))
            .thenThrow(RuntimeException("Account detail error"))

        initUnderTest()

        // Should not crash despite error (both on init and after node update)
        val state = underTest.uiState.value
        assertThat(state).isNotNull()
        // Called on init and after node update, both should handle exceptions gracefully
        verify(getSpecificAccountDetailUseCase, times(2)).invoke(
            storage = true,
            transfer = false,
            pro = false
        )
    }

    @Test
    fun `test that node update monitoring handles exceptions gracefully`() = runTest {
        stubDefaultDependencies()
        val rubbishBinNodeId = NodeId(100L)
        val rubbishBinNode = mock<FolderNode> {
            on { id } doReturn rubbishBinNodeId
        }

        whenever(getRubbishNodeUseCase()).thenReturn(rubbishBinNode)

        monitorNodeUpdatesUseCase.stub {
            on { invoke() }.thenReturn(flow { throw RuntimeException("Node update error") })
        }

        initUnderTest()

        // Should not crash despite error in node update monitoring
        val state = underTest.uiState.value
        assertThat(state).isNotNull()
        verify(getRubbishNodeUseCase).invoke()
        verify(monitorNodeUpdatesUseCase).invoke()
    }

    @Test
    fun `test that current plan item icon is set to ShieldLite for PRO_LITE account`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(accountType = AccountType.PRO_LITE)

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val menuItems = mapOf(10 to CurrentPlanItem)

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            assertThat(currentPlanItem?.icon).isEqualTo(IconPack.Medium.Thin.Outline.ShieldLite)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that current plan item icon is set to Shield01 for PRO_I account`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(accountType = AccountType.PRO_I)

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val menuItems = mapOf(10 to CurrentPlanItem)

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            assertThat(currentPlanItem?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield01)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that current plan item icon is set to Shield02 for PRO_II account`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(accountType = AccountType.PRO_II)

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val menuItems = mapOf(10 to CurrentPlanItem)

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            assertThat(currentPlanItem?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield02)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that current plan item icon is set to Shield03 for PRO_III account`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(accountType = AccountType.PRO_III)

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val menuItems = mapOf(10 to CurrentPlanItem)

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            assertThat(currentPlanItem?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield03)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that current plan item icon is set to Shield for FREE account`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(accountType = AccountType.FREE)

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val menuItems = mapOf(10 to CurrentPlanItem)

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            assertThat(currentPlanItem?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that current plan item icon is set to Shield for PRO_FLEXI account`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(accountType = AccountType.PRO_FLEXI)

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val menuItems = mapOf(10 to CurrentPlanItem)

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            assertThat(currentPlanItem?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that current plan item icon is set to Shield for BUSINESS account`() = runTest {
        stubDefaultDependencies()

        val accountDetail = createAccountDetail(accountType = AccountType.BUSINESS)

        monitorAccountDetailUseCase.stub {
            on { invoke() }.thenReturn(flowOf(accountDetail))
        }

        val menuItems = mapOf(10 to CurrentPlanItem)

        initUnderTest(menuItems = menuItems)

        underTest.uiState.test {
            val state = awaitItem()
            val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
            assertThat(currentPlanItem?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that current plan item icon is set to Shield when account type is null`() =
        runTest {
            stubDefaultDependencies()

            val accountDetail = createAccountDetail(levelDetail = null)

            monitorAccountDetailUseCase.stub {
                on { invoke() }.thenReturn(flowOf(accountDetail))
            }

            val menuItems = mapOf(10 to CurrentPlanItem)

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val state = awaitItem()
                val currentPlanItem = state.myAccountItems.itemFor(CurrentPlanItem)
                assertThat(currentPlanItem?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that current plan item icon updates when account type changes from FREE to PRO_I`() =
        runTest {
            stubDefaultDependencies()

            val accountDetailFlow =
                MutableStateFlow(createAccountDetail(accountType = AccountType.FREE))

            monitorAccountDetailUseCase.stub {
                on { invoke() }.thenReturn(accountDetailFlow)
            }

            val menuItems = mapOf(10 to CurrentPlanItem)

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val initialState = awaitItem()
                assertThat(initialState.myAccountItems.itemFor(CurrentPlanItem)?.icon).isEqualTo(CurrentPlanItem.icon)

                // Update account type to PRO_I
                accountDetailFlow.emit(createAccountDetail(accountType = AccountType.PRO_I))

                val updatedState = awaitItem()
                assertThat(updatedState.myAccountItems.itemFor(CurrentPlanItem)?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield01)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that current plan item icon updates when account type changes from PRO_II to PRO_III`() =
        runTest {
            stubDefaultDependencies()

            val accountDetailFlow =
                MutableStateFlow(createAccountDetail(accountType = AccountType.PRO_II))

            monitorAccountDetailUseCase.stub {
                on { invoke() }.thenReturn(accountDetailFlow)
            }

            val menuItems = mapOf(10 to CurrentPlanItem)

            initUnderTest(menuItems = menuItems)

            underTest.uiState.test {
                val initialState = awaitItem()
                assertThat(initialState.myAccountItems.itemFor(CurrentPlanItem)?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield02)

                // Update account type to PRO_III
                accountDetailFlow.emit(createAccountDetail(accountType = AccountType.PRO_III))

                val updatedState = awaitItem()
                assertThat(updatedState.myAccountItems.itemFor(CurrentPlanItem)?.icon).isEqualTo(IconPack.Medium.Thin.Outline.Shield03)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that no hidden section rows are added when the customisation flag is disabled`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(false)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(NavigationItemsPreference(orderedVisibleItemIds = listOf("drive")))
                )
            }
            val menuItems = mapOf(40 to AchievementsItem, 60 to DeviceCentreItem)

            initUnderTest(menuItems = menuItems, mainNavItems = createMainNavItems())

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems.map { it.destination })
                    .containsExactly(AchievementsItem.destination, DeviceCentreItem.destination)
                    .inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that a favourites row is added when the customisation flag is on with the default bar`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            val menuItems = mapOf(56 to MenuItemPlaceholder, 60 to DeviceCentreItem)

            val mainNavItems = createMainNavItems()
            initUnderTest(menuItems = menuItems, mainNavItems = mainNavItems)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems.map { it.destination })
                    .containsExactly(FavouritesTestNavKey, DeviceCentreItem.destination)
                    .inOrder()
                val favouritesRow = state.myAccountItems.first()
                assertThat(favouritesRow.destination).isEqualTo(FavouritesTestNavKey)
                assertThat(favouritesRow.title).isEqualTo(R.string.paste)
                assertThat(favouritesRow.analyticsEventIdentifier)
                    .isSameInstanceAs(
                        mainNavItems.single { it.id == "favourites" }.drawerAnalyticsEventIdentifier
                    )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that hidden section rows appear before the device centre row when the preference hides default items`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(
                        NavigationItemsPreference(
                            orderedVisibleItemIds = listOf("drive", "favourites")
                        )
                    )
                )
            }
            val menuItems = mapOf(
                40 to AchievementsItem,
                56 to MenuItemPlaceholder,
                60 to DeviceCentreItem,
            )

            initUnderTest(menuItems = menuItems, mainNavItems = createMainNavItems())

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems.map { it.destination }).containsExactly(
                    AchievementsItem.destination,
                    MediaTestNavKey,
                    DeviceCentreItem.destination,
                ).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that sections with static menu rows are not duplicated when hidden from the bar`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(
                        NavigationItemsPreference(
                            orderedVisibleItemIds = listOf("home", "drive", "media", "favourites")
                        )
                    )
                )
            }
            val mainNavItems = createMainNavItems() + setOf(
                createMainNavItem(
                    id = "offline",
                    destination = OfflineNavKey(),
                    preferredSlot = PreferredSlot.None,
                    label = R.string.selectAll,
                ),
                createMainNavItem(
                    id = "shares",
                    destination = SharesNavKey,
                    preferredSlot = PreferredSlot.None,
                    label = R.string.selectTextMode,
                ),
            )
            val menuItems = mapOf(50 to SharedItemsItem, 80 to OfflineFilesItem)

            initUnderTest(menuItems = menuItems, mainNavItems = mainNavItems)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems.map { it.destination })
                    .containsExactly(SharedItemsItem.destination, OfflineFilesItem.destination)
                    .inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that static menu rows are kept when monitoring hidden sections fails`() = runTest {
        stubDefaultDependencies()
        whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
            .thenThrow(RuntimeException("Feature flag error"))
        val menuItems = mapOf(60 to DeviceCentreItem)

        initUnderTest(menuItems = menuItems, mainNavItems = createMainNavItems())

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.myAccountItems.map { it.destination })
                .containsExactly(DeviceCentreItem.destination)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that many hidden section rows all precede the device centre row without displacing it`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(NavigationItemsPreference(orderedVisibleItemIds = listOf("drive")))
                )
            }
            val extraHiddenItems = (0 until 5).map { index ->
                createMainNavItem(
                    id = "extra$index",
                    destination = object : MainNavItemNavKey {},
                    preferredSlot = PreferredSlot.None,
                    label = R.string.ok,
                )
            }
            val menuItems = mapOf(56 to MenuItemPlaceholder, 60 to DeviceCentreItem)

            initUnderTest(
                menuItems = menuItems,
                mainNavItems = createMainNavItems() + extraHiddenItems,
            )

            underTest.uiState.test {
                val destinations = awaitItem().myAccountItems.map { it.destination }
                // media, favourites + 5 extras = 7 hidden rows, then Device Centre. With the
                // old fixed-key scheme the 4th hidden row onwards collided with key 60 and dropped
                // the Device Centre row.
                assertThat(destinations).hasSize(8)
                assertThat(destinations.last()).isEqualTo(DeviceCentreItem.destination)
                assertThat(destinations).containsAtLeast(
                    MediaTestNavKey,
                    FavouritesTestNavKey,
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that hidden section rows use the item's drawer analytics event identifier`() = runTest {
        stubDefaultDependencies()
        whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
            .thenReturn(true)
        monitorNavigationItemsPreferenceUseCase.stub {
            on { invoke() }.thenReturn(
                flowOf(NavigationItemsPreference(orderedVisibleItemIds = listOf("favourites")))
            )
        }
        val driveDrawerIdentifier = mock<NavigationEventIdentifier>()
        val mediaDrawerIdentifier = mock<NavigationEventIdentifier>()
        val mainNavItems = setOf(
            createMainNavItem(
                id = "home",
                destination = HomeTestNavKey,
                preferredSlot = PreferredSlot.First,
                label = R.string.ok,
            ),
            createMainNavItem(
                id = "drive",
                destination = DriveTestNavKey,
                preferredSlot = PreferredSlot.Ordered(1),
                label = R.string.cancel,
                drawerIdentifier = driveDrawerIdentifier,
            ),
            createMainNavItem(
                id = "media",
                destination = MediaTestNavKey,
                preferredSlot = PreferredSlot.Ordered(2),
                label = R.string.copy,
                drawerIdentifier = mediaDrawerIdentifier,
            ),
            createMainNavItem(
                id = "favourites",
                destination = FavouritesTestNavKey,
                preferredSlot = PreferredSlot.None,
                label = R.string.paste,
            ),
        )
        val menuItems = mapOf(56 to MenuItemPlaceholder)

        initUnderTest(menuItems = menuItems, mainNavItems = mainNavItems)

        underTest.uiState.test {
            val identifiersByDestination = awaitItem().myAccountItems
                .associate { it.destination to it.analyticsEventIdentifier }
            assertThat(identifiersByDestination).containsExactly(
                DriveTestNavKey, driveDrawerIdentifier,
                MediaTestNavKey, mediaDrawerIdentifier,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that hidden section rows keep the item's own event when no drawer identifier is defined`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(
                        NavigationItemsPreference(
                            orderedVisibleItemIds = listOf("home", "drive", "media", "favourites")
                        )
                    )
                )
            }
            val extraDestination = object : MainNavItemNavKey {}
            val extraItem = createMainNavItem(
                id = "extra",
                destination = extraDestination,
                preferredSlot = PreferredSlot.None,
                label = R.string.ok,
            )
            val menuItems = mapOf(56 to MenuItemPlaceholder)

            initUnderTest(
                menuItems = menuItems,
                mainNavItems = createMainNavItems() + extraItem,
            )

            underTest.uiState.test {
                val extraRow = awaitItem().myAccountItems
                    .single { it.destination == extraDestination }
                assertThat(extraRow.analyticsEventIdentifier)
                    .isSameInstanceAs(extraItem.analyticsEventIdentifier)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the static chat row is removed when the chat section is in the navigation bar`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(
                        NavigationItemsPreference(
                            orderedVisibleItemIds =
                                listOf("chat", "drive", "media")
                        )
                    )
                )
            }
            val mainNavItems = createMainNavItems() + createMainNavItem(
                id = "chat",
                destination = ChatListNavKey(),
                preferredSlot = PreferredSlot.None,
                label = R.string.selectAll,
            )
            val chatItem = createChatItem()
            val menuItems = mapOf(30 to chatItem, 56 to MenuItemPlaceholder, 60 to DeviceCentreItem)

            initUnderTest(menuItems = menuItems, mainNavItems = mainNavItems)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems.map { it.destination })
                    .containsExactly(FavouritesTestNavKey, DeviceCentreItem.destination)
                    .inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that only the static offline row is removed when the offline section is in the navigation bar`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(
                        NavigationItemsPreference(
                            orderedVisibleItemIds =
                                listOf("offline", "drive", "media")
                        )
                    )
                )
            }
            val mainNavItems = createMainNavItems() + setOf(
                createMainNavItem(
                    id = "offline",
                    destination = OfflineNavKey(),
                    preferredSlot = PreferredSlot.None,
                    label = R.string.selectAll,
                ),
                createMainNavItem(
                    id = "shares",
                    destination = SharesNavKey,
                    preferredSlot = PreferredSlot.None,
                    label = R.string.selectTextMode,
                ),
            )
            val menuItems = mapOf(
                50 to SharedItemsItem,
                56 to MenuItemPlaceholder,
                80 to OfflineFilesItem,
            )

            initUnderTest(menuItems = menuItems, mainNavItems = mainNavItems)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems.map { it.destination })
                    .containsExactly(SharedItemsItem.destination, FavouritesTestNavKey)
                    .inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that static rows are kept when the customisation flag is disabled and the preference holds their sections`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(false)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(
                        NavigationItemsPreference(orderedVisibleItemIds = listOf("offline", "drive"))
                    )
                )
            }
            val mainNavItems = createMainNavItems() + createMainNavItem(
                id = "offline",
                destination = OfflineNavKey(),
                preferredSlot = PreferredSlot.None,
                label = R.string.selectAll,
            )
            val menuItems = mapOf(50 to SharedItemsItem, 80 to OfflineFilesItem)

            initUnderTest(menuItems = menuItems, mainNavItems = mainNavItems)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems.map { it.destination })
                    .containsExactly(SharedItemsItem.destination, OfflineFilesItem.destination)
                    .inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that all static rows are kept when the customisation flag is on with the default bar`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            val mainNavItems = createMainNavItems() + setOf(
                createMainNavItem(
                    id = "offline",
                    destination = OfflineNavKey(),
                    preferredSlot = PreferredSlot.None,
                    label = R.string.selectAll,
                ),
                createMainNavItem(
                    id = "shares",
                    destination = SharesNavKey,
                    preferredSlot = PreferredSlot.None,
                    label = R.string.selectTextMode,
                ),
            )
            val menuItems = mapOf(
                50 to SharedItemsItem,
                56 to MenuItemPlaceholder,
                80 to OfflineFilesItem,
            )

            initUnderTest(menuItems = menuItems, mainNavItems = mainNavItems)

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.myAccountItems.map { it.destination }).containsExactly(
                    SharedItemsItem.destination,
                    FavouritesTestNavKey,
                    OfflineFilesItem.destination,
                ).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the pinned first section never gets a row when it is not in the saved preference`() =
        runTest {
            stubDefaultDependencies()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(
                    flowOf(NavigationItemsPreference(orderedVisibleItemIds = listOf("favourites")))
                )
            }
            val menuItems = mapOf(56 to MenuItemPlaceholder, 60 to DeviceCentreItem)

            initUnderTest(menuItems = menuItems, mainNavItems = createMainNavItems())

            underTest.uiState.test {
                assertThat(awaitItem().myAccountItems.map { it.destination })
                    .doesNotContain(HomeTestNavKey)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun createChatItem() = ChatItem(
        getNumUnreadChatsUseCase = mock { on { invoke() } doReturn emptyFlow() },
        monitorActiveCallUseCase = mock { on { invoke() } doReturn emptyFlow() },
    )

    private fun createMainNavItems(favouritesOfflineFeature: Feature? = null): Set<MainNavItem> = setOf(
        createMainNavItem(
            id = "home",
            destination = HomeTestNavKey,
            preferredSlot = PreferredSlot.First,
            label = R.string.ok,
        ),
        createMainNavItem(
            id = "drive",
            destination = DriveTestNavKey,
            preferredSlot = PreferredSlot.Ordered(1),
            label = R.string.cancel,
        ),
        createMainNavItem(
            id = "media",
            destination = MediaTestNavKey,
            preferredSlot = PreferredSlot.Ordered(2),
            label = R.string.copy,
        ),
        createMainNavItem(
            id = "favourites",
            destination = FavouritesTestNavKey,
            preferredSlot = PreferredSlot.None,
            label = R.string.paste,
            offlineFeature = favouritesOfflineFeature,
        ),
        createMainNavItem(
            id = "menu",
            destination = MenuTestNavKey,
            preferredSlot = PreferredSlot.Last,
            label = R.string.cut,
        ),
    )

    private fun createMainNavItem(
        id: String,
        destination: MainNavItemNavKey,
        preferredSlot: PreferredSlot,
        @StringRes label: Int,
        drawerIdentifier: NavigationEventIdentifier? = null,
        offlineFeature: Feature? = null,
    ): MainNavItem = object : MainNavItem {
        override val id: String = id
        override val destination: MainNavItemNavKey = destination
        override val screen: EntryProviderScope<NavKey>.(NavigationHandler, NavigationUiController, TransferHandler) -> Unit =
            { _, _, _ -> }
        override val icon = Icons.Default.Home
        override val selectedIcon = null
        override val badge = null
        override val label: Int = label
        override val preferredSlot: PreferredSlot = preferredSlot
        override val availableOffline: Boolean = false
        override val offlineFeature: Feature? = offlineFeature
        override val analyticsEventIdentifier: NavigationEventIdentifier = mock()
        override val drawerAnalyticsEventIdentifier: NavigationEventIdentifier
            get() = drawerIdentifier ?: analyticsEventIdentifier
    }

    private companion object {
        const val CAMPAIGN_ID = 90210L
        const val OTHER_CAMPAIGN_ID = 90211L
        const val HANDLE = "handle"
        const val USER_NAME = "Test User"
        const val USER_EMAIL = "test@example.com"
    }
}
