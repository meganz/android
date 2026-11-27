package mega.privacy.android.app.presentation.photos.albums.navigation

import android.net.Uri
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.RegexPatternType.ALBUM_LINK
import mega.privacy.android.domain.entity.RegexPatternType.AUTOPLAY_LINK
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.navigation.contract.deeplinks.DeepLinkHandler
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.AlbumImportNavKey
import timber.log.Timber
import javax.inject.Inject

class AlbumsDeepLinkHandler @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    snackbarEventQueue: SnackbarEventQueue,
) : DeepLinkHandler(snackbarEventQueue) {
    override suspend fun getNavKeys(
        uri: Uri,
        regexPatternType: RegexPatternType?,
    ): List<NavKey>? = when (regexPatternType) {
        ALBUM_LINK -> {
            listOf(AlbumImportNavKey(uri.toString()))
        }

        AUTOPLAY_LINK -> {
            val link = uri.toString()
            if (ALBUM_LINK_PREFIX_REGEX.containsMatchIn(link) && isAutoplayAlbumLinkEnabled()) {
                listOf(
                    AlbumImportNavKey(
                        link = link.withoutQuery(),
                        autoplay = link.autoplayValue(),
                    )
                )
            } else {
                null
            }
        }

        else -> {
            null
        }
    }

    private suspend fun isAutoplayAlbumLinkEnabled(): Boolean = runCatching {
        getFeatureFlagValueUseCase(ApiFeatures.SlideshowAutoplayAlbumLink)
    }.onFailure { Timber.e(it) }.getOrDefault(false)

    private fun String.withoutQuery(): String {
        val fragment = substringAfter('#', missingDelimiterValue = "")
        val linkWithoutQuery = substringBefore('#').substringBefore('?')
        return if (fragment.isEmpty()) linkWithoutQuery else "$linkWithoutQuery#$fragment"
    }

    private fun String.autoplayValue(): String? = substringBefore('#')
        .substringAfter('?', missingDelimiterValue = "")
        .split('&')
        .firstOrNull { it.startsWith(AUTOPLAY_PARAMETER) }
        ?.removePrefix(AUTOPLAY_PARAMETER)
        ?.takeIf { it.isNotBlank() }
}

private val ALBUM_LINK_PREFIX_REGEX = Regex("^https://[^/]+/collection/")
private const val AUTOPLAY_PARAMETER = "autoplay="
