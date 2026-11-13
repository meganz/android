package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import android.annotation.SuppressLint
import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.RadioButton
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowSettingViewModel
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowSettingViewState
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed
import mega.privacy.android.legacy.core.ui.controls.controlssliders.LabelledSwitch
import mega.privacy.android.legacy.core.ui.controls.dialogs.MegaDialog
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.theme.accent_050
import mega.privacy.android.shared.original.core.ui.theme.accent_900
import mega.privacy.android.shared.original.core.ui.theme.black
import mega.privacy.android.shared.original.core.ui.theme.button
import mega.privacy.android.shared.original.core.ui.theme.grey_alpha_012
import mega.privacy.android.shared.original.core.ui.theme.grey_alpha_054
import mega.privacy.android.shared.original.core.ui.theme.grey_alpha_087
import mega.privacy.android.shared.original.core.ui.theme.white
import mega.privacy.android.shared.original.core.ui.theme.white_alpha_012
import mega.privacy.android.shared.original.core.ui.theme.white_alpha_054
import mega.privacy.android.shared.original.core.ui.theme.white_alpha_087
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SlideshowSettingOrderNewestButtonEvent
import mega.privacy.mobile.analytics.event.SlideshowSettingOrderOldestButtonEvent
import mega.privacy.mobile.analytics.event.SlideshowSettingOrderShuffleButtonEvent
import mega.privacy.mobile.analytics.event.SlideshowSettingRepeatOffButtonEvent
import mega.privacy.mobile.analytics.event.SlideshowSettingRepeatOnButtonEvent
import mega.privacy.mobile.analytics.event.SlideshowSettingSpeedFastButtonEvent
import mega.privacy.mobile.analytics.event.SlideshowSettingSpeedNormalButtonEvent
import mega.privacy.mobile.analytics.event.SlideshowSettingSpeedSlowButtonEvent

@SuppressLint("UnusedMaterialScaffoldPaddingParameter")
@Composable
fun SlideshowSettingsView(
    slideshowSettingViewModel: SlideshowSettingViewModel,
    topPadding: Dp = 100.dp,
) {
    val state by slideshowSettingViewModel.state.collectAsStateWithLifecycle()
    SlideshowSettingsContent(
        state = state,
        onSpeedSelected = slideshowSettingViewModel::saveSpeedSetting,
        onOrderSelected = slideshowSettingViewModel::saveOrderSetting,
        onRepeatChanged = slideshowSettingViewModel::saveRepeatSetting,
        onVideosChanged = slideshowSettingViewModel::saveVideosSetting,
        onVideoSoundChanged = slideshowSettingViewModel::saveVideoSoundSetting,
        topPadding = topPadding,
    )
}

