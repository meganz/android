package mega.privacy.android.feature.zipbrowser.password

import javax.inject.Inject
import javax.inject.Singleton

/**
 * The passwords that the open zip browser screens were given, by archive path.
 *
 * An action such as Download runs outside the screen that asked for the password, and the
 * repository does not hand out a decrypted entry without it. Each screen holds its password while
 * it is open and releases it when it closes, so a password stays in memory only while a screen of
 * that archive is open.
 */
@Singleton
class ZipArchivePasswords @Inject constructor() {

    private val held = mutableMapOf<String, List<CharArray>>()

    /**
     * Holds [password] for [archivePath] until [release] is called with the same instance.
     */
    @Synchronized
    fun hold(archivePath: String, password: CharArray) {
        held[archivePath] = held[archivePath].orEmpty() + password
    }

    /**
     * Releases only the [password] instance given, so another screen of the same archive keeps
     * the password it holds.
     */
    @Synchronized
    fun release(archivePath: String, password: CharArray) {
        val remaining = held[archivePath].orEmpty().filterNot { it === password }
        if (remaining.isEmpty()) held.remove(archivePath) else held[archivePath] = remaining
    }

    /**
     * @return the password held last for [archivePath], or null when no open screen holds one
     */
    @Synchronized
    operator fun get(archivePath: String): CharArray? = held[archivePath]?.lastOrNull()
}
