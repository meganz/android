package mega.privacy.android.app.appstate.global.initialisation.appcreate

import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.memory.MemoryCache
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.login.MonitorLogoutUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(DelicateCoilApi::class)
class ClearImageMemoryCacheOnLogoutInitialiserTest {

    private val context = mock<Context>()
    private val monitorLogoutUseCase = mock<MonitorLogoutUseCase>()
    private val memoryCache = mock<MemoryCache>()
    private val imageLoader = mock<ImageLoader>()

    private val underTest = ClearImageMemoryCacheOnLogoutInitialiser(
        context = context,
        monitorLogoutUseCase = monitorLogoutUseCase,
    )

    @BeforeEach
    fun setUp() {
        whenever(context.applicationContext).thenReturn(context)
        whenever(imageLoader.memoryCache).thenReturn(memoryCache)
        SingletonImageLoader.setUnsafe(imageLoader)
    }

    @AfterEach
    fun tearDown() {
        SingletonImageLoader.reset()
    }

    @Test
    fun `test that invoke clears the image memory cache when a logout is emitted`() = runTest {
        whenever(monitorLogoutUseCase()).thenReturn(flowOf(true))

        underTest()

        verify(memoryCache).clear()
    }

    @Test
    fun `test that invoke does not clear the image memory cache when no logout is emitted`() =
        runTest {
            whenever(monitorLogoutUseCase()).thenReturn(emptyFlow())

            underTest()

            verify(memoryCache, never()).clear()
        }
}
