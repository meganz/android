package mega.privacy.android.feature.chat.meeting.onboarding.view

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.button.PrimaryLargeIconButton
import mega.android.core.ui.components.button.SecondaryLargeIconButton
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.profile.ExtraLargeProfilePicture
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.spacing.LocalSpacing
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.chat.ChatVideoUpdate
import mega.privacy.android.feature.chat.components.video.VideoFrame
import mega.privacy.android.feature.chat.components.video.VideoTextureView
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.consumed

/**
 * The content that the create, join and guest join meeting screens share: the local video preview
 * or the avatar, the microphone, camera and speaker buttons, and the button that starts or joins
 * the call. The screen supplies its own top app bar and the [fields] that it needs, for example the
 * meeting name or the guest name.
 *
 * The content requests the microphone and camera permissions. When the user opens the screen, it
 * requests the permissions that are missing, after the permission education if
 * [MeetingOnboardingUiState.Data.isPermissionsEducationRequired] is true. The microphone button,
 * the camera button and the primary button request their permission again if it is missing. When
 * the user has permanently denied a permission, a snackbar tells the user to allow it in Settings.
 *
 * A snackbar also tells the user when the call audio moves to another device without a tap on the
 * speaker button, for example when the user connects or disconnects a headset.
 *
 * @param uiState The state from the meeting onboarding view model.
 * @param localVideoFrames The frames of the local camera preview.
 * @param primaryActionText The text of the button that starts or joins the call.
 * @param onPrimaryActionClick Called when the user taps the primary button and the microphone
 * permission is granted.
 * @param onMicChange Called with the new microphone state. The microphone permission is granted
 * when the value is true.
 * @param onCameraChange Called with the new camera state. The camera permission is granted when
 * the value is true.
 * @param onSpeakerChange Called with true to route the call audio to the speaker, or with false to
 * route it to a headset or the earpiece.
 * @param onPermissionsEducationShown Called when the user closes the permission education.
 * @param onAudioOutputChangedEventConsumed Called when the content has shown the snackbar of
 * [MeetingOnboardingUiState.Data.audioOutputChangedEvent].
 * @param modifier [Modifier] for the content.
 * @param isPrimaryActionEnabled False to disable the primary button, for example while a field is
 * not valid.
 * @param fields The fields of the screen, shown between the preview and the buttons.
 */
