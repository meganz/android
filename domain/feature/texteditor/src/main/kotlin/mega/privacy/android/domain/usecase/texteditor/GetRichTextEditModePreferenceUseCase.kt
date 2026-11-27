package mega.privacy.android.domain.usecase.texteditor

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * Use case to get the Markdown edit mode the user picked last: true for rich text, false for
 * plain text. New users start in rich text.
 */
class GetRichTextEditModePreferenceUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    suspend operator fun invoke(): Boolean =
        settingsRepository.monitorBooleanPreference(KEY_RICH_TEXT_EDIT_MODE, true).first()
}
