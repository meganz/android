package mega.privacy.android.app.appstate.content.navigation

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.sheet.options.DarkNodeOptionsBottomSheetNavKey
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * The audio player is drawn over the screen it was opened from, so both stay composed and both
 * collect node options results. The player opens the dark sheet, while the screen below collects
 * the ordinary key.
 *
 * These tests hold the two result channels apart. Giving the keys the same value again would send
 * every result to both screens, and the claim would go to whichever composed first — the screen
 * below rather than the player that opened the sheet.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeOptionsResultKeyTest {
    private lateinit var underTest: NavigationResultManager

    @BeforeEach
    fun setUp() {
        underTest = NavigationResultManager()
    }

    @Test
    fun `test that a result returned for the dark sheet is not claimed on the ordinary key`() {
        underTest.returnResult(DarkNodeOptionsBottomSheetNavKey.RESULT, "dark")

        assertThat(underTest.takeResult<String>(NodeOptionsBottomSheetNavKey.RESULT)).isNull()
        assertThat(underTest.takeResult<String>(DarkNodeOptionsBottomSheetNavKey.RESULT))
            .isEqualTo("dark")
    }

    @Test
    fun `test that a result returned for the ordinary sheet is not claimed on the dark key`() {
        underTest.returnResult(NodeOptionsBottomSheetNavKey.RESULT, "ordinary")

        assertThat(underTest.takeResult<String>(DarkNodeOptionsBottomSheetNavKey.RESULT)).isNull()
        assertThat(underTest.takeResult<String>(NodeOptionsBottomSheetNavKey.RESULT))
            .isEqualTo("ordinary")
    }

    @Test
    fun `test that each key keeps its own result when both are set`() = runTest {
        underTest.returnResult(DarkNodeOptionsBottomSheetNavKey.RESULT, "dark")
        underTest.returnResult(NodeOptionsBottomSheetNavKey.RESULT, "ordinary")

        assertThat(underTest.monitorResult<String>(DarkNodeOptionsBottomSheetNavKey.RESULT).first())
            .isEqualTo("dark")
        assertThat(underTest.monitorResult<String>(NodeOptionsBottomSheetNavKey.RESULT).first())
            .isEqualTo("ordinary")
    }

    @Test
    fun `test that claiming the dark result leaves the ordinary one in place`() {
        underTest.returnResult(DarkNodeOptionsBottomSheetNavKey.RESULT, "dark")
        underTest.returnResult(NodeOptionsBottomSheetNavKey.RESULT, "ordinary")

        underTest.takeResult<String>(DarkNodeOptionsBottomSheetNavKey.RESULT)

        assertThat(underTest.takeResult<String>(NodeOptionsBottomSheetNavKey.RESULT))
            .isEqualTo("ordinary")
    }
}
