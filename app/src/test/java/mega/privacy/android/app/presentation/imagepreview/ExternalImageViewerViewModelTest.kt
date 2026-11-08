package mega.privacy.android.app.presentation.imagepreview

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.presentation.imagepreview.mapper.ExternalImageFileTypeMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.file.DeleteExternalContentCopyUseCase
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.android.navigation.destination.ExternalImageViewerNavKey
import mega.privacy.mobile.analytics.core.event.identifier.GeneralEventIdentifier
import mega.privacy.mobile.analytics.event.ExternalImageOpenedEvent
import mega.privacy.mobile.analytics.event.ExternalImageSaveToCloudDriveTappedEvent
import mega.privacy.mobile.analytics.event.ExternalImageUploadStartedEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.MockedStatic
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalImageViewerViewModelTest {

    private lateinit var underTest: ExternalImageViewerViewModel

    private val largeBundleHolder = mock<LargeBundleHolder>()
    private val deleteExternalContentCopyUseCase = mock<DeleteExternalContentCopyUseCase>()
    private val isUserLoggedInUseCase = mock<IsUserLoggedInUseCase>()
    private val monitorTransferEventsUseCase = mock<MonitorTransferEventsUseCase>()
    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()
    private lateinit var transferEvents: MutableSharedFlow<TransferEvent>
    private lateinit var uriStatic: MockedStatic<Uri>

    private val key = ExternalImageViewerNavKey(
        localFilePath = LOCAL_FILE_PATH,
        copyUri = COPY_URI,
        mimeType = "image/png",
    )

    @BeforeEach
    fun setUp() = runTest {
        reset(
            largeBundleHolder,
            deleteExternalContentCopyUseCase,
            isUserLoggedInUseCase,
            monitorTransferEventsUseCase,
            getFileTypeInfoByNameUseCase,
        )
        uriStatic = Mockito.mockStatic(Uri::class.java)
        uriStatic.`when`<Uri> { Uri.fromFile(any()) }.thenReturn(mock<Uri>())
        whenever(largeBundleHolder.put(any())).thenReturn("fetcher_params_key")
        whenever(isUserLoggedInUseCase()).thenReturn(true)
        transferEvents = MutableSharedFlow()
        whenever(monitorTransferEventsUseCase()).thenReturn(transferEvents)
        whenever(getFileTypeInfoByNameUseCase("photo.png", 0))
            .thenReturn(StaticImageFileTypeInfo("image/png", "png"))
    }

    @AfterEach
    fun tearDown() {
        uriStatic.close()
    }

    private fun initViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()) {
        underTest = ExternalImageViewerViewModel(
            savedStateHandle = savedStateHandle,
            largeBundleHolder = largeBundleHolder,
            deleteExternalContentCopyUseCase = deleteExternalContentCopyUseCase,
            isUserLoggedInUseCase = isUserLoggedInUseCase,
            monitorTransferEventsUseCase = monitorTransferEventsUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            externalImageFileTypeMapper = ExternalImageFileTypeMapper(),
            applicationScope = TestScope(UnconfinedTestDispatcher()),
            key = key,
        )
    }

    @Test
    fun `test that init tracks the opened event with the file type and the logged in state`() =
        runTest {
            whenever(isUserLoggedInUseCase()).thenReturn(false)

            initViewModel()

            assertThat(trackedInfo<ExternalImageOpenedEvent>())
                .containsExactly(mapOf("fileType" to "png", "isLoggedIn" to false))
        }

    @Test
    fun `test that init does not track the opened event again when the open was tracked`() =
        runTest {
            val savedStateHandle = SavedStateHandle()
            initViewModel(savedStateHandle)

            initViewModel(savedStateHandle)

            assertThat(trackedInfo<ExternalImageOpenedEvent>()).hasSize(1)
        }

    @Test
    fun `test that onSaveToCloudDrive tracks the tapped event with the current logged in state`() =
        runTest {
            whenever(isUserLoggedInUseCase()).thenReturn(false)
            initViewModel()
            whenever(isUserLoggedInUseCase()).thenReturn(true)

            underTest.onSaveToCloudDrive()

            assertThat(trackedInfo<ExternalImageSaveToCloudDriveTappedEvent>())
                .containsExactly(mapOf("fileType" to "png", "isLoggedIn" to true))
        }

    @Test
    fun `test that onSaveToCloudDrive tracks the upload started event when the upload of the copy starts`() =
        runTest {
            initViewModel()
            underTest.onSaveToCloudDrive()

            transferEvents.emit(startEvent(localPath = LOCAL_FILE_PATH))

            assertThat(trackedInfo<ExternalImageUploadStartedEvent>())
                .containsExactly(mapOf("fileType" to "png", "isLoggedIn" to true))
        }

    @Test
    fun `test that onSaveToCloudDrive tracks the upload started event when the upload reads the copy uri`() =
        runTest {
            initViewModel()
            underTest.onSaveToCloudDrive()

            transferEvents.emit(startEvent(localPath = COPY_URI))

            assertThat(trackedInfo<ExternalImageUploadStartedEvent>())
                .containsExactly(mapOf("fileType" to "png", "isLoggedIn" to true))
        }

    @Test
    fun `test that onSaveToCloudDrive does not track the upload started event when another file or a download starts`() =
        runTest {
            initViewModel()
            underTest.onSaveToCloudDrive()

            transferEvents.emit(startEvent(localPath = "/storage/emulated/0/other.png"))
            transferEvents.emit(
                startEvent(localPath = LOCAL_FILE_PATH, type = TransferType.DOWNLOAD)
            )

            assertThat(trackedInfo<ExternalImageUploadStartedEvent>()).isEmpty()
        }

    @Test
    fun `test that onSaveToCloudDrive tracks the upload started event once when the upload starts again`() =
        runTest {
            initViewModel()
            underTest.onSaveToCloudDrive()

            transferEvents.emit(startEvent(localPath = LOCAL_FILE_PATH))
            transferEvents.emit(startEvent(localPath = LOCAL_FILE_PATH))

            assertThat(trackedInfo<ExternalImageUploadStartedEvent>()).hasSize(1)
        }

    private inline fun <reified T : GeneralEventIdentifier> trackedInfo() =
        analyticsExtension.events.filterIsInstance<T>().map { it.info }

    private fun startEvent(
        localPath: String,
        type: TransferType = TransferType.GENERAL_UPLOAD,
    ): TransferEvent.TransferStartEvent {
        val transfer = mock<Transfer> {
            on { this.localPath } doReturn localPath
            on { transferType } doReturn type
        }
        return TransferEvent.TransferStartEvent(transfer)
    }

    companion object {
        private const val LOCAL_FILE_PATH =
            "/data/user/0/mega.privacy.android.app/cache/external_content/uuid/photo.png"
        private const val COPY_URI =
            "content://mega.privacy.android.app.providers.fileprovider/cache/external_content/uuid/photo.png"

        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()
    }
}