@Composable
internal fun MeetingOnboardingContent(
    uiState: MeetingOnboardingUiState,
    localVideoFrames: Flow<ChatVideoUpdate>,
    primaryActionText: String,
    onPrimaryActionClick: () -> Unit,
    onMicChange: (Boolean) -> Unit,
    onCameraChange: (Boolean) -> Unit,
    onSpeakerChange: (Boolean) -> Unit,
    onPermissionsEducationShown: () -> Unit,
    onAudioOutputChangedEventConsumed: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimaryActionEnabled: Boolean = true,
    fields: @Composable ColumnScope.() -> Unit = {},
) {
    val data = uiState as? MeetingOnboardingUiState.Data
    val spacing = LocalSpacing.current
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val permissionDeniedMessage = stringResource(sharedR.string.meeting_required_permissions_warning)
    val requestPermission = rememberPermissionRequest(
        onPermanentlyDenied = {
            coroutineScope.launch {
                snackbarHostState?.showAutoDurationSnackbar(permissionDeniedMessage)
            }
        },
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(spacing.x16),
        verticalArrangement = Arrangement.spacedBy(spacing.x16),
    ) {
        MeetingPreview(
            isCameraEnabled = data?.isCameraEnabled == true,
            avatar = data?.avatar,
            localVideoFrames = localVideoFrames,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        fields()
        MeetingToggleButtons(
            data = data,
            onMicClick = { enable ->
                if (enable) {
                    requestPermission(Manifest.permission.RECORD_AUDIO) { onMicChange(true) }
                } else {
                    onMicChange(false)
                }
            },
            onCameraClick = { enable ->
                if (enable) {
                    requestPermission(Manifest.permission.CAMERA) { onCameraChange(true) }
                } else {
                    onCameraChange(false)
                }
            },
            onSpeakerChange = onSpeakerChange,
        )
        PrimaryFilledButton(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(MEETING_ONBOARDING_PRIMARY_BUTTON_TAG),
            text = primaryActionText,
            enabled = data != null && isPrimaryActionEnabled,
            onClick = {
                requestPermission(Manifest.permission.RECORD_AUDIO, onPrimaryActionClick)
            },
        )
    }

    if (data != null) {
        EntryPermissionsRequest(
            isPermissionsEducationRequired = data.isPermissionsEducationRequired,
            onPermissionsEducationShown = onPermissionsEducationShown,
        )
        val resources = LocalResources.current
        EventEffect(
            event = data.audioOutputChangedEvent,
            onConsumed = onAudioOutputChangedEventConsumed,
        ) { audioOutput ->
            val message = audioOutput.changedMessage() ?: return@EventEffect
            coroutineScope.launch {
                snackbarHostState?.showAutoDurationSnackbar(resources.getString(message))
            }
        }
    }
}

private fun MeetingAudioOutput.changedMessage() = when (this) {
    MeetingAudioOutput.Speaker -> sharedR.string.general_speaker_on
    MeetingAudioOutput.Earpiece -> sharedR.string.general_speaker_off
    MeetingAudioOutput.Headphones -> sharedR.string.general_headphone_on
    MeetingAudioOutput.Unavailable -> null
}

@Composable
private fun MeetingPreview(
    isCameraEnabled: Boolean,
    avatar: MeetingOnboardingAvatar?,
    localVideoFrames: Flow<ChatVideoUpdate>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(LocalSpacing.current.x8)),
        contentAlignment = Alignment.Center,
    ) {
        if (isCameraEnabled) {
            val frames = remember(localVideoFrames) {
                localVideoFrames.map { VideoFrame(it.width, it.height, it.byteBuffer) }
            }
            VideoTextureView(
                frames = frames,
                isMirrored = true,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(MEETING_ONBOARDING_VIDEO_PREVIEW_TAG),
            )
        } else {
            when (avatar) {
                is MeetingOnboardingAvatar.User -> ExtraLargeProfilePicture(
                    imageFile = avatar.imageFile,
                    name = avatar.name,
                    contentDescription = avatar.name,
                    avatarColor = avatar.color?.let(::Color) ?: Color.Unspecified,
                    modifier = Modifier.testTag(MEETING_ONBOARDING_AVATAR_TAG),
                )

                MeetingOnboardingAvatar.Guest -> Box(
                    modifier = Modifier.testTag(MEETING_ONBOARDING_AVATAR_TAG),
                    contentAlignment = Alignment.Center,
                ) {
                    ExtraLargeProfilePicture(
                        imageFile = null,
                        name = null,
                        contentDescription = null,
                    )
                    MegaIcon(
                        imageVector = IconPack.Medium.Thin.Outline.User,
                        tint = IconColor.OnColor,
                    )
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun MeetingToggleButtons(
    data: MeetingOnboardingUiState.Data?,
    onMicClick: (Boolean) -> Unit,
    onCameraClick: (Boolean) -> Unit,
    onSpeakerChange: (Boolean) -> Unit,
) {
    val isMicEnabled = data?.isMicEnabled == true
    val isCameraEnabled = data?.isCameraEnabled == true
    val audioOutput = data?.audioOutput ?: MeetingAudioOutput.Unavailable

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        MeetingToggleButton(
            isOn = isMicEnabled,
            icon = if (isMicEnabled) {
                IconPack.Medium.Thin.Outline.Mic
            } else {
                IconPack.Medium.Thin.Outline.MicOff
            },
            label = stringResource(sharedR.string.general_mic),
            isEnabled = data != null,
            onClick = { onMicClick(!isMicEnabled) },
            testTag = MEETING_ONBOARDING_MIC_BUTTON_TAG,
        )
        MeetingToggleButton(
            isOn = isCameraEnabled,
            icon = if (isCameraEnabled) {
                IconPack.Medium.Thin.Outline.Video
            } else {
                IconPack.Medium.Thin.Outline.VideoOff
            },
            label = stringResource(sharedR.string.general_camera),
            isEnabled = data != null,
            onClick = { onCameraClick(!isCameraEnabled) },
            testTag = MEETING_ONBOARDING_CAMERA_BUTTON_TAG,
        )
        MeetingToggleButton(
            isOn = audioOutput != MeetingAudioOutput.Earpiece,
            icon = when (audioOutput) {
                MeetingAudioOutput.Earpiece -> IconPack.Medium.Thin.Outline.VolumeOff
                MeetingAudioOutput.Headphones -> IconPack.Medium.Thin.Outline.Headphones
                MeetingAudioOutput.Speaker,
                MeetingAudioOutput.Unavailable,
                    -> IconPack.Medium.Thin.Outline.VolumeMax
            },
            label = stringResource(
                if (audioOutput == MeetingAudioOutput.Headphones) {
                    sharedR.string.general_headphone
                } else {
                    sharedR.string.general_speaker
                }
            ),
            isEnabled = audioOutput != MeetingAudioOutput.Unavailable,
            onClick = { onSpeakerChange(audioOutput != MeetingAudioOutput.Speaker) },
            testTag = MEETING_ONBOARDING_SPEAKER_BUTTON_TAG,
        )
    }
}

@Composable
private fun MeetingToggleButton(
    isOn: Boolean,
    icon: ImageVector,
    label: String,
    isEnabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.x8),
    ) {
        val buttonModifier = Modifier
            .testTag(testTag)
            .semantics { toggleableState = ToggleableState(isOn) }
        if (isOn) {
            SecondaryLargeIconButton(
                icon = rememberVectorPainter(icon),
                onClick = onClick,
                modifier = buttonModifier,
                enabled = isEnabled,
                contentDescription = label,
            )
        } else {
            PrimaryLargeIconButton(
                icon = rememberVectorPainter(icon),
                onClick = onClick,
                modifier = buttonModifier,
                enabled = isEnabled,
                contentDescription = label,
            )
        }
        MegaText(
            text = label,
            textColor = TextColor.Secondary,
            style = AppTheme.typography.bodySmall,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * Requests the microphone and camera permissions that are missing once, when the user opens the
 * screen. The permission education shows first when it is required.
 */
@Composable
private fun EntryPermissionsRequest(
    isPermissionsEducationRequired: Boolean,
    onPermissionsEducationShown: () -> Unit,
) {
    val context = LocalContext.current
    var isRequested by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}
    if (isRequested) return

    val missingPermissions = remember(context) {
        meetingPermissions.filterNot { context.isGranted(it) }
    }
    if (missingPermissions.isNotEmpty() && isPermissionsEducationRequired) {
        BasicDialog(
            modifier = Modifier.testTag(MEETING_ONBOARDING_PERMISSIONS_EDUCATION_TAG),
            title = stringResource(sharedR.string.meeting_permission_info),
            description = stringResource(sharedR.string.meeting_permission_info_message),
            positiveButtonText = stringResource(sharedR.string.button_permission_info),
            onPositiveButtonClicked = {
                onPermissionsEducationShown()
                isRequested = true
                launcher.launch(missingPermissions.toTypedArray())
            },
            dismissOnClickOutside = false,
            dismissOnBackPress = false,
        )
    } else {
        LaunchedEffect(Unit) {
            isRequested = true
            if (missingPermissions.isNotEmpty()) {
                launcher.launch(missingPermissions.toTypedArray())
            }
        }
    }
}

/**
 * Returns a function that runs an action when a permission is granted. If the permission is
 * missing, the function requests it and runs the action after the user grants it.
 */
@Composable
private fun rememberPermissionRequest(
    onPermanentlyDenied: () -> Unit,
): (permission: String, onGranted: () -> Unit) -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var pendingRequest by remember { mutableStateOf<PendingPermissionRequest?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val request = pendingRequest ?: return@rememberLauncherForActivityResult
        pendingRequest = null
        when {
            isGranted -> request.onGranted()
            activity?.isPermanentlyDenied(request.permission) == true -> onPermanentlyDenied()
        }
    }
    return { permission, onGranted ->
        if (context.isGranted(permission)) {
            onGranted()
        } else {
            pendingRequest = PendingPermissionRequest(permission, onGranted)
            launcher.launch(permission)
        }
    }
}

private class PendingPermissionRequest(
    val permission: String,
    val onGranted: () -> Unit,
)

private val meetingPermissions = listOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)

private fun Context.isGranted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/**
 * True when the system no longer shows the permission dialog. The function is only valid after a
 * request was denied, because before the first request the rationale flag is also false.
 */
private fun Activity.isPermanentlyDenied(permission: String) =
    !ActivityCompat.shouldShowRequestPermissionRationale(this, permission)

internal const val MEETING_ONBOARDING_VIDEO_PREVIEW_TAG = "meeting_onboarding:video_preview"
internal const val MEETING_ONBOARDING_AVATAR_TAG = "meeting_onboarding:avatar"
internal const val MEETING_ONBOARDING_MIC_BUTTON_TAG = "meeting_onboarding:mic_button"
internal const val MEETING_ONBOARDING_CAMERA_BUTTON_TAG = "meeting_onboarding:camera_button"
internal const val MEETING_ONBOARDING_SPEAKER_BUTTON_TAG = "meeting_onboarding:speaker_button"
internal const val MEETING_ONBOARDING_PRIMARY_BUTTON_TAG = "meeting_onboarding:primary_button"
internal const val MEETING_ONBOARDING_PERMISSIONS_EDUCATION_TAG =
    "meeting_onboarding:permissions_education"

@CombinedThemePreviews
@Composable
private fun MeetingOnboardingContentPreview() {
    AndroidThemeForPreviews {
        MeetingOnboardingContent(
            uiState = MeetingOnboardingUiState.Data(
                isMicEnabled = true,
                isCameraEnabled = false,
                audioOutput = MeetingAudioOutput.Speaker,
                avatar = MeetingOnboardingAvatar.User(
                    imageFile = null,
                    name = "Jane Doe",
                    color = null,
                ),
                isPermissionsEducationRequired = false,
                enterCallEvent = consumed(),
                audioOutputChangedEvent = consumed(),
            ),
            localVideoFrames = emptyFlow(),
            primaryActionText = "Start meeting",
            onPrimaryActionClick = {},
            onMicChange = {},
            onCameraChange = {},
            onSpeakerChange = {},
            onPermissionsEducationShown = {},
            onAudioOutputChangedEventConsumed = {},
        )
    }
}
