package mega.privacy.android.core.nodecomponents.shortcut

import android.content.Context
import android.content.pm.PackageManager
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class FolderShortcutManagerTest {
    private val packageManager = mock<PackageManager>()
    private val context = mock<Context> {
        on { packageName }.thenReturn("test.package")
        on { packageManager }.thenReturn(this@FolderShortcutManagerTest.packageManager)
    }
    private val manager = FolderShortcutManager(context, mock<GetMyUserHandleUseCase>())
    private val folder = mock<FolderNode>()

    @Test
    fun `test that requestPin returns false when the launcher intent is missing`() = runTest {
        assertThat(manager.requestPin(folder)).isFalse()
    }

    @Test
    fun `test that requestPin returns false when the platform throws`() = runTest {
        whenever(packageManager.getLaunchIntentForPackage("test.package"))
            .thenThrow(SecurityException("denied"))
        assertThat(manager.requestPin(folder)).isFalse()
    }

    @Test
    fun `test that requestPin rethrows CancellationException`() = runTest {
        whenever(packageManager.getLaunchIntentForPackage("test.package"))
            .thenThrow(CancellationException("cancelled"))
        assertThrows<CancellationException> { manager.requestPin(folder) }
    }
}
