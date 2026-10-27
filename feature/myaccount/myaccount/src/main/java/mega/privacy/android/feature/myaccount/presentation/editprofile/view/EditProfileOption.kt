package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.list.OneLineListItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * One option of the edit profile screen, with a divider below it.
 *
 * @param text
 * @param onClick
 * @param modifier
 */
@Composable
internal fun EditProfileOption(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        OneLineListItem(
            text = text,
            onClickListener = onClick,
        )
        SubtleDivider(modifier = Modifier.padding(start = 16.dp))
    }
}

@CombinedThemePreviews
@Composable
private fun EditProfileOptionPreview() {
    AndroidThemeForPreviews {
        EditProfileOption(
            text = "Change name",
            onClick = {},
        )
    }
}
