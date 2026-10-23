package mega.privacy.android.domain.featuretoggle

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ApiFeaturesTest {

    @Test
    fun `test that every experiment name is used by only one feature`() {
        val duplicates = ApiFeatures.entries
            .groupBy { it.experimentName }
            .filterValues { it.size > 1 }

        assertThat(duplicates).isEmpty()
    }

    @Test
    fun `test that every feature has an experiment name`() {
        assertThat(ApiFeatures.entries.filter { it.experimentName.isBlank() }).isEmpty()
    }
}
