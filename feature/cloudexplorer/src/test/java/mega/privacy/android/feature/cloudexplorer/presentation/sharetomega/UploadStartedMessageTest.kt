package mega.privacy.android.feature.cloudexplorer.presentation.sharetomega

import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class UploadStartedMessageTest {

    private val resources: Resources =
        ApplicationProvider.getApplicationContext<android.content.Context>().resources

    @Test
    fun `test that uploadStartedMessage names the folder when its name is known`() {
        assertThat(resources.uploadStartedMessage(1, "out1008"))
            .isEqualTo("Uploading 1 item to “out1008”")
    }

    @Test
    fun `test that uploadStartedMessage names MEGA when the folder name is unknown`() {
        assertThat(resources.uploadStartedMessage(3, null))
            .isEqualTo("Uploading 3 items to MEGA")
    }
}
