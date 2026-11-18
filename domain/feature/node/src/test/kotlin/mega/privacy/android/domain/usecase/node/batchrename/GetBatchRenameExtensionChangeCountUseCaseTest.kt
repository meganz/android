package mega.privacy.android.domain.usecase.node.batchrename

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameRule
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class GetBatchRenameExtensionChangeCountUseCaseTest {

    private val underTest = GetBatchRenameExtensionChangeCountUseCase(GetBatchRenameNameUseCase())

    private fun file(name: String) = mock<FileNode> { on { this.name } doReturn name }

    private fun folder(name: String) = mock<FolderNode> { on { this.name } doReturn name }

    @Test
    fun `test that invoke counts the files whose extension the replace changes`() {
        val nodes = listOf(file("a.jpg"), file("b.jpg"), file("c.png"))
        val rule = BatchRenameRule.ReplaceText(find = ".jpg", replaceWith = ".jpeg")

        assertThat(underTest(nodes, rule)).isEqualTo(2)
    }

    @Test
    fun `test that invoke ignores a change of the extension case`() {
        val rule = BatchRenameRule.ReplaceText(find = "jpg", replaceWith = "JPG")

        assertThat(underTest(listOf(file("a.jpg")), rule)).isEqualTo(0)
    }

    @Test
    fun `test that invoke ignores folders`() {
        val rule = BatchRenameRule.ReplaceText(find = ".0", replaceWith = ".1")

        assertThat(underTest(listOf(folder("v1.0")), rule)).isEqualTo(0)
    }

    @Test
    fun `test that invoke returns 0 when text is added`() {
        val rule = BatchRenameRule.AddText(".bak", BatchRenameTextPosition.AfterName)

        assertThat(underTest(listOf(file("a.jpg")), rule)).isEqualTo(0)
    }
}
