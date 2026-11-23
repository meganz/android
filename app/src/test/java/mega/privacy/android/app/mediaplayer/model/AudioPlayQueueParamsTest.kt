package mega.privacy.android.app.mediaplayer.model

import android.content.Intent
import android.net.Uri
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_ADAPTER_TYPE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_FILE_NAME
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_HANDLE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_IS_PLAYLIST
import mega.privacy.android.app.utils.Constants.INVALID_VALUE
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.navigation.ExtraConstant.INTENT_EXTRA_KEY_RESUME_FROM_SAVED_POSITION
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.AUDIO_BROWSE_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.EXTERNAL_FILE_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.FILE_BROWSER_ADAPTER
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

// In JVM unit tests Build.VERSION.SDK_INT == 0 (< TIRAMISU), so from() always takes the
// deprecated getSerializableExtra path. Mockito returns null for object types by default,
// which causes sortOrder to fall back to ORDER_DEFAULT_ASC.

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AudioPlayQueueParamsTest {

    @Test
    fun `test that from returns null when adapter type is invalid`() {
        val intent = buildValidIntent().also {
            whenever(it.getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, INVALID_VALUE))
                .thenReturn(INVALID_VALUE)
        }

        assertThat(AudioPlayQueueParams.from(intent)).isNull()
    }

    @Test
    fun `test that from returns null when intent data is null`() {
        val intent = buildValidIntent().also {
            doReturn(null).whenever(it).data
        }

        assertThat(AudioPlayQueueParams.from(intent)).isNull()
    }

    @Test
    fun `test that from returns null when handle is invalid`() {
        val intent = buildValidIntent().also {
            whenever(it.getLongExtra(INTENT_EXTRA_KEY_HANDLE, INVALID_HANDLE))
                .thenReturn(INVALID_HANDLE)
        }

        assertThat(AudioPlayQueueParams.from(intent)).isNull()
    }

    @Test
    fun `test that from returns null when file name is null`() {
        val intent = buildValidIntent().also {
            whenever(it.getStringExtra(INTENT_EXTRA_KEY_FILE_NAME)).thenReturn(null)
        }

        assertThat(AudioPlayQueueParams.from(intent)).isNull()
    }

    @Test
    fun `test that from returns AudioPlayQueueParams when all required fields are present`() {
        val result = AudioPlayQueueParams.from(buildValidIntent())

        assertThat(result).isNotNull()
    }

    @Test
    fun `test that from maps adapter type correctly`() {
        val adapterType = 3
        val intent = buildValidIntent().also {
            whenever(it.getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, INVALID_VALUE))
                .thenReturn(adapterType)
        }

        assertThat(AudioPlayQueueParams.from(intent)?.adapterType).isEqualTo(adapterType)
    }

    @Test
    fun `test that from maps handle correctly`() {
        val handle = 987L
        val intent = buildValidIntent().also {
            whenever(it.getLongExtra(INTENT_EXTRA_KEY_HANDLE, INVALID_HANDLE)).thenReturn(handle)
        }

        assertThat(AudioPlayQueueParams.from(intent)?.handle).isEqualTo(handle)
    }

    @Test
    fun `test that from maps file name correctly`() {
        val fileName = "my_track.mp3"
        val intent = buildValidIntent().also {
            whenever(it.getStringExtra(INTENT_EXTRA_KEY_FILE_NAME)).thenReturn(fileName)
        }

        assertThat(AudioPlayQueueParams.from(intent)?.fileName).isEqualTo(fileName)
    }

    @Test
    fun `test that from sets isPlayQueue to true by default`() {
        val intent = buildValidIntent().also {
            whenever(it.getBooleanExtra(INTENT_EXTRA_KEY_IS_PLAYLIST, true)).thenReturn(true)
        }

        assertThat(AudioPlayQueueParams.from(intent)?.isPlayQueue).isTrue()
    }

    @Test
    fun `test that from maps isPlayQueue to false when intent extra is false`() {
        val intent = buildValidIntent().also {
            whenever(it.getBooleanExtra(INTENT_EXTRA_KEY_IS_PLAYLIST, true)).thenReturn(false)
        }

        assertThat(AudioPlayQueueParams.from(intent)?.isPlayQueue).isFalse()
    }

    @Test
    fun `test that from sets resumeFromSavedPosition to false by default`() {
        val result = AudioPlayQueueParams.from(buildValidIntent())

        assertThat(result?.resumeFromSavedPosition).isFalse()
    }

    @Test
    fun `test that from maps resumeFromSavedPosition to true when intent extra is true`() {
        val intent = buildValidIntent().also {
            whenever(it.getBooleanExtra(INTENT_EXTRA_KEY_RESUME_FROM_SAVED_POSITION, false))
                .thenReturn(true)
        }

        assertThat(AudioPlayQueueParams.from(intent)?.resumeFromSavedPosition).isTrue()
    }

    @Test
    fun `test that from sets sort order to default when serializable extra is null`() {
        // Build.VERSION.SDK_INT == 0 in JVM tests, so the deprecated path runs and
        // getSerializableExtra returns null (Mockito default), falling back to ORDER_DEFAULT_ASC.
        val result = AudioPlayQueueParams.from(buildValidIntent())

        assertThat(result?.sortOrder).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
    }

    @Test
    fun `test that isSameQueue is true for another track of the same queue`() {
        val first = params(handle = 1L, fileName = "a.mp3")
        val second = params(handle = 2L, fileName = "b.mp3")

        assertThat(first.isSameQueue(second)).isTrue()
    }

    @Test
    fun `test that isSameQueue is false when the adapter type differs`() {
        assertThat(params().isSameQueue(params(adapterType = FILE_BROWSER_ADAPTER))).isFalse()
    }

    @Test
    fun `test that isSameQueue is false when the parent handle differs`() {
        assertThat(params().isSameQueue(params(parentHandle = 77L))).isFalse()
    }

    @Test
    fun `test that isSameQueue is false when the sort order differs`() {
        assertThat(params().isSameQueue(params(sortOrder = SortOrder.ORDER_DEFAULT_DESC))).isFalse()
    }

    @Test
    fun `test that isSameQueue is false when the handle lists differ`() {
        val first = params(handles = listOf(1L, 2L))
        val second = params(handles = listOf(1L, 3L))

        assertThat(first.isSameQueue(second)).isFalse()
    }

    @Test
    fun `test that from returns params without a handle when the launch is an external file`() {
        val intent = buildValidIntent().also {
            whenever(it.getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, INVALID_VALUE))
                .thenReturn(EXTERNAL_FILE_ADAPTER)
            whenever(it.getLongExtra(INTENT_EXTRA_KEY_HANDLE, INVALID_HANDLE))
                .thenReturn(INVALID_HANDLE)
        }

        val result = AudioPlayQueueParams.from(intent)

        assertThat(result?.handle).isNull()
    }

    @Test
    fun `test that from sets isPlayQueue to false when the launch is an external file`() {
        val intent = buildValidIntent().also {
            whenever(it.getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, INVALID_VALUE))
                .thenReturn(EXTERNAL_FILE_ADAPTER)
            whenever(it.getBooleanExtra(INTENT_EXTRA_KEY_IS_PLAYLIST, true)).thenReturn(true)
        }

        assertThat(AudioPlayQueueParams.from(intent)?.isPlayQueue).isFalse()
    }

    @Test
    fun `test that isSameQueue is false when both launches are external files`() {
        val first = params(adapterType = EXTERNAL_FILE_ADAPTER, handle = null)
        val second = params(adapterType = EXTERNAL_FILE_ADAPTER, handle = null)

        assertThat(first.isSameQueue(second)).isFalse()
    }

    private fun buildValidIntent(): Intent = mock<Intent>().also {
        whenever(it.getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, INVALID_VALUE)).thenReturn(1)
        doReturn(mock<Uri>()).whenever(it).data
        whenever(it.getLongExtra(INTENT_EXTRA_KEY_HANDLE, INVALID_HANDLE)).thenReturn(123L)
        whenever(it.getStringExtra(INTENT_EXTRA_KEY_FILE_NAME)).thenReturn("track.mp3")
    }

    private fun params(
        adapterType: Int = AUDIO_BROWSE_ADAPTER,
        handle: Long? = 1L,
        fileName: String = "a.mp3",
        parentHandle: Long = INVALID_HANDLE,
        offlineParentId: Int = -1,
        zipPath: String? = null,
        contactEmail: String? = null,
        handles: List<Long>? = null,
        searchHandles: List<Long>? = null,
        sortOrder: SortOrder = SortOrder.ORDER_DEFAULT_ASC,
    ) = AudioPlayQueueParams(
        adapterType = adapterType,
        handle = handle,
        fileName = fileName,
        uri = mock<Uri>(),
        parentHandle = parentHandle,
        isPlayQueue = true,
        offlineParentId = offlineParentId,
        zipPath = zipPath,
        contactEmail = contactEmail,
        handles = handles,
        searchHandles = searchHandles,
        sortOrder = sortOrder,
        needStopHttpServer = false,
        resumeFromSavedPosition = false,
    )
}
