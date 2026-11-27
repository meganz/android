package mega.privacy.android.domain.usecase.texteditor

import mega.privacy.android.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * Use case to persist the Markdown edit mode the user picked: true for rich text, false for
 * plain text.
 */
class SetRichTextEditModePreferenceUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    suspend operator fun invoke(isRichText: Boolean) {
        settingsRepository.setBooleanPreference(KEY_RICH_TEXT_EDIT_MODE, isRichText)
    }
}
