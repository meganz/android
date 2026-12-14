package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.addLastModifiedToFileCacheKey
import mega.android.core.ui.R as coreUiR
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.contact.component.ContactStatusDot
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import java.io.File

/**
 * Collapsing header of the edit profile screen.
 *
 * When the header is expanded, the avatar fills the header and the name and the email are at the
 * bottom start, on a dark gradient. When the header is collapsed, it has the height of a top app
 * bar and shows the name and the email next to the back button.
 *
 * @param avatarFile avatar image, or null to show only [avatarColor]
 * @param avatarFileLastModified last modified time of [avatarFile], in milliseconds
 * @param avatarColor background color behind the avatar image
 * @param name full name of the current user
 * @param email email of the current user
 * @param userChatStatus the status dot is shown only when the header is fully expanded, and is
 * hidden for [UserChatStatus.Invalid]
 * @param collapsedFraction 0 when the header is fully expanded, 1 when it is fully collapsed
 * @param onNavigateBack
 * @param modifier
 */
@Composable
internal fun EditProfileHeader(
    avatarFile: File?,
    avatarFileLastModified: Long,
    avatarColor: Color,
    name: String,
    email: String,
    userChatStatus: UserChatStatus,
    collapsedFraction: Float,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = collapsedFraction.coerceIn(0f, 1f)
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isExpanded = fraction == 0f
    val isOnAvatar = fraction < ON_AVATAR_FRACTION_THRESHOLD

    BoxSurface(
        surfaceColor = SurfaceColor.Surface1,
        modifier = modifier
            .fillMaxWidth()
            .height(lerp(EXPANDED_HEIGHT, statusBarHeight + TOOLBAR_HEIGHT, fraction))
            .testTag(EDIT_PROFILE_HEADER_TAG),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(1f - fraction)
                .background(avatarColor)
        ) {
            avatarFile?.let { file ->
                val context = LocalContext.current
                // The avatar is always saved to the same path, so a new `File` is equal to the old
                // `File`. `AsyncImage` loads again only when the request changes, and Coil reads
                // the last modified time only during a load. So `avatarFileLastModified` must be a
                // part of the request, otherwise the screen keeps the old avatar.
                val request = remember(context, file, avatarFileLastModified) {
                    ImageRequest.Builder(context)
                        .data(file)
                        .addLastModifiedToFileCacheKey(true)
                        .memoryCacheKeyExtra(LAST_MODIFIED_KEY, avatarFileLastModified.toString())
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(EDIT_PROFILE_HEADER_AVATAR_TAG),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, AVATAR_GRADIENT_COLOR))
                    )
            )
        }

        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 4.dp)
                .height(TOOLBAR_HEIGHT)
                .testTag(EDIT_PROFILE_HEADER_BACK_TAG),
        ) {
            MegaIcon(
                painter = painterResource(coreUiR.drawable.ic_arrow_left_medium_thin_outline),
                tint = if (isOnAvatar) IconColor.OnColor else IconColor.Primary,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = TITLE_START_PADDING,
                    end = TITLE_END_PADDING,
                    bottom = lerp(EMAIL_BOTTOM_PADDING_EXPANDED, EMAIL_BOTTOM_PADDING_COLLAPSED, fraction),
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MegaText(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag(EDIT_PROFILE_HEADER_NAME_TAG),
                    text = name,
                    textColor = if (isOnAvatar) TextColor.OnColor else TextColor.Primary,
                    style = AppTheme.typography.titleMedium,
                    maxLines = if (isExpanded) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isExpanded && userChatStatus != UserChatStatus.Invalid) {
                    ContactStatusDot(userChatStatus.toContactItemStatus())
                }
            }
            MegaText(
                modifier = Modifier
                    .basicMarquee()
                    .testTag(EDIT_PROFILE_HEADER_EMAIL_TAG),
                text = email,
                textColor = if (isOnAvatar) TextColor.OnColor else TextColor.Primary,
                style = AppTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
    }
}

private fun UserChatStatus.toContactItemStatus(): ContactItemStatus = when (this) {
    UserChatStatus.Online -> ContactItemStatus.Online
    UserChatStatus.Away -> ContactItemStatus.Away
    UserChatStatus.Busy -> ContactItemStatus.Busy
    UserChatStatus.Offline -> ContactItemStatus.Offline
    UserChatStatus.Invalid -> ContactItemStatus.Unknown
}

internal val EXPANDED_HEIGHT = 168.dp
internal val TOOLBAR_HEIGHT = 56.dp
private val TITLE_START_PADDING = 72.dp
private val TITLE_END_PADDING = 36.dp
private val EMAIL_BOTTOM_PADDING_EXPANDED = 19.dp
private val EMAIL_BOTTOM_PADDING_COLLAPSED = 9.dp

/**
 * Same color as `grey_alpha_070`, the start color of the gradient of the legacy edit profile header
 */
private val AVATAR_GRADIENT_COLOR = Color(0xB3000000)

/**
 * The text and the back icon use the color for content on the avatar until the header is half
 * collapsed, because the avatar is mostly hidden after that.
 */
private const val ON_AVATAR_FRACTION_THRESHOLD = 0.5f

private const val LAST_MODIFIED_KEY = "lastModified"

internal const val EDIT_PROFILE_HEADER_TAG = "edit_profile_header"
internal const val EDIT_PROFILE_HEADER_AVATAR_TAG = "edit_profile_header:image_avatar"
internal const val EDIT_PROFILE_HEADER_BACK_TAG = "edit_profile_header:button_back"
internal const val EDIT_PROFILE_HEADER_NAME_TAG = "edit_profile_header:text_name"
internal const val EDIT_PROFILE_HEADER_EMAIL_TAG = "edit_profile_header:text_email"

@CombinedThemePreviews
@Composable
private fun EditProfileHeaderExpandedPreview() {
    AndroidThemeForPreviews {
        EditProfileHeader(
            avatarFile = null,
            avatarFileLastModified = 0L,
            avatarColor = Color(0xFF2E7D32),
            name = "Alice Anderson",
            email = "alice@example.com",
            userChatStatus = UserChatStatus.Online,
            collapsedFraction = 0f,
            onNavigateBack = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun EditProfileHeaderCollapsedPreview() {
    AndroidThemeForPreviews {
        EditProfileHeader(
            avatarFile = null,
            avatarFileLastModified = 0L,
            avatarColor = Color(0xFF2E7D32),
            name = "Alice Anderson",
            email = "alice@example.com",
            userChatStatus = UserChatStatus.Online,
            collapsedFraction = 1f,
            onNavigateBack = {},
        )
    }
}
