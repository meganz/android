package mega.privacy.android.domain.entity.search

/**
 * Enum class for Sensitivity Search Filter Option
 */
enum class SensitivityFilterOption {
    /**
     * Option for search all sensitive and non-sensitive nodes
     */
    Disabled,

    /**
     * Option for search sensitive nodes only
     */
    SensitiveOnly,

    /**
     * Option for search non-sensitive nodes only
     */
    NonSensitiveOnly,
}

/**
 * Whether this filter leaves sensitive (hidden) nodes out of a query. A null filter applies no
 * sensitivity rule, so nothing is left out.
 */
val SensitivityFilterOption?.excludesSensitives: Boolean
    get() = this == SensitivityFilterOption.NonSensitiveOnly