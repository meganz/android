package mega.privacy.android.app.presentation.notification.model.extensions

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.Contact
import mega.privacy.android.domain.entity.FileRequestUploadAlert
import mega.privacy.android.domain.entity.LinkActivityAlert
import mega.privacy.android.domain.entity.NewShareAlert
import mega.privacy.android.domain.entity.TakeDownAlert
import mega.privacy.android.domain.entity.TakeDownReinstatedAlert
import mega.privacy.android.domain.entity.UserAlertDestination
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.RubbishBinNavKey
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DestinationTest {

    @Test
    fun `test that link activity alerts open the cloud drive at the root node`() {
        val actual = linkActivityAlert(UserAlertDestination.CloudDrive).destination()

        assertThat(actual).isEqualTo(CloudDriveNavKey(ROOT_NODE_ID))
    }

    @Test
    fun `test that link activity alerts open the rubbish bin when the node was deleted`() {
        val actual = linkActivityAlert(UserAlertDestination.RubbishBin).destination()

        assertThat(actual).isEqualTo(RubbishBinNavKey(ROOT_NODE_ID))
    }

    @Test
    fun `test that link activity alerts open the incoming shares when the node is shared`() {
        val actual = linkActivityAlert(UserAlertDestination.IncomingShares).destination()

        assertThat(actual).isEqualTo(
            CloudDriveNavKey(
                nodeHandle = ROOT_NODE_ID,
                nodeSourceType = NodeSourceType.INCOMING_SHARES
            )
        )
    }

    @Test
    fun `test that link activity alerts have no destination when the node is unknown`() {
        val actual = linkActivityAlert(destination = null).destination()

        assertThat(actual).isNull()
    }

    @Test
    fun `test that link activity alerts have no destination when the root node is null`() {
        val actual =
            linkActivityAlert(UserAlertDestination.CloudDrive, rootNodeId = null).destination()

        assertThat(actual).isNull()
    }

    @Test
    fun `test that file request upload alerts open the cloud drive at the uploaded folder`() {
        val actual = fileRequestUploadAlert(UserAlertDestination.CloudDrive).destination()

        assertThat(actual).isEqualTo(CloudDriveNavKey(NODE_ID))
    }

    @Test
    fun `test that file request upload alerts open the rubbish bin when the folder was deleted`() {
        val actual = fileRequestUploadAlert(UserAlertDestination.RubbishBin).destination()

        assertThat(actual).isEqualTo(RubbishBinNavKey(NODE_ID))
    }

    @Test
    fun `test that file request upload alerts open the incoming shares when the folder is shared`() {
        val actual = fileRequestUploadAlert(UserAlertDestination.IncomingShares).destination()

        assertThat(actual).isEqualTo(
            CloudDriveNavKey(
                nodeHandle = NODE_ID,
                nodeSourceType = NodeSourceType.INCOMING_SHARES
            )
        )
    }

    @Test
    fun `test that file request upload alerts have no destination when the folder is unknown`() {
        val actual = fileRequestUploadAlert(destination = null).destination()

        assertThat(actual).isNull()
    }

    @Test
    fun `test that file request upload alerts have no destination when the node is null`() {
        val actual =
            fileRequestUploadAlert(UserAlertDestination.CloudDrive, nodeId = null).destination()

        assertThat(actual).isNull()
    }

    @Test
    fun `test that take down alerts open the destination of their root node`() {
        UserAlertDestination.entries.forEach { destination ->
            val actual = takeDownAlert(destination).destination()

            assertThat(actual).isEqualTo(expectedNavKey(destination, ROOT_NODE_ID))
        }
    }

    @Test
    fun `test that take down reinstated alerts open the destination of their root node`() {
        UserAlertDestination.entries.forEach { destination ->
            val actual = takeDownReinstatedAlert(destination).destination()

            assertThat(actual).isEqualTo(expectedNavKey(destination, ROOT_NODE_ID))
        }
    }

    @Test
    fun `test that incoming share alerts open the destination of their node`() {
        UserAlertDestination.entries.forEach { destination ->
            val actual = newShareAlert(destination).destination()

            assertThat(actual).isEqualTo(expectedNavKey(destination, NODE_ID))
        }
    }

    @Test
    fun `test that take down alerts have no destination when the node is unknown`() {
        val actual = takeDownAlert(destination = null).destination()

        assertThat(actual).isNull()
    }

    @Test
    fun `test that take down reinstated alerts have no destination when the node is unknown`() {
        val actual = takeDownReinstatedAlert(destination = null).destination()

        assertThat(actual).isNull()
    }

    @Test
    fun `test that take down alerts have no destination when the root node is null`() {
        val actual =
            takeDownAlert(UserAlertDestination.CloudDrive, rootNodeId = null).destination()

        assertThat(actual).isNull()
    }

    @Test
    fun `test that incoming share alerts have no destination when the node is null`() {
        val actual = newShareAlert(UserAlertDestination.CloudDrive, nodeId = null).destination()

        assertThat(actual).isNull()
    }

    private fun expectedNavKey(destination: UserAlertDestination, handle: Long) =
        when (destination) {
            UserAlertDestination.CloudDrive -> CloudDriveNavKey(handle)
            UserAlertDestination.RubbishBin -> RubbishBinNavKey(handle)
            UserAlertDestination.IncomingShares -> CloudDriveNavKey(
                nodeHandle = handle,
                nodeSourceType = NodeSourceType.INCOMING_SHARES
            )
        }

    private fun takeDownAlert(
        destination: UserAlertDestination?,
        rootNodeId: Long? = ROOT_NODE_ID,
    ) = TakeDownAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        heading = null,
        rootNodeId = rootNodeId,
        name = "taken down.pdf",
        path = null,
        destination = destination,
    )

    private fun takeDownReinstatedAlert(destination: UserAlertDestination?) =
        TakeDownReinstatedAlert(
            id = ID,
            seen = false,
            createdTime = CREATED_TIME,
            isOwnChange = false,
            heading = null,
            rootNodeId = ROOT_NODE_ID,
            name = "reinstated.pdf",
            path = null,
            destination = destination,
        )

    private fun newShareAlert(
        destination: UserAlertDestination?,
        nodeId: Long? = NODE_ID,
    ) = NewShareAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        nodeId = nodeId,
        contact = Contact(userId = 2L, email = "test@mega.co.nz"),
        destination = destination,
    )

    private fun linkActivityAlert(
        destination: UserAlertDestination?,
        rootNodeId: Long? = ROOT_NODE_ID,
    ) = LinkActivityAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        rootNodeId = rootNodeId,
        name = "holiday.jpg",
        path = null,
        viewCount = 3,
        downloadCount = 1,
        destination = destination,
    )

    private fun fileRequestUploadAlert(
        destination: UserAlertDestination?,
        nodeId: Long? = NODE_ID,
    ) = FileRequestUploadAlert(
        id = ID,
        seen = false,
        createdTime = CREATED_TIME,
        isOwnChange = false,
        nodeId = nodeId,
        name = "Client uploads",
        path = null,
        folderCount = 0,
        fileCount = 2,
        destination = destination,
    )

    private companion object {
        const val ID = 1L
        const val CREATED_TIME = 0L
        const val ROOT_NODE_ID = 7L
        const val NODE_ID = 21L
    }
}
