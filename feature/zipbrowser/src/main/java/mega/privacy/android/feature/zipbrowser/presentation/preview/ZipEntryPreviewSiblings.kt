package mega.privacy.android.feature.zipbrowser.presentation.preview

import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-local handoff of the entries that the preview pager pages through. The list is too large
 * for [ZipEntryPreviewNavKey], because a big archive folder can hold thousands of entry paths and
 * the key crosses a Binder transaction when the back stack is saved.
 *
 * The caller must [put] the siblings before it navigates to the key. The preview reads them when
 * it opens and removes them when it closes. The holder is in memory only, so after process death
 * it is empty and the preview shows only the entry of the key.
 */
@Singleton
class ZipEntryPreviewSiblings @Inject constructor() {

    private val siblings = ConcurrentHashMap<String, List<String>>()

    /**
     * Stores [siblingPaths] for the preview that [key] opens, in listing order. Replaces the list
     * stored before for the same archive entry.
     */
    fun put(key: ZipEntryPreviewNavKey, siblingPaths: List<String>) {
        siblings[idOf(key.zipFilePath, key.entryPath)] = siblingPaths
    }

    /**
     * Returns the siblings stored for [entryPath] of [archivePath] without removing them, or null
     * when none are stored.
     */
    internal fun peek(archivePath: String, entryPath: String): List<String>? =
        siblings[idOf(archivePath, entryPath)]

    internal fun remove(archivePath: String, entryPath: String) {
        siblings.remove(idOf(archivePath, entryPath))
    }

    private fun idOf(archivePath: String, entryPath: String) = "$archivePath|$entryPath"
}
