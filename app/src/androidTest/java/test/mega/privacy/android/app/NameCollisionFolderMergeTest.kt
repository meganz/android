package mega.privacy.android.app

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.app.NameCollisionFixtures.LAUNCH_ID
import mega.privacy.android.app.NameCollisionFixtures.LAUNCH_TIMEOUT
import mega.privacy.android.app.NameCollisionFixtures.LOAD_TIMEOUT
import mega.privacy.android.app.NameCollisionFixtures.TIMESTAMP
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.appstate.content.navigation.NavigationResultManager
import mega.privacy.android.app.boot.TestAppBoot
import mega.privacy.android.app.di.FakeFeatureFlagValueProvider
import mega.privacy.android.data.test.gateway.FakeMegaApiGateway
import mega.privacy.android.data.test.stub.StubMegaNode
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.GetSpecificAccountDetailUseCase
import mega.privacy.android.domain.usecase.login.SaveAccountCredentialsUseCase
import mega.privacy.android.navigation.destination.NameCollisionNavKey
import mega.privacy.android.shared.nodes.namecollision.NameCollisionArgs
import mega.privacy.android.shared.nodes.namecollision.NameCollisionLaunchSourceHolder
import mega.privacy.android.shared.nodes.namecollision.NameCollisionOutcome
import mega.privacy.android.shared.nodes.namecollision.view.DUPLICATE_ITEMS_BODY_TAG
import mega.privacy.android.shared.nodes.namecollision.view.DUPLICATE_ITEMS_BUTTON_GROUP_TAG
import mega.privacy.android.shared.nodes.namecollision.view.DUPLICATE_ITEMS_OPTION_REPLACE_TAG
import mega.privacy.android.shared.nodes.namecollision.view.DUPLICATE_ITEMS_OPTION_SKIP_TAG
import mega.privacy.android.shared.nodes.namecollision.view.DUPLICATE_ITEMS_SCREEN_TAG
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaNode
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import timber.log.Timber
import javax.inject.Inject

/**
 * Full-app instrumented tests for the folder merge of the name-collision flow, behind
 * [ApiFeatures.NameCollisionFolderMerge]: the user copies or moves `Source/Pics` into `Dest`, which
 * already has a `Pics` folder, and picks "Merge folders" on the duplicate items screen.
 *
 * Like [DuplicateItemsScreenTest], each test stores the folder collision in the
 * [NameCollisionLaunchSourceHolder] and opens [MegaActivity] straight on the matching
 * [NameCollisionNavKey], with [ApiFeatures.NameCollisionRedesign] on (its production value), so the
 * redesigned duplicate items screen is driven. The copy or move picker is not driven, because it
 * only produces the collision that the tests seed. Everything below the screen is real and runs
 * against the `:data-test` fake SDK gateway. The fake applies each copy and move to its node tree
 * ([FakeMegaApiGateway.appliesNodeCommandsToTree]), because the merge reads the tree again in the
 * same coroutine: to plan the nested folders and to find the empty source folders after a move.
 *
 * The tests assert on the recorded gateway invocations, on the resulting fake node tree, and on the
 * [NameCollisionOutcome] the screen returns to its caller through the [NavigationResultManager]. The
 * caller shows the outcome message in a snackbar, so the blocked-merge message is asserted on the
 * outcome.
 */
