package mega.privacy.android.app.activities.contract

import android.app.Activity
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.versions.VersionsFileComposeActivity
import mega.privacy.android.app.presentation.versions.VersionsFileResultKeys.KEY_DELETE_NODE_HANDLE
import mega.privacy.android.app.presentation.versions.VersionsFileResultKeys.KEY_DELETE_VERSION_HISTORY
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

    @Test
    fun `test that parseResult returns the node handle when the history must be deleted`() {
        val intent = Intent()
            .putExtra(KEY_DELETE_VERSION_HISTORY, true)
            .putExtra(KEY_DELETE_NODE_HANDLE, NODE_HANDLE)

        assertThat(underTest.parseResult(Activity.RESULT_OK, intent)).isEqualTo(NODE_HANDLE)
    }

    @Test
    fun `test that parseResult returns null when the history must not be deleted`() {
        val intent = Intent()
            .putExtra(KEY_DELETE_VERSION_HISTORY, false)
            .putExtra(KEY_DELETE_NODE_HANDLE, NODE_HANDLE)

        assertThat(underTest.parseResult(Activity.RESULT_OK, intent)).isNull()
    }

    @Test
    fun `test that parseResult returns null when the result is canceled`() {
        val intent = Intent()
            .putExtra(KEY_DELETE_VERSION_HISTORY, true)
            .putExtra(KEY_DELETE_NODE_HANDLE, NODE_HANDLE)

        assertThat(underTest.parseResult(Activity.RESULT_CANCELED, intent)).isNull()
    }

    @Test
    fun `test that parseResult returns null when there is no intent`() {
        assertThat(underTest.parseResult(Activity.RESULT_OK, null)).isNull()
    }
}

private const val NODE_HANDLE = 123L
