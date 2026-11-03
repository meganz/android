package mega.privacy.android.app.utils

import android.content.Context
import android.content.res.Resources
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatUtilTest {

    @ParameterizedTest(name = "years: {0}")
    @ValueSource(ints = [1, 2, 5])
    fun `test that transformSecondsInString returns the year count when the retention time is whole years`(
        years: Int,
    ) {
        val expected = "$years years"
        val resources = mock<Resources> {
            on {
                getQuantityString(
                    R.plurals.subtitle_properties_manage_chat_label_years,
                    years,
                    years,
                )
            } doReturn expected
        }
        val context = mock<Context> { on { this.resources } doReturn resources }

        val actual = ChatUtil.transformSecondsInString(
            seconds = years.toLong() * Constants.SECONDS_IN_YEAR,
            context = context,
        )

        assertThat(actual).isEqualTo(expected)
    }
}
