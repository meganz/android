package mega.privacy.android.data.mapper.environment

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AppStandbyBucketMapperTest {
    private val underTest = AppStandbyBucketMapper()

    @ParameterizedTest(name = "test that bucket {0} maps to {1}")
    @MethodSource("provideBuckets")
    fun `test that bucket maps to entry`(bucket: Int, expected: AppStandbyBucket) {
        assertThat(underTest(bucket)).isEqualTo(expected)
    }

    private fun provideBuckets() = listOf(
        Arguments.of(5, AppStandbyBucket.Exempted),
        Arguments.of(10, AppStandbyBucket.Active),
        Arguments.of(20, AppStandbyBucket.WorkingSet),
        Arguments.of(30, AppStandbyBucket.Frequent),
        Arguments.of(40, AppStandbyBucket.Rare),
        Arguments.of(45, AppStandbyBucket.Restricted),
        Arguments.of(50, AppStandbyBucket.Unknown),
        Arguments.of(0, AppStandbyBucket.Unknown),
    )
}
