package mega.privacy.android.data.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.domain.entity.achievement.AwardedAchievementInvite
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReferralBonusAchievementsMapperTest {
    private val deviceGateway = mock<DeviceGateway>()
    private lateinit var underTest: ReferralBonusAchievementsMapper

    @BeforeEach
    fun setUp() {
        reset(deviceGateway)
        whenever(deviceGateway.now).thenReturn(NOW_IN_SECONDS * 1000)
        underTest = ReferralBonusAchievementsMapper(NumberOfDaysMapper(deviceGateway), deviceGateway)
    }

    @Test
    fun `test that invoke maps isExpired to false and expirationInDays to 0 when less than one day is left`() {
        val result = underTest(invite(expirationTimestampInSeconds = NOW_IN_SECONDS + 3_600), null)

        assertThat(result.isExpired).isFalse()
        assertThat(result.expirationInDays).isEqualTo(0)
    }

    @ParameterizedTest(name = "seconds after expiry: {0}")
    @ValueSource(longs = [0, 1, 3 * SECONDS_PER_DAY])
    fun `test that invoke maps isExpired to true when the expiration timestamp is now or in the past`(
        secondsAfterExpiry: Long,
    ) {
        val result = underTest(
            invite(expirationTimestampInSeconds = NOW_IN_SECONDS - secondsAfterExpiry),
            null,
        )

        assertThat(result.isExpired).isTrue()
    }

    @Test
    fun `test that invoke maps expirationInDays to the number of whole days left`() {
        val result = underTest(
            invite(expirationTimestampInSeconds = NOW_IN_SECONDS + 10 * SECONDS_PER_DAY + 3_600),
            null,
        )

        assertThat(result.isExpired).isFalse()
        assertThat(result.expirationInDays).isEqualTo(10)
    }

    private fun invite(expirationTimestampInSeconds: Long) = AwardedAchievementInvite(
        awardId = 1,
        expirationTimestampInSeconds = expirationTimestampInSeconds,
        rewardedStorageInBytes = 100L,
        rewardedTransferInBytes = 200L,
        referredEmails = listOf("referred@example.com"),
    )

    private companion object {
        const val NOW_IN_SECONDS = 1_800_000_000L
        const val SECONDS_PER_DAY = 86_400L
    }
}
