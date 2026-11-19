package mega.privacy.android.data.test.gateway

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.test.state.FakeAccountState
import mega.privacy.android.data.test.stub.StubMegaNode
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Documents how [FakeMegaApiGateway] defaults are backed by [FakeMegaApiGateway.account] and
 * [FakeMegaApiGateway.nodeTree]: mutating the state objects changes what the fake answers.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FakeMegaApiGatewayStateTest {

    private lateinit var underTest: FakeMegaApiGateway

    @BeforeEach
    fun setUp() {
        underTest = FakeMegaApiGateway()
    }

    @Test
    fun `test that account reads return the seeded defaults when nothing is configured`() {
        assertThat(underTest.myUserHandle).isEqualTo(111L)
        assertThat(underTest.getMyUserHandleBinary()).isEqualTo(111L)
        assertThat(underTest.accountEmail).isEqualTo("test@mega.nz")
        assertThat(underTest.dumpSession).isEqualTo(FakeAccountState.DEFAULT_SESSION)
        assertThat(underTest.myCredentials).isEqualTo("fake-credentials")
        assertThat(underTest.isBusinessAccount).isFalse()
        assertThat(underTest.isAchievementsEnabled).isTrue()
        assertThat(underTest.isEphemeralPlusPlus).isFalse()
    }

    @Test
    fun `test that myUser carries the account handle and email when logged in`() {
        val user = underTest.myUser

        assertThat(user).isNotNull()
        assertThat(user?.handle).isEqualTo(111L)
        assertThat(user?.email).isEqualTo("test@mega.nz")
    }

    @Test
    fun `test that account reads change when account state is mutated`() = runTest {
        underTest.account.myUserHandle = 42L
        underTest.account.email = "other@mega.nz"
        underTest.account.session = "other-session"

        assertThat(underTest.myUserHandle).isEqualTo(42L)
        assertThat(underTest.accountEmail).isEqualTo("other@mega.nz")
        assertThat(underTest.dumpSession).isEqualTo("other-session")
        assertThat(underTest.getAccountAuth()).isEqualTo("other-session")
        assertThat(underTest.myUser?.email).isEqualTo("other@mega.nz")
    }

    @Test
    fun `test that session gated reads return null when the account is logged out`() {
        underTest.account.isLoggedIn = false

        assertThat(underTest.accountEmail).isNull()
        assertThat(underTest.dumpSession).isNull()
        assertThat(underTest.myCredentials).isNull()
        assertThat(underTest.myUser).isNull()
    }

    @Test
    fun `test that getLoggedInUser returns null when the account is logged out`() = runTest {
        underTest.account.isLoggedIn = false

        assertThat(underTest.getLoggedInUser()).isNull()
    }

    @Test
    fun `test that isMegaApiLoggedIn reflects the account login state`() {
        assertThat(underTest.isMegaApiLoggedIn()).isEqualTo(3)

        underTest.account.isLoggedIn = false

        assertThat(underTest.isMegaApiLoggedIn()).isEqualTo(0)
    }

    @Test
    fun `test that business status switches when the account becomes a business account`() =
        runTest {
            assertThat(underTest.businessStatus)
                .isEqualTo(MegaApiJava.BUSINESS_STATUS_INACTIVE)
            assertThat(underTest.getBusinessStatus())
                .isEqualTo(MegaApiJava.BUSINESS_STATUS_INACTIVE)

            underTest.account.isBusinessAccount = true

            assertThat(underTest.isBusinessAccount).isTrue()
            assertThat(underTest.businessStatus).isEqualTo(MegaApiJava.BUSINESS_STATUS_ACTIVE)
            assertThat(underTest.getBusinessStatus()).isEqualTo(MegaApiJava.BUSINESS_STATUS_ACTIVE)
        }

    @Test
    fun `test that achievements reads reflect the account flag when it is disabled`() = runTest {
        underTest.account.isAchievementsEnabled = false

        assertThat(underTest.isAchievementsEnabled).isFalse()
        assertThat(underTest.areAccountAchievementsEnabled()).isFalse()
    }

    @Test
    fun `test that the seeded root nodes resolve when nothing is configured`() = runTest {
        assertThat(underTest.getRootNode()?.name).isEqualTo("Cloud Drive")
        assertThat(underTest.getRubbishBinNode()?.name).isEqualTo("Rubbish Bin")
        assertThat(underTest.getBackupsNode()?.name).isEqualTo("Vault")
    }

    @Test
    fun `test that getMegaNodeByHandle resolves nodes added to the tree`() = runTest {
        val node = StubMegaNode(handle = 10L, name = "photo.jpg", parentHandle = 1L)
        underTest.nodeTree.addNode(node, parentHandle = 1L)

        assertThat(underTest.getMegaNodeByHandle(10L)).isSameInstanceAs(node)
        assertThat(underTest.getMegaNodeByHandle(999L)).isNull()
    }

    @Test
    fun `test that getParentNode resolves through the tree when the node has a parent`() = runTest {
        val node = StubMegaNode(handle = 10L, name = "photo.jpg", parentHandle = 1L)
        underTest.nodeTree.addNode(node, parentHandle = 1L)

        assertThat(underTest.getParentNode(node)).isSameInstanceAs(underTest.nodeTree.rootNode)
    }

    @Test
    fun `test that getChildNode finds a child by name when it exists`() = runTest {
        val folder = StubMegaNode(handle = 20L, name = "Photos", parentHandle = 1L, isFolder = true)
        val file = StubMegaNode(handle = 21L, name = "a.jpg", parentHandle = 20L)
        underTest.nodeTree.addNode(folder, parentHandle = 1L)
        underTest.nodeTree.addNode(file, parentHandle = 20L)

        assertThat(underTest.getChildNode(folder, "a.jpg")).isSameInstanceAs(file)
        assertThat(underTest.getChildNode(folder, "missing.jpg")).isNull()
    }

    @Test
    fun `test that child counts and hasChildren reflect the tree when children are added`() =
        runTest {
            val root = underTest.nodeTree.rootNode
            underTest.nodeTree.addNode(
                StubMegaNode(handle = 30L, name = "folder", parentHandle = 1L, isFolder = true),
                parentHandle = 1L,
            )
            underTest.nodeTree.addNode(
                StubMegaNode(handle = 31L, name = "file", parentHandle = 1L),
                parentHandle = 1L,
            )

            assertThat(underTest.hasChildren(root)).isTrue()
            assertThat(underTest.hasChildren(underTest.nodeTree.rubbishBinNode)).isFalse()
        }

    @Test
    fun `test that getFolderDirectChildInfo counts the direct child folders and files`() =
        runTest {
            val root = underTest.nodeTree.rootNode
            addChild(handle = 30L, parentHandle = 1L, isFolder = true)
            addChild(handle = 31L, parentHandle = 1L)
            addChild(handle = 32L, parentHandle = 1L)
            addChild(handle = 33L, parentHandle = 30L)

            val info = underTest.getFolderDirectChildInfo(
                node = root,
                excludeSensitives = false,
                queryMimeTypeNum = false,
            )

            assertThat(info?.error).isEqualTo(MegaError.API_OK)
            assertThat(info?.numFolders).isEqualTo(1)
            assertThat(info?.numFiles).isEqualTo(2)
            assertThat(info?.totalNum).isEqualTo(3)
        }

    @Test
    fun `test that getFolderDirectChildInfo leaves out sensitive children when excludeSensitives is true`() =
        runTest {
            val root = underTest.nodeTree.rootNode
            addChild(handle = 30L, parentHandle = 1L, isFolder = true, isMarkedSensitive = true)
            addChild(handle = 31L, parentHandle = 1L)
            addChild(handle = 32L, parentHandle = 1L, isMarkedSensitive = true)

            val excluded = underTest.getFolderDirectChildInfo(
                node = root,
                excludeSensitives = true,
                queryMimeTypeNum = false,
            )
            val included = underTest.getFolderDirectChildInfo(
                node = root,
                excludeSensitives = false,
                queryMimeTypeNum = false,
            )

            assertThat(excluded?.numFolders).isEqualTo(0)
            assertThat(excluded?.numFiles).isEqualTo(1)
            assertThat(included?.numFolders).isEqualTo(1)
            assertThat(included?.numFiles).isEqualTo(2)
        }

    @Test
    fun `test that getFolderDirectChildInfo returns zero counts when the folder inherits sensitivity and excludeSensitives is true`() =
        runTest {
            addChild(handle = 30L, parentHandle = 1L, isFolder = true, isMarkedSensitive = true)
            addChild(handle = 31L, parentHandle = 30L, isFolder = true)
            addChild(handle = 32L, parentHandle = 31L)

            val info = underTest.getFolderDirectChildInfo(
                node = underTest.nodeTree.nodeByHandle(31L)!!,
                excludeSensitives = true,
                queryMimeTypeNum = false,
            )

            assertThat(info?.error).isEqualTo(MegaError.API_OK)
            assertThat(info?.totalNum).isEqualTo(0)
        }

    @Test
    fun `test that getFolderDirectChildInfo returns an error when the node is a file`() = runTest {
        addChild(handle = 31L, parentHandle = 1L)

        val info = underTest.getFolderDirectChildInfo(
            node = underTest.nodeTree.nodeByHandle(31L)!!,
            excludeSensitives = false,
            queryMimeTypeNum = false,
        )

        assertThat(info?.error).isEqualTo(MegaError.API_EARGS)
    }

    private fun addChild(
        handle: Long,
        parentHandle: Long,
        isFolder: Boolean = false,
        isMarkedSensitive: Boolean = false,
    ) = underTest.nodeTree.addNode(
        StubMegaNode(
            handle = handle,
            name = "node-$handle",
            parentHandle = parentHandle,
            isFolder = isFolder,
            isMarkedSensitive = isMarkedSensitive,
        ),
        parentHandle = parentHandle,
    )

    @Test
    fun `test that isInRubbish walks the parent chain when the node is under the rubbish root`() =
        runTest {
            val node = StubMegaNode(handle = 40L, name = "deleted.txt", parentHandle = 2L)
            underTest.nodeTree.addNode(node, parentHandle = 2L)

            assertThat(underTest.isInRubbish(node)).isTrue()
            assertThat(underTest.isInCloudDrive(node)).isFalse()
            assertThat(underTest.isInBackups(node)).isFalse()
        }

    @Test
    fun `test that isInCloudDrive resolves nested nodes when they are under the root`() = runTest {
        val folder = StubMegaNode(handle = 50L, name = "docs", parentHandle = 1L, isFolder = true)
        val nested = StubMegaNode(handle = 51L, name = "cv.pdf", parentHandle = 50L)
        underTest.nodeTree.addNode(folder, parentHandle = 1L)
        underTest.nodeTree.addNode(nested, parentHandle = 50L)

        assertThat(underTest.isInCloudDrive(nested)).isTrue()
        assertThat(underTest.isInBackups(nested)).isFalse()
    }

    @Test
    fun `test that getNodePathByHandle returns a slash prefixed name when the node exists`() =
        runTest {
            underTest.nodeTree.addNode(
                StubMegaNode(handle = 60L, name = "movie.mp4", parentHandle = 1L),
                parentHandle = 1L,
            )

            assertThat(underTest.getNodePathByHandle(60L)).isEqualTo("/movie.mp4")
            assertThat(underTest.getNodePathByHandle(999L)).isNull()
        }

    @Test
    fun `test that handle base64 encoding round trips when decoded back`() {
        val encoded = underTest.handleToBase64(12345L)

        assertThat(underTest.base64ToHandle(encoded)).isEqualTo(12345L)
    }

    @Test
    fun `test that base64ToHandle returns the invalid handle when input is not decodable`() {
        assertThat(underTest.base64ToHandle("!!not-base64!!"))
            .isEqualTo(MegaApiJava.INVALID_HANDLE)
    }

    @Test
    fun `test that resetToDefaults restores account and tree state when both were mutated`() =
        runTest {
            underTest.account.isLoggedIn = false
            underTest.account.email = "other@mega.nz"
            underTest.account.isBusinessAccount = true
            underTest.nodeTree.addNode(
                StubMegaNode(handle = 70L, name = "temp", parentHandle = 1L),
                parentHandle = 1L,
            )

            underTest.resetToDefaults()

            assertThat(underTest.accountEmail).isEqualTo("test@mega.nz")
            assertThat(underTest.isBusinessAccount).isFalse()
            assertThat(underTest.getMegaNodeByHandle(70L)).isNull()
            assertThat(underTest.getRootNode()?.name).isEqualTo("Cloud Drive")
        }
}
