package mega.privacy.android.feature.chat.location.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.LargeSpinnerIndicator
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.domain.entity.location.LocationAddress
import mega.privacy.android.feature.chat.location.model.ChatLocationPickerUiState
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The texts of the chat location picker that the caller supplies.
 *
 * @property title Title of the screen and of the dialog that asks the user to accept the maps
 * provider.
 * @property editTitle Title that replaces [title] when the user changes the location of a
 * location message.
 * @property geolocationExplanation Message that tells the user that a third party maps provider
 * shows the location.
 * @property sendCurrentLocation Label of the option that sends the location of the device.
 * @property sendSelectedLocation Label of the option that sends the place at the centre of the
 * map.
 * @property locationDisabledTitle Title of the dialog that shows when the location of the device
 * is off.
 * @property locationDisabledMessage Message of the dialog that offers to open the location
 * settings.
 */
@Immutable
data class ChatLocationPickerTexts(
    val title: String,
    val editTitle: String,
    val geolocationExplanation: String,
    val sendCurrentLocation: String,
    val sendSelectedLocation: String,
    val locationDisabledTitle: String,
    val locationDisabledMessage: String,
)

/**
 * The screen where the user selects a location to send in a chat: the map with a pin at its
 * centre, the location of the device and the place at the pin.
 *
 * Before the map shows, the user must accept that a third party maps provider shows it.
 *
 * @param uiState State of the picker.
 * @param texts Texts that the caller supplies.
 * @param isLocationServiceEnabled False when the location of the device is off, so that the
 * screen offers to open the location settings.
 * @param isSending True while the picker prepares the location to send.
 * @param isEditing True when the user changes the location of a location message.
 * @param onBack Leaves the picker.
 * @param onEnableGeolocation Accepts the maps provider.
 * @param onOpenLocationSettings Opens the location settings of the device.
 * @param onSendLocation Sends a place.
 * @param map The map, above the panel with the places. The pin shows over it. It receives the
 * padding that the map must keep free of its controls and its logo, because the system bars cover
 * that area. The map must centre its camera inside this padding, because the pin is at that
 * centre.
 */
