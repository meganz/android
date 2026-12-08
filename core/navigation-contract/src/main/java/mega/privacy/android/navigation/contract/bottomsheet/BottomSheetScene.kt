package mega.privacy.android.navigation.contract.bottomsheet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.OverlayScene
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.theme.AndroidTheme

@OptIn(ExperimentalMaterial3Api::class)
class BottomSheetScene<T : Any>(
    override val key: Any,
    override val previousEntries: List<NavEntry<T>>,
    override val overlaidEntries: List<NavEntry<T>>,
    private val sheetEntry: NavEntry<T>,
    private val onBack: () -> Unit,
    private val skipPartiallyExpanded: Boolean,
    private val bottomSheetProperties: ModalBottomSheetProperties,
) : OverlayScene<T> {

    override val entries = listOf(sheetEntry)

    private val forceDarkTheme = sheetEntry.forceDarkTheme()

    @OptIn(ExperimentalMaterial3Api::class)
    override val content = @Composable {
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = if (skipPartiallyExpanded) {
                    setOf(SheetValue.Hidden, SheetValue.Expanded)
                } else {
                    setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded)
                },
            )

        BackHandler(enabled = sheetState.isVisible) {
            onBack()
        }

        val sheet: @Composable () -> Unit = {
            MegaModalBottomSheet(
                sheetState = sheetState,
                onDismissRequest = {
                    onBack()
                },
                modifier = Modifier.statusBarsPadding(),
                bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
                properties = bottomSheetProperties,
            ) {
                sheetEntry.Content()
            }
        }
        if (forceDarkTheme) {
            // useLegacyStatusBarColor = false: the legacy SideEffect writes dark colors to the
            // host Activity's window and never restores them on dismissal.
            AndroidTheme(isDark = true, useLegacyStatusBarColor = false, content = sheet)
        } else {
            sheet()
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as BottomSheetScene<*>

        if (key != other.key) return false
        if (previousEntries != other.previousEntries) return false
        if (overlaidEntries != other.overlaidEntries) return false
        if (sheetEntry != other.sheetEntry) return false
        if (skipPartiallyExpanded != other.skipPartiallyExpanded) return false

        return true
    }

    override fun hashCode(): Int {
        var result = key.hashCode()
        result = 31 * result + previousEntries.hashCode()
        result = 31 * result + overlaidEntries.hashCode()
        result = 31 * result + sheetEntry.hashCode()
        result = 31 * result + skipPartiallyExpanded.hashCode()
        return result
    }

    override fun toString(): String {
        return "BottomSheetScene(key=$key, previousEntries=$previousEntries, overlaidEntries=$overlaidEntries, sheetEntry=$sheetEntry, skipPartiallyExpanded=$skipPartiallyExpanded)"
    }
}