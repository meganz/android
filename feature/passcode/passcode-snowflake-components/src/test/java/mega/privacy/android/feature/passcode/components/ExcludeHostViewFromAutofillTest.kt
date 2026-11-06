package mega.privacy.android.feature.passcode.components

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExcludeHostViewFromAutofillTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that the host view is excluded from autofill while the effect is composed`() {
        lateinit var host: View
        composeRule.setContent {
            host = LocalView.current.parent as View
            ExcludeHostViewFromAutofill()
        }

        composeRule.runOnIdle {
            assertThat(host.importantForAutofill)
                .isEqualTo(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS)
        }
    }

    @Test
    fun `test that the previous autofill importance is restored when the effect leaves the composition`() {
        lateinit var host: View
        var isShown by mutableStateOf(false)
        composeRule.setContent {
            host = LocalView.current.parent as View
            if (isShown) ExcludeHostViewFromAutofill()
        }
        composeRule.runOnIdle { host.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES }

        isShown = true
        composeRule.waitForIdle()
        isShown = false

        composeRule.runOnIdle {
            assertThat(host.importantForAutofill).isEqualTo(View.IMPORTANT_FOR_AUTOFILL_YES)
        }
    }
}
