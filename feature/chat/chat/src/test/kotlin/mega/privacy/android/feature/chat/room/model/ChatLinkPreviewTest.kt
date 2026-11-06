package mega.privacy.android.feature.chat.room.model

import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.components.contact.state.ContactItemStatus
import org.junit.jupiter.api.Test

class ChatLinkPreviewTest {

    @Test
    fun `test that toString of Contact does not contain the link or the personal data`() {
        val text = ChatLinkPreview.Contact(
            link = LINK,
            userHandle = 1L,
            email = EMAIL,
            fullName = NAME,
            isContact = true,
            status = ContactItemStatus.Online,
            avatar = ChatSenderAvatar(name = NAME, imageFilePath = PATH, color = null),
        ).toString()

        assertThat(text).doesNotContain(LINK)
        assertThat(text).doesNotContain(EMAIL)
        assertThat(text).doesNotContain(NAME)
        assertThat(text).doesNotContain(PATH)
    }

    @Test
    fun `test that toString of Chat does not contain the link or the title`() {
        val text = ChatLinkPreview.Chat(
            link = LINK,
            chatId = 1L,
            title = NAME,
            numberOfParticipants = 2L,
        ).toString()

        assertThat(text).doesNotContain(LINK)
        assertThat(text).doesNotContain(NAME)
    }

    @Test
    fun `test that toString of Folder does not contain the link or the folder name`() {
        val text = ChatLinkPreview.Folder(
            link = LINK,
            folderName = NAME,
            numberOfFolders = 1,
            numberOfFiles = 2,
            size = 3L,
        ).toString()

        assertThat(text).doesNotContain(LINK)
        assertThat(text).doesNotContain(NAME)
    }

    @Test
    fun `test that toString of File does not contain the link or the file name`() {
        val text = ChatLinkPreview.File(
            link = LINK,
            fileName = NAME,
            size = 3L,
            iconRes = 4,
        ).toString()

        assertThat(text).doesNotContain(LINK)
        assertThat(text).doesNotContain(NAME)
    }

    private companion object {
        const val LINK = "https://mega.nz/secret#key"
        const val EMAIL = "secret@mega.co.nz"
        const val NAME = "Secret name"
        const val PATH = "/secret/path.jpg"
    }
}
