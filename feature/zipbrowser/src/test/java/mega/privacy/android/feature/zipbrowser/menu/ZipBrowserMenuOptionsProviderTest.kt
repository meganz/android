package mega.privacy.android.feature.zipbrowser.menu

import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import mega.privacy.android.core.nodecomponents.menu.menuitem.DownloadBottomSheetMenuItem
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipBrowserMenuOptionsProviderTest {

    private val downloadMenuItem = mock<DownloadBottomSheetMenuItem>()
    private val copyToMegaMenuItem = mock<CopyToMegaBottomSheetMenuItem>()

    private val underTest = ZipBrowserMenuOptionsProvider(
        downloadMenuItem = Lazy { downloadMenuItem },
        copyToMegaMenuItem = Lazy { copyToMegaMenuItem },
    )

    @Test
    fun `test that getBottomSheetOptions returns download and copy to MEGA`() {
        assertThat(underTest.getBottomSheetOptions())
            .containsExactly(downloadMenuItem, copyToMegaMenuItem)
    }
}
