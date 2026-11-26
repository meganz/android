package mega.privacy.android.app.activities.contract

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.versions.VersionsFileComposeActivity
import mega.privacy.android.app.utils.Constants
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VersionsFileComposeActivityContractTest {

    private val underTest = VersionsFileComposeActivityContract()

    @Test
    fun `test that createIntent starts the compose activity with the node handle`() {
        val intent = underTest.createIntent(ApplicationProvider.getApplicationContext(), NODE_HANDLE)

        assertThat(intent.component?.className)
            .isEqualTo(VersionsFileComposeActivity::class.java.name)
        assertThat(intent.getLongExtra(Constants.HANDLE, -1)).isEqualTo(NODE_HANDLE)
    }
}

private const val NODE_HANDLE = 123L
