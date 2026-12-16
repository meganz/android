package mega.privacy.android.app.presentation.notification.model.extensions

import android.content.Context
import android.content.res.Resources
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import mega.privacy.android.domain.entity.Contact
import mega.privacy.android.domain.entity.FileRequestUploadAlert
import mega.privacy.android.domain.entity.LinkActivityAlert
import mega.privacy.android.domain.entity.NewSharedNodesAlert
import mega.privacy.android.domain.entity.PaymentFailedAlert
import mega.privacy.android.domain.entity.PaymentReminderAlert
import mega.privacy.android.domain.entity.PaymentSucceededAlert
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TitleTest {

    private val context = mock<Context>()
    private val resources = mock<Resources>()

    @BeforeEach
    fun cleanUp() {
        reset(context, resources)
        whenever(context.resources) doReturn resources
    }

    @Test
    fun `test that link activity alert title is the node name when the alert resolved to a node`() {
        val actual = linkActivityAlert(name = NODE_NAME).title()(context)

        assertThat(actual).isEqualTo(NODE_NAME)
    }

    @Test
    fun `test that link activity alert title falls back to the counts when the alert has no node name`() {
        stubLinkActivityCounts()

        val actual = linkActivityAlert(name = null).title()(context)

        assertThat(actual).isEqualTo(EXPECTED)
    }

    @Test
    fun `test that file request upload alert title is the folder name when the alert resolved to a folder`() {
        val actual = fileRequestUploadAlert(name = FOLDER_NAME).title()(context)

        assertThat(actual).isEqualTo(FOLDER_NAME)
    }

    @Test
    fun `test that file request upload alert title falls back to the counts when the alert has no folder name`() {
        stubFileRequestCounts()

        val actual = fileRequestUploadAlert(name = null).title()(context)

        assertThat(actual).isEqualTo(FILES)
    }

    @Test
    fun `test that new shared nodes alert title is the added files without a name when the user is unknown`() {
        stubFileRequestCounts()

        val actual = newSharedNodesAlert(email = null).title()(context)

        assertThat(actual).isEqualTo(FILES)
    }

    @Test
    fun `test that new shared nodes alert title contains the email when the user is known`() {
        whenever(
            resources.getQuantityString(
                R.plurals.subtitle_notification_added_files,
                FILE_COUNT,
                EMAIL,
                FILE_COUNT,
            )
        ) doReturn EXPECTED

        val actual = newSharedNodesAlert(email = EMAIL).title()(context)

        assertThat(actual).isEqualTo(EXPECTED)
    }

    @Test
    fun `test that payment succeeded alert title is the localised resource formatted with the plan name`() {
        whenever(
            context.getString(sharedR.string.notifications_payment_succeeded_title, PLAN_NAME)
        ) doReturn EXPECTED

        val actual = paymentSucceededAlert(planName = PLAN_NAME).title()(context)

        assertThat(actual).isEqualTo(EXPECTED)
    }

    @Test
    fun `test that payment failed alert title is the localised resource formatted with the plan name`() {
        whenever(
            context.getString(sharedR.string.notifications_payment_failed_title, PLAN_NAME)
        ) doReturn EXPECTED

        val actual = paymentFailedAlert(planName = PLAN_NAME).title()(context)

        assertThat(actual).isEqualTo(EXPECTED)
    }

    @Test
    fun `test that payment reminder alert title uses the will expire plural when the plan has not expired yet`() {
        val nowInSeconds = System.currentTimeMillis() / 1000
        val daysRemaining = 5
        val endTimestamp = nowInSeconds + daysRemaining * SECONDS_IN_A_DAY + HALF_DAY_MARGIN
        whenever(
            resources.getQuantityString(
                sharedR.plurals.notifications_payment_reminder_will_expire,
                daysRemaining,
                daysRemaining,
            )
        ) doReturn EXPECTED

        val actual = paymentReminderAlert(endTimestamp = endTimestamp).title()(context)

        assertThat(actual).isEqualTo(EXPECTED)
    }

    @Test
    fun `test that payment reminder alert title uses the expired plural when the plan has already expired`() {
        val nowInSeconds = System.currentTimeMillis() / 1000
        val daysAgo = 3
        val endTimestamp = nowInSeconds - daysAgo * SECONDS_IN_A_DAY - HALF_DAY_MARGIN
        whenever(
            resources.getQuantityString(
                sharedR.plurals.notifications_payment_reminder_expired,
                daysAgo,
                daysAgo,
            )
        ) doReturn EXPECTED

        val actual = paymentReminderAlert(endTimestamp = endTimestamp).title()(context)

        assertThat(actual).isEqualTo(EXPECTED)
    }

    private fun newSharedNodesAlert(email: String?) = NewSharedNodesAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        nodeId = NODE_ID,
        folderCount = 0,
        fileCount = FILE_COUNT,
        contact = Contact(userId = 1L, email = email),
        destination = null,
    )

    private fun paymentSucceededAlert(planName: String?) = PaymentSucceededAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        heading = SDK_HEADING,
        planName = planName,
    )

    private fun paymentFailedAlert(planName: String?) = PaymentFailedAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        heading = SDK_HEADING,
        planName = planName,
    )

    private fun paymentReminderAlert(endTimestamp: Long) = PaymentReminderAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        heading = SDK_HEADING,
        endTimestamp = endTimestamp,
    )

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

    private fun fileRequestUploadAlert(name: String?) = FileRequestUploadAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        nodeId = NODE_ID,
        name = name,
        path = null,
        folderCount = 0,
        fileCount = FILE_COUNT,
        destination = null,
    )

    private companion object {
        const val ID = 1L
        const val CREATED_TIME = 0L
        const val SECONDS_IN_A_DAY = 86400L
        const val HALF_DAY_MARGIN = 43200L
        const val EXPECTED = "expected"
        const val PLAN_NAME = "Pro I"
        const val EMAIL = "user@example.com"
        const val NODE_ID = 7L
        const val NODE_NAME = "photo.jpg"
        const val FOLDER_NAME = "Drop box"
        const val VIEW_COUNT = 3
        const val DOWNLOAD_COUNT = 1
        const val FILE_COUNT = 2
        const val VIEWS = "3 views"
        const val DOWNLOADS = "1 download"
        const val FILES = "Added 2 files"
        const val SDK_HEADING = "hardcoded SDK heading"
    }
}
