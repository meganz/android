package mega.privacy.android.app.presentation.notification.model.extensions

import android.content.Context
import android.content.res.Resources
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.FileRequestUploadAlert
import mega.privacy.android.domain.entity.LinkActivityAlert
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DescriptionTest {

    private val context = mock<Context>()
    private val resources = mock<Resources>()

    @BeforeEach
    fun cleanUp() {
        reset(context, resources)
        whenever(context.resources) doReturn resources
    }

    @Test
    fun `test that link activity alert description is the view and download counts when the alert has a node name`() {
        stubLinkActivityCounts()

        val actual = linkActivityAlert(name = NODE_NAME).description()(context)

        assertThat(actual).isEqualTo(EXPECTED)
    }

    @Test
    fun `test that link activity alert description is null when the alert has no node name`() {
        stubLinkActivityCounts()

        val actual = linkActivityAlert(name = null).description()(context)

        assertThat(actual).isNull()
    }

    @Test
    fun `test that file request upload alert description is the uploaded counts when the alert has a folder name`() {
        stubFileRequestCounts()

        val actual = fileRequestUploadAlert(name = FOLDER_NAME).description()(context)

        assertThat(actual).isEqualTo(FILES)
    }

    @Test
    fun `test that file request upload alert description is null when the alert has no folder name`() {
        stubFileRequestCounts()

        val actual = fileRequestUploadAlert(name = null).description()(context)

        assertThat(actual).isNull()
    }

    @Test
    fun `test that file request upload alert description joins both counts when folders and files were uploaded`() {
        whenever(
            resources.getQuantityString(
                sharedR.plurals.num_of_files_with_parameter,
                FILE_COUNT,
                FILE_COUNT,
            )
        ) doReturn FILE_COUNT_TEXT
        whenever(
            resources.getQuantityString(
                sharedR.plurals.num_of_folders_with_parameter,
                FOLDER_COUNT,
                FOLDER_COUNT,
            )
        ) doReturn FOLDER_COUNT_TEXT
        whenever(
            context.getString(
                sharedR.string.notifications_file_request_added_files_and_folders,
                FILE_COUNT_TEXT,
                FOLDER_COUNT_TEXT,
            )
        ) doReturn FILES_AND_FOLDERS

        val actual = fileRequestUploadAlert(
            name = FOLDER_NAME,
            folderCount = FOLDER_COUNT,
        ).description()(context)

        assertThat(actual).isEqualTo(FILES_AND_FOLDERS)
    }

    @Test
    fun `test that file request upload alert description is the folder count when only folders were uploaded`() {
        whenever(
            resources.getQuantityString(
                sharedR.plurals.notifications_file_request_added_folders,
                FOLDER_COUNT,
                FOLDER_COUNT,
            )
        ) doReturn FOLDERS

        val actual = fileRequestUploadAlert(
            name = FOLDER_NAME,
            folderCount = FOLDER_COUNT,
            fileCount = 0,
        ).description()(context)

        assertThat(actual).isEqualTo(FOLDERS)
    }

    private fun stubLinkActivityCounts() {
        whenever(
            resources.getQuantityString(
                sharedR.plurals.notifications_link_activity_views,
                VIEW_COUNT,
                VIEW_COUNT,
            )
        ) doReturn VIEWS
        whenever(
            resources.getQuantityString(
                sharedR.plurals.notifications_link_activity_downloads,
                DOWNLOAD_COUNT,
                DOWNLOAD_COUNT,
            )
        ) doReturn DOWNLOADS
        whenever(
            context.getString(
                sharedR.string.notifications_link_activity_message,
                VIEWS,
                DOWNLOADS,
            )
        ) doReturn EXPECTED
    }

    private fun stubFileRequestCounts() {
        whenever(
            resources.getQuantityString(
                sharedR.plurals.notifications_file_request_added_files,
                FILE_COUNT,
                FILE_COUNT,
            )
        ) doReturn FILES
    }

    private fun linkActivityAlert(name: String?) = LinkActivityAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        rootNodeId = NODE_ID,
        name = name,
        path = null,
        viewCount = VIEW_COUNT,
        downloadCount = DOWNLOAD_COUNT,
        destination = null,
    )

    private fun fileRequestUploadAlert(
        name: String?,
        folderCount: Int = 0,
        fileCount: Int = FILE_COUNT,
    ) =
        FileRequestUploadAlert(
            id = ID,
            seen = false,
            createdTime = CREATED_TIME,
            isOwnChange = false,
            nodeId = NODE_ID,
            name = name,
            path = null,
            folderCount = folderCount,
            fileCount = fileCount,
            destination = null,
        )

    private companion object {
        const val ID = 1L
        const val CREATED_TIME = 0L
        const val NODE_ID = 7L
        const val NODE_NAME = "photo.jpg"
        const val FOLDER_NAME = "Drop box"
        const val VIEW_COUNT = 3
        const val DOWNLOAD_COUNT = 1
        const val FILE_COUNT = 2
        const val FOLDER_COUNT = 1
        const val VIEWS = "3 views"
        const val DOWNLOADS = "1 download"
        const val FILES = "Added 2 files"
        const val FOLDERS = "Added 1 folder"
        const val FILE_COUNT_TEXT = "2 files"
        const val FOLDER_COUNT_TEXT = "1 folder"
        const val FILES_AND_FOLDERS = "Added 2 files and 1 folder"
        const val EXPECTED = "expected"
    }
}
