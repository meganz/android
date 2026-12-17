package mega.privacy.android.app.presentation.meeting.chat.view

import mega.privacy.android.shared.resources.R as sharedR
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.R
import mega.privacy.android.app.main.megachat.MapsActivity
import mega.privacy.android.app.presentation.meeting.chat.view.dialog.TEST_TAG_ENABLE_GEOLOCATION_DIALOG
import mega.privacy.android.app.presentation.meeting.chat.view.navigation.INVALID_LOCATION_MESSAGE_ID
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ChatLocationViewTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onEnableGeolocation = mock<() -> Unit>()
    private val onSendLocationMessage = mock<(Intent?) -> Unit>()
    private val onDismissView = mock<() -> Unit>()
    private val onLocationPermissionMissing = mock<() -> Unit>()

    @Test
    fun `test that view is shown`() {
        initComposeRule()
        composeRule.onNodeWithTag(CHAT_LOCATION_VIEW_TAG).assertExists()
    }

    @Test
    fun `test that geolocation dialog does not show if geolocation is enabled`() {
        initComposeRule(isGeolocationEnabled = true)
        composeRule.onNodeWithTag(TEST_TAG_ENABLE_GEOLOCATION_DIALOG).assertDoesNotExist()
    }

    @Test
    fun `test that enable geolocation dialog shows when geolocation is not enabled`() =
        runTest {
            initComposeRule(isGeolocationEnabled = false)
            composeRule.awaitIdle()
            composeRule.onNodeWithTag(TEST_TAG_ENABLE_GEOLOCATION_DIALOG).assertIsDisplayed()
        }

    @Test
    fun `test that view reports the missing permission and is dismissed when location permission is not granted`() {
        initComposeRule(isLocationPermissionGranted = false)
        composeRule.waitForIdle()

        verify(onLocationPermissionMissing).invoke()
        verify(onDismissView).invoke()
        composeRule.onNodeWithTag(TEST_TAG_ENABLE_GEOLOCATION_DIALOG).assertDoesNotExist()
    }

    @Test
    fun `test that view does not report a missing permission when location permission is granted`() {
        initComposeRule(isLocationPermissionGranted = true)
        composeRule.waitForIdle()

        verify(onLocationPermissionMissing, never()).invoke()
    }

    @Test
    fun `test that view requests precise location when it is missing and can be requested`() {
        initComposeRule(isLocationPermissionGranted = false, isPreciseLocationRequestable = true)
        composeRule.waitForIdle()

        assertThat(
            shadowOf(composeRule.activity).lastRequestedPermission?.requestedPermissions?.toList()
        ).containsExactly(Manifest.permission.ACCESS_FINE_LOCATION)
        verify(onLocationPermissionMissing, never()).invoke()
        verify(onDismissView, never()).invoke()
    }

    @Test
    fun `test that view opens the location picker when precise location is granted from the request`() {
        initComposeRule(isLocationPermissionGranted = false, isPreciseLocationRequestable = true)
        composeRule.waitForIdle()

        grantLocationAndRespond(PackageManager.PERMISSION_GRANTED)

        assertThat(shadowOf(composeRule.activity).nextStartedActivityForResult).isNotNull()
        verify(onLocationPermissionMissing, never()).invoke()
        verify(onDismissView, never()).invoke()
    }

    @Test
    fun `test that view opens the location picker to edit the message when a message id is set`() {
        val msgId = 123L
        initComposeRule(msgId = msgId)
        composeRule.waitForIdle()

        val intent = shadowOf(composeRule.activity).nextStartedActivityForResult.intent
        assertThat(intent.getBooleanExtra(MapsActivity.EDITING_MESSAGE, false)).isTrue()
        assertThat(intent.getLongExtra(MapsActivity.MSG_ID, INVALID_LOCATION_MESSAGE_ID))
            .isEqualTo(msgId)
    }

    @Test
    fun `test that view reports the missing permission and is dismissed when the location request is denied`() {
        initComposeRule(isLocationPermissionGranted = false, isPreciseLocationRequestable = true)
        composeRule.waitForIdle()

        respondToLocationRequest(PackageManager.PERMISSION_DENIED)

        verify(onLocationPermissionMissing).invoke()
        verify(onDismissView).invoke()
    }

    @Test
    fun `test that view does not request precise location when it cannot be requested`() {
        initComposeRule(isLocationPermissionGranted = false, isPreciseLocationRequestable = false)
        composeRule.waitForIdle()

        assertThat(shadowOf(composeRule.activity).lastRequestedPermission).isNull()
    }

    @Test
    fun `test that view reports the missing permission when location permission is revoked while the app is in background`() {
        initComposeRule(isGeolocationEnabled = false, isLocationPermissionGranted = true)
        composeRule.onNodeWithTag(TEST_TAG_ENABLE_GEOLOCATION_DIALOG).assertIsDisplayed()

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        shadowOf(composeRule.activity.application)
            .denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()

        verify(onLocationPermissionMissing).invoke()
        verify(onDismissView).invoke()
    }

    @Test
    fun `test that enable geolocation dialog does not dismiss the view when continue is clicked`() {
        initComposeRule(isGeolocationEnabled = false)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.button_continue))
            .performClick()
        composeRule.waitForIdle()

        verify(onEnableGeolocation).invoke()
        verify(onDismissView, never()).invoke()
    }

    @Test
    fun `test that enable geolocation dialog dismisses the view when cancel is clicked`() {
        initComposeRule(isGeolocationEnabled = false)
        composeRule.onNodeWithText(
            composeRule.activity.getString(sharedR.string.general_dialog_cancel_button)
        ).performClick()
        composeRule.waitForIdle()

        verify(onDismissView).invoke()
    }

    private fun grantLocationAndRespond(vararg results: Int) {
        shadowOf(composeRule.activity.application)
            .grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        respondToLocationRequest(*results)
    }

    private fun respondToLocationRequest(vararg results: Int) {
        val request = shadowOf(composeRule.activity).lastRequestedPermission
        composeRule.runOnUiThread {
            composeRule.activity.onRequestPermissionsResult(
                request.requestCode,
                request.requestedPermissions,
                results,
            )
        }
        composeRule.waitForIdle()
    }

    private fun initComposeRule(
        isGeolocationEnabled: Boolean = true,
        isLocationPermissionGranted: Boolean = true,
        isPreciseLocationRequestable: Boolean = false,
        msgId: Long = INVALID_LOCATION_MESSAGE_ID,
    ) {
        val application = shadowOf(composeRule.activity.application)
        if (isLocationPermissionGranted) {
            application.grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            application.denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        composeRule.setContent {
            ChatLocationView(
                isGeolocationEnabled = isGeolocationEnabled,
                onEnableGeolocation = onEnableGeolocation,
                onSendLocationMessage = onSendLocationMessage,
                onDismissView = onDismissView,
                onLocationPermissionMissing = onLocationPermissionMissing,
                msgId = msgId,
                isPreciseLocationRequestable = isPreciseLocationRequestable,
            )
        }
    }
}
