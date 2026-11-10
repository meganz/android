package mega.privacy.android.data.mapper.camerauploads

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.settings.camerauploads.UploadOption
import org.junit.Before
import org.junit.Test

/**
 * Test class for [UploadOptionIntMapper]
 */
class UploadOptionIntMapperImplTest {
    private lateinit var underTest: UploadOptionIntMapper

    @Before
    fun setUp() {
        underTest = UploadOptionIntMapperImpl()
    }

    @Test
    fun `test that the MegaPreferences value can be mapped correctly`() {
        val expectedResults = HashMap<UploadOption, Int>().apply {
            put(UploadOption.PHOTOS, 1001)
            put(UploadOption.VIDEOS, 1002)
            put(UploadOption.PHOTOS_AND_VIDEOS, 1003)
        }

        expectedResults.forEach { (option, intVersion) ->
            assertThat(underTest(option)).isEqualTo(intVersion)
        }
    }
}