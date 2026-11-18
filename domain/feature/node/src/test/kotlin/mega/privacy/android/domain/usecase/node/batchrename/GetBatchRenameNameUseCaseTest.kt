package mega.privacy.android.domain.usecase.node.batchrename

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameRule
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetBatchRenameNameUseCaseTest {

    private val underTest = GetBatchRenameNameUseCase()

    private fun rename(name: String, rule: BatchRenameRule, isFolder: Boolean = false) =
        underTest(name, isFolder, rule)

    @ParameterizedTest(name = "{0} with find \"{1}\" and replace \"{2}\" gives {3}")
    @MethodSource("replaceCases")
    fun `test that invoke replaces text in the full name`(
        name: String,
        find: String,
        replaceWith: String,
        expected: String,
    ) {
        val rule = BatchRenameRule.ReplaceText(find = find, replaceWith = replaceWith)

        assertThat(rename(name, rule)).isEqualTo(expected)
    }

    private fun replaceCases() = listOf(
        Arguments.of("Holiday beach.jpg", "holiday", "Trip", "Trip beach.jpg"),
        Arguments.of("IMG_img.img", "img", "Photo", "Photo_Photo.Photo"),
        Arguments.of("Holiday beach.jpg", "Holiday", "", "beach.jpg"),
        Arguments.of("Photo copy.jpg", "copy", "", "Photo.jpg"),
        Arguments.of("report.txt", ".txt", ".md", "report.md"),
        Arguments.of("beach.jpg", "holiday", "Trip", "beach.jpg"),
        Arguments.of("a.jpg", "", "x", "a.jpg"),
    )

    @Test
    fun `test that invoke returns the name when the replace removes the whole base name`() {
        val rule = BatchRenameRule.ReplaceText(find = "abc", replaceWith = "")

        assertThat(rename("abc.jpg", rule)).isEqualTo("abc.jpg")
    }

    @Test
    fun `test that invoke returns the name when the replace removes the whole folder name`() {
        val rule = BatchRenameRule.ReplaceText(find = "v1.0", replaceWith = " ")

        assertThat(rename("v1.0", rule, isFolder = true)).isEqualTo("v1.0")
    }

    @ParameterizedTest(name = "{0} with find \"{1}\" and replace \"{2}\" keeps the name")
    @MethodSource("dotNameCases")
    fun `test that invoke returns the name when the result is a dot name`(
        name: String,
        find: String,
        replaceWith: String,
        isFolder: Boolean,
    ) {
        val rule = BatchRenameRule.ReplaceText(find = find, replaceWith = replaceWith)

        assertThat(rename(name, rule, isFolder)).isEqualTo(name)
    }

    private fun dotNameCases() = listOf(
        Arguments.of("ab", "ab", ".", true),
        Arguments.of("ab", "ab", "..", true),
        Arguments.of("ab.txt", "ab.txt", "..", false),
    )

    @Test
    fun `test that invoke adds text before the base name`() {
        val rule = BatchRenameRule.AddText("2026_", BatchRenameTextPosition.BeforeName)

        assertThat(rename("a.jpg", rule)).isEqualTo("2026_a.jpg")
    }

    @Test
    fun `test that invoke adds text after the base name exactly as typed`() {
        val rule = BatchRenameRule.AddText("_Curaçao 2026", BatchRenameTextPosition.AfterName)

        assertThat(rename("Holiday beach.jpg", rule)).isEqualTo("Holiday beach_Curaçao 2026.jpg")
    }

    @Test
    fun `test that invoke adds text after the last base name part`() {
        val rule = BatchRenameRule.AddText("_old", BatchRenameTextPosition.AfterName)

        assertThat(rename("a.tar.gz", rule)).isEqualTo("a.tar_old.gz")
    }

    @Test
    fun `test that invoke changes the full folder name`() {
        val rule = BatchRenameRule.AddText("_old", BatchRenameTextPosition.AfterName)

        assertThat(rename("v1.2", rule, isFolder = true)).isEqualTo("v1.2_old")
    }

    @Test
    fun `test that invoke keeps a leading dot as part of the base name`() {
        val rule = BatchRenameRule.AddText("_old", BatchRenameTextPosition.AfterName)

        assertThat(rename(".config", rule)).isEqualTo(".config_old")
    }
}
