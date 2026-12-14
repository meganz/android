package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import android.graphics.Color.RED
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@OptIn(DelicateCoilApi::class)
@RunWith(AndroidJUnit4::class)
class EditProfileHeaderTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val loadCount = AtomicInteger(0)

    @Before
    fun setUp() {
        val imageLoader = ImageLoader.Builder(composeTestRule.activity)
            .components {
                add(object : Interceptor {
                    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
                        loadCount.incrementAndGet()
                        return SuccessResult(
                            image = ColorDrawable(RED).asImage(),
                            request = chain.request,
                            dataSource = DataSource.MEMORY,
                        )
                    }
                })
            }
            .build()
        SingletonImageLoader.setUnsafe(imageLoader)
    }

    @After
    fun tearDown() {
        SingletonImageLoader.reset()
    }

    @Test
    fun `test that the avatar is loaded again when avatarFileLastModified changes`() {
        var avatarFileLastModified by mutableStateOf(1L)
        setContent(avatarFileLastModifiedProvider = { avatarFileLastModified })
        composeTestRule.waitUntil { loadCount.get() == 1 }

        composeTestRule.runOnIdle { avatarFileLastModified = 2L }
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil { loadCount.get() == 2 }
    }

    @Test
    fun `test that the avatar is not loaded again when avatarFileLastModified does not change`() {
        var name by mutableStateOf("Alice")
        setContent(avatarFileLastModifiedProvider = { 1L }, nameProvider = { name })
        composeTestRule.waitUntil { loadCount.get() == 1 }

        composeTestRule.runOnIdle { name = "Bob" }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Bob").assertExists()
        assertThat(loadCount.get()).isEqualTo(1)
    }

    private fun setContent(
        avatarFileLastModifiedProvider: () -> Long,
        nameProvider: () -> String = { "Alice" },
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                EditProfileHeader(
                    // The avatar repository gives a new File with the same path each time the
                    // avatar changes.
                    avatarFile = File(AVATAR_PATH),
                    avatarFileLastModified = avatarFileLastModifiedProvider(),
                    avatarColor = Color.Green,
                    name = nameProvider(),
                    email = "alice@example.com",
                    userChatStatus = UserChatStatus.Online,
                    collapsedFraction = 0f,
                    onNavigateBack = {},
                )
            }
        }
    }
}

private const val AVATAR_PATH = "/avatars/me.jpg"
