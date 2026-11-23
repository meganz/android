package mega.privacy.android.data.database.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.database.MegaDatabase
import mega.privacy.android.data.database.entity.ChatPendingChangesEntity
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatPendingChangesDaoTest {
    private lateinit var chatPendingChangesDao: ChatPendingChangesDao
    private lateinit var db: MegaDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(
            context, MegaDatabase::class.java
        ).build()
        chatPendingChangesDao = db.chatPendingChangesDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun `test that deleteAllChatPendingChanges removes the draft message of every chat`() =
        runTest {
            chatPendingChangesDao.upsertChatPendingChanges(
                ChatPendingChangesEntity(chatId = 1L, draftMessage = "draft 1")
            )
            chatPendingChangesDao.upsertChatPendingChanges(
                ChatPendingChangesEntity(
                    chatId = 2L,
                    draftMessage = "draft 2",
                    editingMessageId = 3L,
                )
            )

            chatPendingChangesDao.deleteAllChatPendingChanges()

            assertThat(chatPendingChangesDao.getChatPendingChanges(1L).first()).isNull()
            assertThat(chatPendingChangesDao.getChatPendingChanges(2L).first()).isNull()
        }
}
