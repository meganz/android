package mega.privacy.android.app.presentation.transfers.notification

import android.app.PendingIntent
import android.content.Context
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.destination.LegacyZipBrowserNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipPreviewPendingIntentMapperTest {
    private lateinit var underTest: ZipPreviewPendingIntentMapper

    private val megaNavigator = mock<MegaNavigator>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val context = mock<Context>()
    private val zipFile = File("/storage/emulated/0/Download/archive.zip")

    @BeforeAll
    fun setup() {
        underTest = ZipPreviewPendingIntentMapper(
            megaNavigator = megaNavigator,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        )
    }

    @BeforeEach
    fun cleanUp() {
        reset(
            megaNavigator,
            getFeatureFlagValueUseCase,
            context,
        )
    }

    @Test
    fun `test that invoke targets the revamped zip browser when the revamp flag is on`() =
        runTest {
            val pendingIntent = mock<PendingIntent>()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)).thenReturn(true)
            whenever(
                megaNavigator.getPendingIntentWithDestination<ZipBrowserNavKey>(eq(context), any())
            ).thenReturn(pendingIntent)

            val actual = underTest(context, zipFile)

            val destination = argumentCaptor<() -> ZipBrowserNavKey>()
            verify(megaNavigator).getPendingIntentWithDestination(eq(context), destination.capture())
            assertThat(destination.firstValue()).isEqualTo(
                ZipBrowserNavKey(
                    zipFilePath = zipFile.absolutePath,
                    archiveName = "archive.zip",
                )
            )
            assertThat(actual).isEqualTo(pendingIntent)
        }

    @Test
    fun `test that invoke targets the legacy zip browser when the revamp flag is off`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)).thenReturn(false)

            underTest(context, zipFile)

            val destination = argumentCaptor<() -> LegacyZipBrowserNavKey>()
            verify(megaNavigator).getPendingIntentWithDestination(eq(context), destination.capture())
            assertThat(destination.firstValue())
                .isEqualTo(LegacyZipBrowserNavKey(zipFile.absolutePath))
        }

    @Test
    fun `test that invoke targets the legacy zip browser when the revamp flag read fails`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp))
                .thenAnswer { throw RuntimeException("flag read failed") }

            underTest(context, zipFile)

            val destination = argumentCaptor<() -> LegacyZipBrowserNavKey>()
            verify(megaNavigator).getPendingIntentWithDestination(eq(context), destination.capture())
            assertThat(destination.firstValue())
                .isEqualTo(LegacyZipBrowserNavKey(zipFile.absolutePath))
        }
}