@HiltAndroidTest
class NameCollisionFolderMergeTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var fakeMegaApi: FakeMegaApiGateway

    @Inject
    lateinit var fakeFlags: FakeFeatureFlagValueProvider

    @Inject
    lateinit var launchSourceHolder: NameCollisionLaunchSourceHolder

    @Inject
    lateinit var navigationResultManager: NavigationResultManager

    @Inject
    lateinit var saveAccountCredentialsUseCase: SaveAccountCredentialsUseCase

    @Inject
    lateinit var getSpecificAccountDetailUseCase: GetSpecificAccountDetailUseCase

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private val targetContext get() = instrumentation.targetContext

    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    @Before
    fun setUp() {
        if (Timber.forest().isEmpty()) {
            Timber.plant(Timber.DebugTree())
        }
        hiltRule.inject()

        device.wakeUp()
        runCatching { device.executeShellCommand("wm dismiss-keyguard") }
        instrumentation.uiAutomation.grantRuntimePermission(
            targetContext.packageName,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )

        TestAppBoot.runCoreInitializers()

        fakeFlags.set(ApiFeatures.NameCollisionRedesign, true)
        fakeFlags.set(ApiFeatures.NameCollisionFolderMerge, true)

        fakeMegaApi.resetToDefaults()
        fakeMegaApi.appliesNodeCommandsToTree = true
        seedFolders()
        navigationResultManager.clearAllResults()

        runBlocking {
            saveAccountCredentialsUseCase()
            getSpecificAccountDetailUseCase(storage = true, transfer = true, pro = true)
        }
    }

    @After
    fun tearDown() {
        fakeFlags.clear()
        fakeMegaApi.resetToDefaults()
        navigationResultManager.clearAllResults()
    }

    @Test
    fun copyMergeCopiesTheChildIntoTheExistingFolderAndNotTheFolder() {
        addFile(SOURCE_ONLY_FILE, SOURCE_PICS)
        fakeMegaApi.clearInvocations()
        launchScreen(NodeNameCollisionType.COPY)

        mergePics(sharedR.string.general_copy)

        awaitNodeCommand("copyNode", SOURCE_ONLY_FILE.handle, DEST_PICS)
        assertCompleted()
        assertThat(commandsOn("copyNode", SOURCE_PICS)).isEmpty()
        assertThat(childNames(DEST_FOLDER)).containsExactly(PICS)
        assertThat(childNames(DEST_PICS))
            .containsExactly(DEST_ONLY_FILE.name, SOURCE_ONLY_FILE.name)
        assertThat(parentOf(SOURCE_ONLY_FILE.handle)).isEqualTo(SOURCE_PICS)
    }

    @Test
    fun moveMergeMovesTheChildAndSendsTheEmptySourceFolderToTheRubbishBin() {
        addFile(SOURCE_ONLY_FILE, SOURCE_PICS)
        fakeMegaApi.clearInvocations()
        launchScreen(NodeNameCollisionType.MOVE)

        mergePics(sharedR.string.general_move)

        awaitNodeCommand("moveNode", SOURCE_ONLY_FILE.handle, DEST_PICS)
        awaitNodeCommand("moveNode", SOURCE_PICS, fakeMegaApi.nodeTree.rubbishBinNode.handle)
        assertCompleted()
        assertThat(childNames(DEST_FOLDER)).containsExactly(PICS)
        assertThat(parentOf(SOURCE_ONLY_FILE.handle)).isEqualTo(DEST_PICS)
        assertThat(parentOf(SOURCE_PICS)).isEqualTo(fakeMegaApi.nodeTree.rubbishBinNode.handle)
    }

    @Test
    fun nestedFileCollisionsArePresentedNextAndSkippingThemKeepsTheSourceFolder() {
        addFile(SOURCE_ONLY_FILE, SOURCE_PICS)
        addFile(SOURCE_A, SOURCE_PICS)
        addFile(DEST_A, DEST_PICS)
        addFile(SOURCE_B, SOURCE_PICS)
        addFile(DEST_B, DEST_PICS)
        fakeMegaApi.clearInvocations()
        launchScreen(NodeNameCollisionType.MOVE)

        mergePics(sharedR.string.general_move)

        // The unmatched file is moved at once; the two matched files are presented next.
        awaitNodeCommand("moveNode", SOURCE_ONLY_FILE.handle, DEST_PICS)
        awaitFilePresented(SOURCE_A.name)
        device.awaitObject(duplicateCounter(index = 1, count = 2), LOAD_TIMEOUT, "counter-a")
        assertThat(navigationResultManager.currentOutcome()).isNull()
        choose(DUPLICATE_ITEMS_OPTION_SKIP_TAG, sharedR.string.general_move)

        awaitFilePresented(SOURCE_B.name)
        device.awaitObject(duplicateCounter(index = 2, count = 2), LOAD_TIMEOUT, "counter-b")
        choose(DUPLICATE_ITEMS_OPTION_SKIP_TAG, sharedR.string.general_move)

        assertCompleted()
        assertThat(commandsOn("moveNode", SOURCE_A.handle)).isEmpty()
        assertThat(commandsOn("moveNode", SOURCE_B.handle)).isEmpty()
        // The skipped files stay in the source folder, so it must not go to the rubbish bin.
        assertThat(commandsOn("moveNode", SOURCE_PICS)).isEmpty()
        assertThat(parentOf(SOURCE_PICS)).isEqualTo(SOURCE_FOLDER)
        assertThat(childNames(SOURCE_PICS)).containsExactly(SOURCE_A.name, SOURCE_B.name)
    }

    @Test
    fun nestedFolderAtDepthTwoIsMergedWithoutASecondPrompt() {
        addFolder(SOURCE_YEAR, SOURCE_PICS)
        addFolder(DEST_YEAR, DEST_PICS)
        addFile(SOURCE_YEAR_FILE, SOURCE_YEAR.handle)
        addFile(DEST_YEAR_FILE, DEST_YEAR.handle)
        fakeMegaApi.clearInvocations()
        launchScreen(NodeNameCollisionType.COPY)

        mergePics(sharedR.string.general_copy)

        awaitNodeCommand("copyNode", SOURCE_YEAR_FILE.handle, DEST_YEAR.handle)
        // The outcome closes the screen, so no prompt was shown for the nested folder.
        assertCompleted()
        assertThat(commandsOn("copyNode", SOURCE_PICS)).isEmpty()
        assertThat(commandsOn("copyNode", SOURCE_YEAR.handle)).isEmpty()
        assertThat(childNames(DEST_PICS)).containsExactly(DEST_ONLY_FILE.name, SOURCE_YEAR.name)
        assertThat(childNames(DEST_YEAR.handle))
            .containsExactly(DEST_YEAR_FILE.name, SOURCE_YEAR_FILE.name)
    }

    @Test
    fun moveMergeOfASharedFolderMovesNothingAndReturnsTheBlockedMessage() {
        fakeMegaApi.nodeTree.removeNode(SOURCE_PICS)
        fakeMegaApi.shares.addOutgoingShare(
            node = folderNode(SOURCE_PICS, PICS, SOURCE_FOLDER, isOutShare = true),
            userEmail = SHARE_CONTACT_EMAIL,
        )
        addFile(SOURCE_ONLY_FILE, SOURCE_PICS)
        fakeMegaApi.clearInvocations()
        launchScreen(NodeNameCollisionType.MOVE)

        mergePics(sharedR.string.general_move)

        val outcome = navigationResultManager.awaitOutcome()
        assertThat(outcome).isInstanceOf(NameCollisionOutcome.ActionCompleted::class.java)
        assertThat((outcome as NameCollisionOutcome.ActionCompleted).result.message).isEqualTo(
            targetContext.getString(sharedR.string.name_collision_folder_merge_blocked_message, PICS)
        )
        device.awaitGone(By.res(DUPLICATE_ITEMS_SCREEN_TAG), "duplicate-items-screen-closed")
        assertThat(fakeMegaApi.invocations.map { it.methodName }).doesNotContain("moveNode")
        assertThat(parentOf(SOURCE_ONLY_FILE.handle)).isEqualTo(SOURCE_PICS)
        assertThat(parentOf(SOURCE_PICS)).isEqualTo(SOURCE_FOLDER)
    }

    @Test
    fun copyMergeWithTheFlagOffCopiesTheFolderItself() {
        fakeFlags.set(ApiFeatures.NameCollisionFolderMerge, false)
        addFile(SOURCE_ONLY_FILE, SOURCE_PICS)
        fakeMegaApi.clearInvocations()
        launchScreen(NodeNameCollisionType.COPY)

        mergePics(sharedR.string.general_copy)

        awaitNodeCommand("copyNode", SOURCE_PICS, DEST_FOLDER)
        assertCompleted()
        assertThat(commandsOn("copyNode", SOURCE_ONLY_FILE.handle)).isEmpty()
    }

    private fun seedFolders() {
        val rootHandle = fakeMegaApi.nodeTree.rootNode.handle
        addFolder(folderNode(SOURCE_FOLDER, "Source", rootHandle), rootHandle)
        addFolder(folderNode(DEST_FOLDER, "Dest", rootHandle), rootHandle)
        addFolder(folderNode(SOURCE_PICS, PICS, SOURCE_FOLDER), SOURCE_FOLDER)
        addFolder(folderNode(DEST_PICS, PICS, DEST_FOLDER), DEST_FOLDER)
        addFile(DEST_ONLY_FILE, DEST_PICS)
    }

    private fun addFolder(node: MegaNode, parentHandle: Long) {
        fakeMegaApi.nodeTree.addNode(node.withParent(parentHandle), parentHandle)
    }

    private fun addFile(file: TestFile, parentHandle: Long) {
        fakeMegaApi.nodeTree.addNode(
            StubMegaNode(
                handle = file.handle,
                name = file.name,
                parentHandle = parentHandle,
                isFolder = false,
                size = FILE_SIZE,
                creationTime = TIMESTAMP,
                modificationTime = TIMESTAMP,
            ),
            parentHandle,
        )
    }

    private fun MegaNode.withParent(parentHandle: Long): MegaNode =
        folderNode(handle, name, parentHandle, isOutShare)

    private fun launchScreen(type: NodeNameCollisionType) {
        val collision = NodeNameCollision.Default(
            collisionHandle = DEST_PICS,
            nodeHandle = SOURCE_PICS,
            name = PICS,
            size = 0L,
            childFolderCount = 0,
            childFileCount = 0,
            lastModified = TIMESTAMP,
            parentHandle = DEST_FOLDER,
            isFile = false,
            type = type,
        )
        launchSourceHolder.put(
            LAUNCH_ID,
            NameCollisionArgs.Single(collision, isFolderUploadContext = false),
        )
        val intent = MegaActivity.getIntentWithExtraDestinations(
            targetContext,
            listOf(NameCollisionNavKey(LAUNCH_ID)),
        )
        ActivityScenario.launch<MegaActivity>(intent)
        device.awaitObject(By.res(DUPLICATE_ITEMS_SCREEN_TAG), LAUNCH_TIMEOUT, "duplicate-items-screen")
    }

    /** Picks "Merge folders" for the presented `Pics` folder and confirms it. */
    private fun mergePics(primaryLabel: Int) {
        awaitPresented(PICS, sharedR.string.name_collision_folder_exists_title)
        choose(DUPLICATE_ITEMS_OPTION_REPLACE_TAG, primaryLabel)
    }

    private fun awaitFilePresented(name: String) =
        awaitPresented(name, sharedR.string.name_collision_file_exists_title)

    private fun awaitPresented(name: String, title: Int) {
        device.awaitObject(
            By.res(DUPLICATE_ITEMS_BODY_TAG).text(
                targetContext.getString(sharedR.string.name_collision_already_exists_body, name)
            ),
            LOAD_TIMEOUT,
            "body-$name",
        )
        device.awaitObject(By.text(targetContext.getString(title)), LOAD_TIMEOUT, "title-$name")
    }

    private fun choose(optionTag: String, primaryLabel: Int) {
        device.findObject(By.res(optionTag)).click()
        device.awaitGone(
            By.res(DUPLICATE_ITEMS_BUTTON_GROUP_TAG).hasDescendant(By.enabled(false)),
            "primary-enabled",
        )
        val label = targetContext.getString(primaryLabel)
        device.awaitObject(
            By.res(DUPLICATE_ITEMS_BUTTON_GROUP_TAG).hasDescendant(By.text(label)),
            LOAD_TIMEOUT,
            "primary-button",
        )
        device.findObject(By.text(label)).click()
    }

    private fun duplicateCounter(index: Int, count: Int): BySelector = By.text(
        targetContext.getString(sharedR.string.name_collision_duplicate_counter, index, count)
    )

    private fun assertCompleted() {
        assertThat(navigationResultManager.awaitOutcome())
            .isInstanceOf(NameCollisionOutcome.ActionCompleted::class.java)
        device.awaitGone(By.res(DUPLICATE_ITEMS_SCREEN_TAG), "duplicate-items-screen-closed")
    }

    private fun awaitNodeCommand(methodName: String, nodeHandle: Long, parentHandle: Long) {
        fakeMegaApi.awaitInvocation(methodName) { arguments ->
            (arguments[0] as MegaNode).handle == nodeHandle &&
                    (arguments[1] as MegaNode).handle == parentHandle &&
                    arguments[2] == null
        }
    }

    private fun commandsOn(methodName: String, nodeHandle: Long) =
        fakeMegaApi.invocations.filter {
            it.methodName == methodName && (it.arguments[0] as MegaNode).handle == nodeHandle
        }

    private fun childNames(parentHandle: Long) =
        fakeMegaApi.nodeTree.childrenOf(parentHandle).map { it.name }

    private fun parentOf(handle: Long) = fakeMegaApi.nodeTree.nodeByHandle(handle)?.parentHandle

    private data class TestFile(val handle: Long, val name: String)

    private companion object {
        const val PICS = "Pics"
        const val FILE_SIZE = 2_048L
        const val SHARE_CONTACT_EMAIL = "contact@mega.nz"

        const val SOURCE_FOLDER = 10L
        const val DEST_FOLDER = 20L
        const val SOURCE_PICS = 30L
        const val DEST_PICS = 40L

        val SOURCE_ONLY_FILE = TestFile(31L, "beach.jpg")
        val SOURCE_A = TestFile(32L, "a.jpg")
        val SOURCE_B = TestFile(33L, "b.jpg")
        val SOURCE_YEAR_FILE = TestFile(35L, "sunset.jpg")
        val DEST_ONLY_FILE = TestFile(41L, "mountain.jpg")
        val DEST_A = TestFile(42L, "a.jpg")
        val DEST_B = TestFile(43L, "b.jpg")
        val DEST_YEAR_FILE = TestFile(45L, "sunrise.jpg")

        val SOURCE_YEAR = folderNode(34L, "2024", SOURCE_PICS)
        val DEST_YEAR = folderNode(44L, "2024", DEST_PICS)

        fun folderNode(
            handle: Long,
            name: String,
            parentHandle: Long,
            isOutShare: Boolean = false,
        ): MegaNode = StubMegaNode(
            handle = handle,
            name = name,
            parentHandle = parentHandle,
            isFolder = true,
            isOutShare = isOutShare,
            creationTime = TIMESTAMP,
            modificationTime = TIMESTAMP,
        )
    }
}
