package mega.privacy.android.app

import dagger.hilt.android.testing.HiltAndroidTest
import mega.privacy.android.domain.featuretoggle.ApiFeatures

/**
 * [RubbishBinOfflineColdStartTestBase] against the one call rubbish bin screen, which is the
 * branch [ApiFeatures.RubbishBinPagination] serves while it is off, and the production default.
 */
@HiltAndroidTest
class RubbishBinOfflineColdStartTest : RubbishBinOfflineColdStartTestBase() {
    override val isPaginationEnabled = false
}
