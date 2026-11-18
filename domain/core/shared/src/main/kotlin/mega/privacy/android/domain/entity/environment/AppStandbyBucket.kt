package mega.privacy.android.domain.entity.environment

/**
 * App standby bucket that the system assigned to this app. A more restrictive bucket gets fewer
 * and later background job runs.
 */
enum class AppStandbyBucket {

    /**
     * Exempt from standby restrictions, for example because battery optimisation is off for the app
     */
    Exempted,

    /**
     * The app is in use or was used very recently
     */
    Active,

    /**
     * The app is used regularly
     */
    WorkingSet,

    /**
     * The app is used often, but not every day
     */
    Frequent,

    /**
     * The app is rarely used
     */
    Rare,

    /**
     * The app gets the fewest background job runs
     */
    Restricted,

    /**
     * The system reported a bucket that this app does not know
     */
    Unknown,
}
