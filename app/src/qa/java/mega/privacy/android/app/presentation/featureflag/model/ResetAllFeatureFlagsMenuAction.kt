package mega.privacy.android.app.presentation.featureflag.model

import mega.android.core.ui.model.menu.MenuActionWithoutIcon
import mega.privacy.android.app.R

/**
 * Toolbar overflow action that removes the local values of all feature flags
 */
object ResetAllFeatureFlagsMenuAction : MenuActionWithoutIcon(
    descriptionRes = R.string.settings_qa_feature_flag_reset_all,
    testTag = TEST_TAG_RESET_ALL_FEATURE_FLAGS_ACTION,
)

internal const val TEST_TAG_RESET_ALL_FEATURE_FLAGS_ACTION = "feature_flag_menu:reset_all"