@Composable
internal fun SlideshowSettingsContent(
    state: SlideshowSettingViewState,
    onSpeedSelected: (SlideshowSpeed) -> Unit,
    onOrderSelected: (SlideshowOrder) -> Unit,
    onRepeatChanged: (Boolean) -> Unit,
    onVideosChanged: (Boolean) -> Unit,
    onVideoSoundChanged: (Boolean) -> Unit,
    topPadding: Dp = 100.dp,
) {
    val isLight = MaterialTheme.colors.isLight
    val settingsTitleFontSize = 16.sp
    val settingsSubtitleFontSize = 14.sp
    val settingsTitleColour = black.takeIf { isLight } ?: white
    val settingsSubtitleColour = grey_alpha_054.takeIf { isLight } ?: white_alpha_054
    val settingsDividerColour = grey_alpha_012.takeIf { isLight } ?: white_alpha_012

    var openSpeedDialog by rememberSaveable { mutableStateOf(false) }
    var openOrderDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = topPadding)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(all = 16.dp)
                .clickable { openSpeedDialog = true },
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = stringResource(id = R.string.slideshow_setting_speed),
                fontSize = settingsTitleFontSize,
                color = settingsTitleColour,
            )
            Text(
                text = state.speed?.displayName().orEmpty(),
                color = settingsSubtitleColour,
                fontSize = settingsSubtitleFontSize
            )
        }

        Divider(color = settingsDividerColour, thickness = 1.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(all = 16.dp)
                .clickable { openOrderDialog = true },
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = stringResource(id = R.string.slideshow_settings_order),
                fontSize = settingsTitleFontSize,
                color = settingsTitleColour,
            )
            Text(
                text = state.order?.displayName().orEmpty(),
                color = settingsSubtitleColour,
                fontSize = settingsSubtitleFontSize
            )
        }

        Divider(color = settingsDividerColour, thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LabelledSwitch(
                label = stringResource(R.string.slideshow_setting_repeat),
                checked = state.repeat,
                onCheckChanged = {
                    slideshowRepeatAnalytics(!state.repeat)
                    onRepeatChanged(!state.repeat)
                },
                modifier = Modifier
                    .fillMaxWidth(),
            )
        }

        Divider(color = settingsDividerColour, thickness = 1.dp)

        if (state.isVideoPlaybackFeatureEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag(SLIDESHOW_SETTINGS_VIDEOS_TAG),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LabelledSwitch(
                    label = stringResource(sharedR.string.media_videos_tab_title),
                    checked = state.videos,
                    onCheckChanged = { onVideosChanged(!state.videos) },
                    modifier = Modifier
                        .fillMaxWidth(),
                )
            }

            Divider(color = settingsDividerColour, thickness = 1.dp)

            if (state.videos) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag(SLIDESHOW_SETTINGS_VIDEO_SOUND_TAG),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LabelledSwitch(
                        label = VIDEO_SOUND_LABEL,
                        checked = state.videoSound,
                        onCheckChanged = { onVideoSoundChanged(!state.videoSound) },
                        modifier = Modifier
                            .fillMaxWidth(),
                    )
                }

                Divider(color = settingsDividerColour, thickness = 1.dp)
            }
        }

        if (openSpeedDialog) {
            SlideshowSpeedDialog(
                onDialogDismissed = { openSpeedDialog = false },
                options = SlideshowSpeed.values(),
                selectedOption = state.speed ?: SlideshowSpeed.Normal,
            ) {
                slideshowSpeedAnalytics(it)
                onSpeedSelected(it)
            }
        }

        if (openOrderDialog) {
            SlideshowOrderDialog(
                onDialogDismissed = { openOrderDialog = false },
                options = SlideshowOrder.values(),
                selectedOption = state.order ?: SlideshowOrder.Shuffle,
            ) {
                slideshowOrderAnalytics(it)
                onOrderSelected(it)
            }
        }
    }
}

