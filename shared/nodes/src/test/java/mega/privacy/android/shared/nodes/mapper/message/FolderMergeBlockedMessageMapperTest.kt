package mega.privacy.android.shared.nodes.mapper.message

import android.content.Context
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.shared.resources.R as SharedR
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class FolderMergeBlockedMessageMapperTest {

    private val context = mock<Context> {
        on {
            getString(SharedR.string.name_collision_folder_merge_blocked_message, "Photos")
        } doReturn "“Photos” can’t be merged"
        on {
            getString(SharedR.string.name_collision_folder_merge_blocked_message, "Music")
        } doReturn "“Music” can’t be merged"
    }

    private val underTest = FolderMergeBlockedMessageMapper(context)

    @Test
    fun `test that invoke returns null when no folder is blocked`() {
        assertThat(underTest(emptyList())).isNull()
    }

    @Test
    fun `test that invoke returns the message with the folder name when one folder is blocked`() {
        assertThat(underTest(listOf("Photos"))).isEqualTo("“Photos” can’t be merged")
    }

    @Test
    fun `test that invoke returns one line for each folder when more folders are blocked`() {
        assertThat(underTest(listOf("Photos", "Music")))
            .isEqualTo("“Photos” can’t be merged\n“Music” can’t be merged")
    }
}