@Composable
internal fun ChatLocationPickerScreen(
    uiState: ChatLocationPickerUiState,
    texts: ChatLocationPickerTexts,
    isLocationServiceEnabled: Boolean,
    isSending: Boolean,
    isEditing: Boolean,
    onBack: () -> Unit,
    onEnableGeolocation: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onSendLocation: (LocationAddress) -> Unit,
    modifier: Modifier = Modifier,
    map: @Composable BoxScope.(contentPadding: PaddingValues) -> Unit,
) {
    val data = uiState as? ChatLocationPickerUiState.Data
    var isLocationDisabledDialogDismissed by rememberSaveable { mutableStateOf(false) }
    val title = if (isEditing) texts.editTitle else texts.title

    MegaScaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(CHAT_LOCATION_PICKER_TAG),
        topBar = {
            MegaTopAppBar(
                navigationType = AppBarNavigationType.Back(onBack),
                title = title,
            )
        },
        // The map must reach the edges of the screen below the top bar. The panel with the places
        // keeps its content inside the system bars.
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                data == null -> LargeSpinnerIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag(CHAT_LOCATION_PICKER_LOADING_TAG),
                )

                !data.isGeolocationEnabled -> BasicDialog(
                    modifier = Modifier.testTag(CHAT_LOCATION_PICKER_GEOLOCATION_DIALOG_TAG),
                    title = title,
                    description = texts.geolocationExplanation,
                    positiveButtonText = stringResource(sharedR.string.button_continue),
                    negativeButtonText = stringResource(
                        sharedR.string.general_dialog_cancel_button
                    ),
                    onPositiveButtonClicked = onEnableGeolocation,
                    onNegativeButtonClicked = onBack,
                    onDismiss = onBack,
                )

                else -> {
                    ChatLocationPickerContent(
                        data = data,
                        texts = texts,
                        onSendLocation = onSendLocation,
                        map = map,
                    )
                    if (!isLocationServiceEnabled && !isLocationDisabledDialogDismissed) {
                        BasicDialog(
                            modifier = Modifier.testTag(
                                CHAT_LOCATION_PICKER_LOCATION_DISABLED_DIALOG_TAG
                            ),
                            title = texts.locationDisabledTitle,
                            description = texts.locationDisabledMessage,
                            positiveButtonText = stringResource(sharedR.string.general_ok),
                            negativeButtonText = stringResource(
                                sharedR.string.general_dialog_cancel_button
                            ),
                            onPositiveButtonClicked = {
                                isLocationDisabledDialogDismissed = true
                                onOpenLocationSettings()
                            },
                            onNegativeButtonClicked = { isLocationDisabledDialogDismissed = true },
                            onDismiss = { isLocationDisabledDialogDismissed = true },
                        )
                    }
                }
            }
            if (isSending) {
                BoxSurface(
                    surfaceColor = SurfaceColor.SurfaceTransparent,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(CHAT_LOCATION_PICKER_SENDING_TAG),
                ) {
                    LargeSpinnerIndicator(modifier = Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

@Composable
private fun ChatLocationPickerContent(
    data: ChatLocationPickerUiState.Data,
    texts: ChatLocationPickerTexts,
    onSendLocation: (LocationAddress) -> Unit,
    map: @Composable BoxScope.(contentPadding: PaddingValues) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val sideInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val mapPadding = PaddingValues(
        start = sideInsets.calculateStartPadding(layoutDirection),
        end = sideInsets.calculateEndPadding(layoutDirection),
    )
    // The panel is below the map and not over it, so that the panel does not cover the logo of
    // the maps provider and the pin stays at the centre of the visible map.
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            map(mapPadding)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(mapPadding),
            ) {
                // The tip of the pin must be at the centre of the map, so the icon moves up by
                // half its height.
                MegaIcon(
                    painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.MapPin),
                    tint = IconColor.Brand,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = -PIN_SIZE / 2)
                        .size(PIN_SIZE)
                        .testTag(CHAT_LOCATION_PICKER_PIN_TAG),
                )
            }
        }
        ColumnSurface(
            surfaceColor = SurfaceColor.Surface1,
            modifier = Modifier.fillMaxWidth(),
        ) {
            // The background of the panel must reach the bottom edge of the screen, so the
            // insets are a padding inside the panel.
            Column(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                ),
            ) {
                data.currentLocation?.let { place ->
                    LocationOption(
                        title = texts.sendCurrentLocation,
                        place = place,
                        onClick = { onSendLocation(place) },
                        modifier = Modifier.testTag(CHAT_LOCATION_PICKER_SEND_CURRENT_TAG),
                    )
                }
                data.selectedLocation?.let { place ->
                    LocationOption(
                        title = texts.sendSelectedLocation,
                        place = place,
                        onClick = { onSendLocation(place) },
                        modifier = Modifier.testTag(CHAT_LOCATION_PICKER_SEND_SELECTED_TAG),
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationOption(
    title: String,
    place: LocationAddress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlexibleLineListItem(
        modifier = modifier,
        title = title,
        titleMaxLines = 1,
        subtitle = place.address,
        leadingElement = { LocationIcon() },
        onClickListener = onClick,
    )
}

@Composable
private fun LocationIcon() {
    MegaIcon(
        painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.MapPin),
        tint = IconColor.Secondary,
        contentDescription = null,
        modifier = Modifier.size(24.dp),
    )
}

@CombinedThemePreviews
@Composable
private fun ChatLocationPickerScreenPreview() {
    AndroidThemeForPreviews {
        ChatLocationPickerScreen(
            uiState = previewChatLocationPickerUiState(),
            texts = previewChatLocationPickerTexts(),
            isLocationServiceEnabled = true,
            isSending = false,
            isEditing = false,
            onBack = {},
            onEnableGeolocation = {},
            onOpenLocationSettings = {},
            onSendLocation = {},
            map = { ChatLocationMapPlaceholder() },
        )
    }
}

/**
 * Stands for the map in the previews and the screenshot tests, which cannot draw the map.
 */
@Composable
internal fun BoxScope.ChatLocationMapPlaceholder() {
    BoxSurface(
        surfaceColor = SurfaceColor.Surface3,
        modifier = Modifier.matchParentSize(),
    ) {}
}

internal fun previewChatLocationPickerUiState(
    isGeolocationEnabled: Boolean = true,
) = ChatLocationPickerUiState.Data(
    isGeolocationEnabled = isGeolocationEnabled,
    currentLocation = LocationAddress(
        latitude = -36.8485,
        longitude = 174.7633,
        address = "1 Queen Street, Auckland 1010, New Zealand",
    ),
    selectedLocation = LocationAddress(
        latitude = -36.8442,
        longitude = 174.7676,
        address = "12 Queen Street, Auckland 1010, New Zealand",
    ),
)

internal fun previewChatLocationPickerTexts() = ChatLocationPickerTexts(
    title = "Send location",
    editTitle = "Edit location",
    geolocationExplanation = "This location will be opened using a third party maps " +
            "provider outside the end-to-end encrypted MEGA platform.",
    sendCurrentLocation = "Send your current location",
    sendSelectedLocation = "Send this location",
    locationDisabledTitle = "The GPS is disabled",
    locationDisabledMessage = "Would you like to open the location settings?",
)

private val PIN_SIZE = 40.dp

internal const val CHAT_LOCATION_PICKER_TAG = "chat_location_picker:screen"
internal const val CHAT_LOCATION_PICKER_LOADING_TAG = "chat_location_picker:loading"
internal const val CHAT_LOCATION_PICKER_GEOLOCATION_DIALOG_TAG =
    "chat_location_picker:geolocation_dialog"
internal const val CHAT_LOCATION_PICKER_LOCATION_DISABLED_DIALOG_TAG =
    "chat_location_picker:location_disabled_dialog"
internal const val CHAT_LOCATION_PICKER_SENDING_TAG = "chat_location_picker:sending"
internal const val CHAT_LOCATION_PICKER_PIN_TAG = "chat_location_picker:pin"
internal const val CHAT_LOCATION_PICKER_SEND_CURRENT_TAG = "chat_location_picker:send_current"
internal const val CHAT_LOCATION_PICKER_SEND_SELECTED_TAG = "chat_location_picker:send_selected"