@Composable
private fun SlideshowSpeedDialog(
    onDialogDismissed: () -> Unit = {},
    options: Array<SlideshowSpeed> = arrayOf(),
    selectedOption: SlideshowSpeed? = null,
    onOptionSelected: (SlideshowSpeed) -> Unit = {},
) {
    val isLight = MaterialTheme.colors.isLight

    MegaDialog(
        titleString = stringResource(id = R.string.slideshow_setting_speed),
        fontWeight = FontWeight(500),
        onDismissRequest = onDialogDismissed,
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDialogDismissed,
            ) {
                Text(
                    text = stringResource(id = sharedR.string.general_dialog_cancel_button),
                    style = button,
                    color = accent_900.takeIf { isLight } ?: accent_050
                )
            }
        },
        body = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.size(12.dp))
                options.forEach { option ->
                    val isSelected = option == selectedOption
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onOptionSelected(option)
                                onDialogDismissed()
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                        )
                        Spacer(modifier = Modifier.size(16.dp))
                        Text(
                            text = option.displayName(),
                            color = if (isLight) {
                                grey_alpha_087.takeIf { isSelected } ?: grey_alpha_054
                            } else {
                                white_alpha_087.takeIf { isSelected } ?: white_alpha_054
                            },
                            style = MaterialTheme.typography.body1,
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun SlideshowOrderDialog(
    onDialogDismissed: () -> Unit = {},
    options: Array<SlideshowOrder> = arrayOf(),
    selectedOption: SlideshowOrder? = null,
    onOptionSelected: (SlideshowOrder) -> Unit = {},
) {
    val isLight = MaterialTheme.colors.isLight

    MegaDialog(
        titleString = stringResource(id = R.string.slideshow_settings_order),
        onDismissRequest = onDialogDismissed,
        fontWeight = FontWeight(500),
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDialogDismissed,
            ) {
                Text(
                    text = stringResource(id = sharedR.string.general_dialog_cancel_button),
                    style = button,
                    color = accent_900.takeIf { isLight } ?: accent_050
                )
            }
        },
        body = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.size(12.dp))
                options.forEach { option ->
                    val isSelected = option == selectedOption
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onOptionSelected(option)
                                onDialogDismissed()
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                        )
                        Spacer(modifier = Modifier.size(16.dp))
                        Text(
                            text = option.displayName(),
                            color = if (isLight) {
                                grey_alpha_087.takeIf { isSelected } ?: grey_alpha_054
                            } else {
                                white_alpha_087.takeIf { isSelected } ?: white_alpha_054
                            },
                            style = MaterialTheme.typography.body1,
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun SlideshowOrder.displayName(): String = when (this) {
    SlideshowOrder.Shuffle -> stringResource(id = R.string.slideshow_order_shuffle)
    SlideshowOrder.Newest -> stringResource(id = R.string.sortby_date_newest)
    SlideshowOrder.Oldest -> stringResource(id = R.string.sortby_date_oldest)
}

@Composable
private fun SlideshowSpeed.displayName(): String = when (this) {
    SlideshowSpeed.Slow -> stringResource(id = R.string.slideshow_speed_slow)
    SlideshowSpeed.Normal -> stringResource(id = R.string.slideshow_speed_normal)
    SlideshowSpeed.Fast -> stringResource(id = R.string.slideshow_speed_fast)
}

@SuppressLint("UnusedMaterialScaffoldPaddingParameter")
@Preview(
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "DarkPreviewSlideshowSettings"
)
@Preview
@Composable
fun PreviewSlideshowSettingsView() {
    OriginalTheme(isSystemInDarkTheme()) {
        Scaffold {
            SlideshowSettingsContent(
                state = SlideshowSettingViewState(
                    order = SlideshowOrder.Shuffle,
                    speed = SlideshowSpeed.Normal,
                    videos = true,
                    isVideoPlaybackFeatureEnabled = true,
                ),
                onSpeedSelected = {},
                onOrderSelected = {},
                onRepeatChanged = {},
                onVideosChanged = {},
                onVideoSoundChanged = {},
            )
        }
    }
}

private fun slideshowSpeedAnalytics(speed: SlideshowSpeed) {
    when (speed) {
        SlideshowSpeed.Slow -> Analytics.tracker.trackEvent(
            SlideshowSettingSpeedSlowButtonEvent
        )

        SlideshowSpeed.Normal -> Analytics.tracker.trackEvent(
            SlideshowSettingSpeedNormalButtonEvent
        )

        SlideshowSpeed.Fast -> Analytics.tracker.trackEvent(
            SlideshowSettingSpeedFastButtonEvent
        )
    }
}

private fun slideshowOrderAnalytics(order: SlideshowOrder) {
    when (order) {
        SlideshowOrder.Newest -> Analytics.tracker.trackEvent(
            SlideshowSettingOrderNewestButtonEvent
        )

        SlideshowOrder.Oldest -> Analytics.tracker.trackEvent(
            SlideshowSettingOrderOldestButtonEvent
        )

        SlideshowOrder.Shuffle -> Analytics.tracker.trackEvent(
            SlideshowSettingOrderShuffleButtonEvent
        )
    }
}

private fun slideshowRepeatAnalytics(repeat: Boolean) {
    if (repeat) Analytics.tracker.trackEvent(SlideshowSettingRepeatOnButtonEvent)
    else Analytics.tracker.trackEvent(SlideshowSettingRepeatOffButtonEvent)
}

internal const val SLIDESHOW_SETTINGS_VIDEOS_TAG = "slideshow_settings:videos"
internal const val SLIDESHOW_SETTINGS_VIDEO_SOUND_TAG = "slideshow_settings:video_sound"

// TODO Replace with a string resource once the product team confirms the label
internal const val VIDEO_SOUND_LABEL = "Video sound"
