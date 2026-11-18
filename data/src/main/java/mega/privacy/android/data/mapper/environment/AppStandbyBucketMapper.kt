package mega.privacy.android.data.mapper.environment

import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import javax.inject.Inject

/**
 * Maps a `UsageStatsManager` standby bucket value to [AppStandbyBucket]
 */
internal class AppStandbyBucketMapper @Inject constructor() {

    operator fun invoke(bucket: Int): AppStandbyBucket =
        when (bucket) {
            STANDBY_BUCKET_EXEMPTED -> AppStandbyBucket.Exempted
            STANDBY_BUCKET_ACTIVE -> AppStandbyBucket.Active
            STANDBY_BUCKET_WORKING_SET -> AppStandbyBucket.WorkingSet
            STANDBY_BUCKET_FREQUENT -> AppStandbyBucket.Frequent
            STANDBY_BUCKET_RARE -> AppStandbyBucket.Rare
            STANDBY_BUCKET_RESTRICTED -> AppStandbyBucket.Restricted
            else -> AppStandbyBucket.Unknown
        }
}

// Local copies because EXEMPTED is hidden from the SDK and RESTRICTED needs API 30 (minSdk is 28).
private const val STANDBY_BUCKET_EXEMPTED = 5
private const val STANDBY_BUCKET_ACTIVE = 10
private const val STANDBY_BUCKET_WORKING_SET = 20
private const val STANDBY_BUCKET_FREQUENT = 30
private const val STANDBY_BUCKET_RARE = 40
private const val STANDBY_BUCKET_RESTRICTED = 45
