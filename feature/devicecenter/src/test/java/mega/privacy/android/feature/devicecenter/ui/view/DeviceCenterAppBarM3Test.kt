package mega.privacy.android.feature.devicecenter.ui.view

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.devicecenter.ui.model.DeviceCenterUiState
import mega.privacy.android.feature.devicecenter.ui.model.DeviceUINode
import mega.privacy.android.feature.devicecenter.ui.model.OwnDeviceUINode
import mega.privacy.android.feature.devicecenter.ui.model.icon.DeviceIconType
import mega.privacy.android.feature.devicecenter.ui.model.status.DeviceCenterUINodeStatus
import mega.privacy.android.navigation.contract.state.LocalTopLevelNavKeyClass
import mega.privacy.android.navigation.destination.DeviceCenterNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.reflect.KClass

@RunWith(AndroidJUnit4::class)
class DeviceCenterAppBarM3Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val ownDevice = OwnDeviceUINode(
        id = "1234-5678",
        name = "Own Device",
        icon = DeviceIconType.Android,
        status = DeviceCenterUINodeStatus.UpToDate,
        folders = emptyList(),
    )

    @Test
    fun `test that no back button is shown at the device list when device centre is the navigation bar destination`() {
        setupComposeContent(topLevelNavKeyClass = DeviceCenterNavKey::class)

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON_CONTENT_DESCRIPTION)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a back button is shown for a selected device when device centre is the navigation bar destination`() {
        setupComposeContent(
            topLevelNavKeyClass = DeviceCenterNavKey::class,
            selectedDevice = ownDevice,
        )

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON_CONTENT_DESCRIPTION)
            .assertIsDisplayed()
    }

    @Test
    fun `test that a back button is shown at the device list when hosted outside the main navigation display`() {
        setupComposeContent(topLevelNavKeyClass = null)

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON_CONTENT_DESCRIPTION)
            .assertIsDisplayed()
    }

    @Test
    fun `test that a back button is shown at the device list when pushed on another navigation bar section`() {
        setupComposeContent(topLevelNavKeyClass = OtherSectionNavKey::class)

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON_CONTENT_DESCRIPTION)
            .assertIsDisplayed()
    }

    private fun setupComposeContent(
        topLevelNavKeyClass: KClass<out NavKey>?,
        selectedDevice: DeviceUINode? = null,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalTopLevelNavKeyClass provides topLevelNavKeyClass) {
                AndroidThemeForPreviews {
                    DeviceCenterAppBarM3(
                        uiState = DeviceCenterUiState(
                            devices = listOf(ownDevice),
                            isInitialLoadingFinished = true,
                            selectedDevice = selectedDevice,
                        ),
                        selectedDevice = selectedDevice,
                        isSearchMode = false,
                        onBackPressed = {},
                        onActionPressed = {},
                        onSearchQueryChanged = {},
                        onSearchModeChanged = {},
                    )
                }
            }
        }
    }

    private data object OtherSectionNavKey : NavKey

    private companion object {
        const val NAVIGATION_ICON_CONTENT_DESCRIPTION = "Navigation Icon"
    }
}
