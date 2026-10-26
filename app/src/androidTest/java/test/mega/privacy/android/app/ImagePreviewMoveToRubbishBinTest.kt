package mega.privacy.android.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.boot.TestAppBoot
import mega.privacy.android.data.test.gateway.FakeMegaApiGateway
import mega.privacy.android.data.test.stub.StubMegaNode
import mega.privacy.android.domain.usecase.account.GetSpecificAccountDetailUseCase
import mega.privacy.android.domain.usecase.login.SaveAccountCredentialsUseCase
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import kotlin.math.abs

/**
 * Instrumented cover for moving images to the Rubbish Bin from the image viewer, built on the
 * `:data-test` fake-SDK framework and following [ImagePreviewFolderSortOrderTest].
 *
 * Each image is a solid colour, so the test can check which image the viewer shows by
 * the colour of a screen pixel: the name and position labels follow the current node even when
 * the pager page still shows the removed image.
 *
 * The holds keep the journey watchable when it is screen-recorded for the MR.
 */
@HiltAndroidTest
class ImagePreviewMoveToRubbishBinTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var fakeMegaApi: FakeMegaApiGateway

    @Inject
    lateinit var saveAccountCredentialsUseCase: SaveAccountCredentialsUseCase

    @Inject
    lateinit var getSpecificAccountDetailUseCase: GetSpecificAccountDetailUseCase

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    private val rootHandle get() = fakeMegaApi.nodeTree.rootNode.handle

    private var scenario: ActivityScenario<MegaActivity>? = null

    @Before
    fun setUp() {
        if (Timber.forest().isEmpty()) {
            Timber.plant(Timber.DebugTree())
        }
        hiltRule.inject()

        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )

        TestAppBoot.runCoreInitializers()

        runBlocking {
            saveAccountCredentialsUseCase()
            getSpecificAccountDetailUseCase(storage = true, transfer = true, pro = true)
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    /**
     * Moving the open image to the Rubbish Bin shows the next image, or the previous image when
     * the open image is the last one, and closes the viewer when no images are left.
     */
    @Test
    fun movingImagesToRubbishBinShowsTheNextImageAndClosesWhenEmpty() {
        seedFolderWithImages()

        launchCloudDrive()
        writeFullSizeImages()
        click(By.res(NODE_TITLE_TAG).text(FOLDER_NAME), "folder-row")
        awaitObject(By.res(NODE_TITLE_TAG).text(IMAGE_C), LOAD_TIMEOUT, "folder-rows")
        Thread.sleep(HOLD_MS)

        click(By.res(NODE_TITLE_TAG).text(IMAGE_B), "open-image-b")
        awaitViewer(IMAGE_B, position(2, 3), IMAGE_B_COLOR)
        Thread.sleep(HOLD_MS)

        moveOpenImageToRubbishBin(IMAGE_B_HANDLE, moveCount = 1, holdOnDialog = true)
        Thread.sleep(HOLD_MS)
        awaitViewer(IMAGE_C, position(2, 2), IMAGE_C_COLOR)
        Thread.sleep(HOLD_MS)

        moveOpenImageToRubbishBin(IMAGE_C_HANDLE, moveCount = 2)
        awaitViewer(IMAGE_A, position = null, IMAGE_A_COLOR)
        Thread.sleep(HOLD_MS)

        moveOpenImageToRubbishBin(IMAGE_A_HANDLE, moveCount = 3)
        awaitGone(By.res(MORE_TAG), "viewer-closed")
        awaitObject(
            By.text(str(sharedR.string.context_empty_folder_title)),
            LOAD_TIMEOUT,
            "empty-folder",
        )
        Thread.sleep(HOLD_MS)
    }

    private fun moveOpenImageToRubbishBin(
        handle: Long,
        moveCount: Int,
        holdOnDialog: Boolean = false,
    ) {
        click(By.res(MORE_TAG), "more-menu")
        // The option is at the bottom of the options list, which composes it only when scrolled
        // into view.
        awaitObject(By.res(SHEET_HEADER_TAG), LOAD_TIMEOUT, "options-sheet")
        Thread.sleep(SHEET_SETTLE_MS)
        val x = device.displayWidth / 2
        repeat(MAX_SHEET_SCROLLS) {
            if (device.hasObject(By.res(MOVE_TO_RUBBISH_TAG))) return@repeat
            device.swipe(
                x, device.displayHeight * 9 / 10, x, device.displayHeight * 4 / 10, SLOW_SWIPE_STEPS,
            )
            Thread.sleep(SHEET_SETTLE_MS)
        }
        click(By.res(MOVE_TO_RUBBISH_TAG), "move-to-rubbish-option")
        awaitObject(By.text(str(R.string.confirmation_move_to_rubbish)), LOAD_TIMEOUT, "dialog")
        if (holdOnDialog) Thread.sleep(SHORT_HOLD_MS)
        click(By.text(str(sharedR.string.general_move)), "dialog-move")
        awaitMoveNodeCalls(moveCount)
        runBlocking { fakeMegaApi.nodeTree.moveToRubbish(handle) }
    }

    /**
     * Waits for the bottom bar to show [name] and [position], and for the image to show [color].
     * [position] is null when one image is left, because the viewer then hides the position.
     */
    private fun awaitViewer(name: String, position: String?, color: Int) {
        awaitObject(By.text(name), LOAD_TIMEOUT, "viewer-name-$name")
        position?.let { awaitObject(By.text(it), SHORT_TIMEOUT, "viewer-position-$it") }
        awaitImageColor(color, name)
    }

    private fun awaitImageColor(expected: Int, name: String) {
        val deadline = SystemClock.uptimeMillis() + SHORT_TIMEOUT
        var actual = Color.TRANSPARENT
        while (SystemClock.uptimeMillis() < deadline) {
            actual = imagePixel()
            if (isSameColor(actual, expected)) return
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw AssertionError(
            "The viewer shows color #${Integer.toHexString(actual)} instead of the color of $name " +
                    "(#${Integer.toHexString(expected)})",
        )
    }

    /** A pixel left of the centre, inside the image but outside the letter drawn on it. */
    private fun imagePixel(): Int {
        val screenshot = instrumentation.uiAutomation.takeScreenshot() ?: return Color.TRANSPARENT
        return screenshot.getPixel(screenshot.width / 8, screenshot.height / 2)
            .also { screenshot.recycle() }
    }

    private fun isSameColor(actual: Int, expected: Int): Boolean =
        abs(Color.red(actual) - Color.red(expected)) <= COLOR_TOLERANCE &&
                abs(Color.green(actual) - Color.green(expected)) <= COLOR_TOLERANCE &&
                abs(Color.blue(actual) - Color.blue(expected)) <= COLOR_TOLERANCE

    /**
     * Writes each image to the full-size cache before the viewer opens, so that the viewer shows
     * it without a download. The app clears this folder at start-up.
     */
    private fun writeFullSizeImages() {
        val folder = File(instrumentation.targetContext.cacheDir, FULL_SIZE_CACHE_FOLDER)
        folder.mkdirs()
        imageBytes.forEach { (handle, bytes) ->
            val node = checkNotNull(fakeMegaApi.nodeTree.nodeByHandle(handle))
            File(folder, "${node.base64Handle}.png").writeBytes(bytes)
        }
    }

    /**
     * A solid-colour PNG with a letter per image. The node size must equal the PNG size, otherwise
     * the viewer deletes the cached file as invalid.
     */
    private val imageBytes: Map<Long, ByteArray> by lazy {
        mapOf(
            IMAGE_A_HANDLE to encodeImage(IMAGE_A_COLOR, "A"),
            IMAGE_B_HANDLE to encodeImage(IMAGE_B_COLOR, "B"),
            IMAGE_C_HANDLE to encodeImage(IMAGE_C_COLOR, "C"),
        )
    }

    private fun encodeImage(color: Int, letter: String): ByteArray {
        val bitmap = Bitmap.createBitmap(IMAGE_SIZE_PX, IMAGE_SIZE_PX, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(color)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE
                textSize = IMAGE_SIZE_PX / 2f
                textAlign = Paint.Align.CENTER
            }
            drawText(letter, IMAGE_SIZE_PX / 2f, IMAGE_SIZE_PX * 0.68f, paint)
        }
        return ByteArrayOutputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            bitmap.recycle()
            stream.toByteArray()
        }
    }

    private fun position(index: Int, count: Int): String =
        instrumentation.targetContext.getString(R.string.wizard_steps_indicator, index, count)

    private fun str(resId: Int): String = instrumentation.targetContext.getString(resId)

    private fun seedFolderWithImages() {
        fakeMegaApi.nodeTree.addNode(
            node(FOLDER_HANDLE, FOLDER_NAME, rootHandle, isFolder = true),
            parentHandle = rootHandle,
        )
        listOf(
            IMAGE_A_HANDLE to IMAGE_A,
            IMAGE_B_HANDLE to IMAGE_B,
            IMAGE_C_HANDLE to IMAGE_C,
        ).forEach { (handle, name) ->
            fakeMegaApi.nodeTree.addNode(
                node(handle, name, FOLDER_HANDLE, isFolder = false),
                parentHandle = FOLDER_HANDLE,
            )
        }
    }

    private fun node(handle: Long, name: String, parentHandle: Long, isFolder: Boolean) =
        StubMegaNode(
            handle = handle,
            name = name,
            parentHandle = parentHandle,
            isFolder = isFolder,
            size = imageBytes[handle]?.size?.toLong() ?: 0L,
            modificationTime = System.currentTimeMillis() / 1000,
            owner = fakeMegaApi.account.myUserHandle,
        )

    private fun launchCloudDrive() {
        scenario = ActivityScenario.launch(MegaActivity::class.java)
        click(By.res(DRIVE_NAV_ITEM_TAG), "drive-nav-item")
        awaitObject(By.res(NODE_TITLE_TAG).text(FOLDER_NAME), LOAD_TIMEOUT, "cloud-drive-rows")
    }

    private fun awaitMoveNodeCalls(count: Int) {
        val deadline = SystemClock.uptimeMillis() + LOAD_TIMEOUT
        while (SystemClock.uptimeMillis() < deadline) {
            if (fakeMegaApi.invocations.count { it.methodName == "moveNode" } >= count) return
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw AssertionError(
            "Timed out after ${LOAD_TIMEOUT}ms waiting for moveNode x$count; " +
                    "recorded api=${fakeMegaApi.invocations.map { it.methodName }}",
        )
    }

    private fun click(selector: BySelector, name: String) {
        awaitObject(selector, LOAD_TIMEOUT, name)
        device.findObject(selector).click()
    }

    private fun awaitObject(selector: BySelector, timeout: Long, name: String) {
        if (device.wait(Until.hasObject(selector), timeout)) return
        dumpHierarchy(name)
        throw AssertionError(
            "Timed out after ${timeout}ms waiting for $name ($selector); hierarchy in logcat tag UiDump",
        )
    }

    private fun awaitGone(selector: BySelector, name: String) {
        if (device.wait(Until.gone(selector), LOAD_TIMEOUT)) return
        dumpHierarchy(name)
        throw AssertionError(
            "Timed out after ${LOAD_TIMEOUT}ms waiting for $name ($selector) to be gone; " +
                    "hierarchy in logcat tag UiDump",
        )
    }

    private fun dumpHierarchy(name: String) {
        val stream = ByteArrayOutputStream()
        device.dumpWindowHierarchy(stream)
        stream.toString("UTF-8").chunked(3000).forEachIndexed { index, chunk ->
            Log.d("UiDump", "[$name#$index] $chunk")
        }
    }

    private companion object {
        const val LOAD_TIMEOUT = 30_000L
        const val SHORT_TIMEOUT = 5_000L
        const val POLL_INTERVAL_MS = 100L
        const val HOLD_MS = 2_000L
        const val SHORT_HOLD_MS = 1_500L
        const val SHEET_SETTLE_MS = 800L
        const val MAX_SHEET_SCROLLS = 3

        /** About 400 ms per swipe, so that the sheet scrolls instead of reacting to a fling. */
        const val SLOW_SWIPE_STEPS = 80

        /** Allows for colour conversion in the screenshot, per 0–255 channel. */
        const val COLOR_TOLERANCE = 40

        const val IMAGE_SIZE_PX = 600

        /** Mirrors CacheFolderConstant.TEMPORARY_FOLDER, where full-size images are cached. */
        const val FULL_SIZE_CACHE_FOLDER = "tempMEGA"

        const val FOLDER_HANDLE = 600L
        const val FOLDER_NAME = "Rubbish demo"

        const val IMAGE_A_HANDLE = 601L
        const val IMAGE_B_HANDLE = 602L
        const val IMAGE_C_HANDLE = 603L
        const val IMAGE_A = "photo-a.png"
        const val IMAGE_B = "photo-b.png"
        const val IMAGE_C = "photo-c.png"
        val IMAGE_A_COLOR = Color.rgb(211, 47, 47)
        val IMAGE_B_COLOR = Color.rgb(56, 142, 60)
        val IMAGE_C_COLOR = Color.rgb(25, 118, 210)

        /** Main navigation item test tag for the Drive/Sync section. */
        const val DRIVE_NAV_ITEM_TAG = "main_navigation:navigation_item_DriveSyncNavKey"

        /** Mirrors the internal title tag of NodeListViewItem rows. */
        const val NODE_TITLE_TAG = "node_list_view_item:title"

        const val MORE_TAG = "image_preview_app_bar:icon_more"
        const val SHEET_HEADER_TAG = "image_preview_bottom_sheet_header:middle_ellipsis_text_name"
        const val MOVE_TO_RUBBISH_TAG =
            "image_preview_bottom_sheet_option:menu_action_list_tile_move_to_rubbish_bin"
    }
}
