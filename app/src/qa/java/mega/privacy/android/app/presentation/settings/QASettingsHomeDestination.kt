package mega.privacy.android.app.presentation.settings

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import mega.privacy.android.app.presentation.settings.view.QASettingsHomeView
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler

@Serializable
internal object QASettingsHome : NavKey

internal class QASettingsFeatureDestination : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { _, _ ->
            entry<QASettingsHome> {
                QASettingsHomeView()
            }
        }
}
