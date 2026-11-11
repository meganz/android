package mega.privacy.android.feature.myaccount.presentation.achievements.view

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.SpannedText
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.model.MegaSpanStyle
import mega.android.core.ui.model.SpanIndicator
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.shared.resources.R as sharedR

@Composable
internal fun AchievementHeader(storageQuota: String?, testTag: String) {
    ColumnSurface(
        surfaceColor = SurfaceColor.Surface1,
        modifier = Modifier
            .testTag(testTag)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MegaText(
            modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
            text = stringResource(id = sharedR.string.unlocked_rewards_title),
            textColor = TextColor.Primary,
            style = AppTheme.typography.bodyLarge,
        )

        storageQuota?.let {
            SpannedText(
                value = it,
                spanStyles = mapOf(
                    SpanIndicator('A') to MegaSpanStyle.DefaultColorStyle(
                        SpanStyle(fontSize = 2.5.em)
                    )
                ),
                baseStyle = AppTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                baseTextColor = TextColor.Info,
            )
        } ?: MegaText(
            text = "...",
            textColor = TextColor.Info,
            style = AppTheme.typography.titleSmall,
        )

        MegaText(
            modifier = Modifier.padding(bottom = 30.dp),
            text = stringResource(id = sharedR.string.unlocked_storage_title),
            textColor = TextColor.Primary,
            style = AppTheme.typography.bodySmall,
        )
    }
}
