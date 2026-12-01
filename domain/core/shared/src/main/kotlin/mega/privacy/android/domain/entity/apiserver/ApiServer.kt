package mega.privacy.android.domain.entity.apiserver

/**
 * Entity defining all possible Api servers.
 *
 * @property value
 * @property url
 * @property supportsKeyPinning Whether the SDK can use public key pinning with this server.
 */
enum class ApiServer(
    val value: Int,
    val url: String,
    val supportsKeyPinning: Boolean,
) {
    /**
     * Production server.
     */
    Production(value = 0, url = "https://g.api.mega.co.nz/", supportsKeyPinning = true),

    /**
     * Staging server.
     */
    Staging(value = 1, url = "https://staging.api.mega.co.nz/", supportsKeyPinning = true),

    /**
     * Bt1 444 server.
     */
    Bt1444(value = 2, url = "https://bt1.api.mega.co.nz:444/", supportsKeyPinning = false),

    /**
     * Sandbox3 server.
     */
    Sandbox3(
        value = 3,
        url = "https://api-sandbox3.developers.mega.co.nz/",
        supportsKeyPinning = false,
    ),
}