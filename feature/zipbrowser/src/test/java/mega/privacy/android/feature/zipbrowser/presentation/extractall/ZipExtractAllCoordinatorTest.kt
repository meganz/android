package mega.privacy.android.feature.zipbrowser.presentation.extractall

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllStopReason
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ZipExtractAllCoordinatorTest {

    private lateinit var underTest: ZipExtractAllCoordinator

    private val result = ZipExtractAllResult(
        request = ZipExtractAllRequest("/a.zip", "a.zip", ZipExtractAllDestination.Device("/out")),
        outcome = ZipExtractAllOutcome.Stopped(ZipExtractAllStopReason.NoConnection),
    )

    @BeforeEach
    fun setUp() {
        underTest = ZipExtractAllCoordinator()
    }

    @Test
    fun `test that deliver refuses a result when no browser is on screen`() {
        assertThat(underTest.deliver(result)).isFalse()
        assertThat(underTest.result.value).isNull()
    }

    @Test
    fun `test that deliver publishes a result while a browser is on screen`() {
        underTest.onBrowserShown()

        assertThat(underTest.deliver(result)).isTrue()
        assertThat(underTest.result.value).isEqualTo(result)
    }

    @Test
    fun `test that a browser stays visible while another one is still shown`() {
        underTest.onBrowserShown()
        underTest.onBrowserShown()

        underTest.onBrowserHidden()

        assertThat(underTest.isBrowserVisible).isTrue()
    }

    @Test
    fun `test that onBrowserHidden never counts below zero`() {
        underTest.onBrowserHidden()
        underTest.onBrowserShown()

        assertThat(underTest.isBrowserVisible).isTrue()
    }

    @Test
    fun `test that onResultShown clears the result`() {
        underTest.onBrowserShown()
        underTest.deliver(result)

        underTest.onResultShown(result)

        assertThat(underTest.result.value).isNull()
    }

    @Test
    fun `test that takePassword hands a held password over once`() {
        underTest.holdPassword("id", "secret".toCharArray())

        assertThat(underTest.takePassword("id")?.concatToString()).isEqualTo("secret")
        assertThat(underTest.takePassword("id")).isNull()
    }
}
