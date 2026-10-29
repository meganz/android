package mega.privacy.android.app

import dagger.hilt.android.testing.HiltAndroidTest
import mega.privacy.android.domain.featuretoggle.ApiFeatures

/**
 * [RubbishBinOfflineColdStartTestBase] against the paged rubbish bin screen, which is the branch
 * [ApiFeatures.RubbishBinPagination] serves while it is on.
 */
@HiltAndroidTest
class PagedRubbishBinOfflineColdStartTest : RubbishBinOfflineColdStartTestBase() {
    override val isPaginationEnabled = true
}
