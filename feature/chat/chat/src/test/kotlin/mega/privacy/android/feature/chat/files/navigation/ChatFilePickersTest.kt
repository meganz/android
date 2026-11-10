package mega.privacy.android.feature.chat.files.navigation

import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.chat.SendToChatResult
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ImportNavKey
import mega.privacy.android.navigation.destination.ImportResult
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatFilePickersTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onForwardPicked = mock<(List<Long>, List<Long>, List<Long>) -> Unit>()
    private val onImportPicked = mock<(List<Long>, NodeId) -> Unit>()

    @Test
    fun `test that the forward picker returns the messages with the selected chats and contacts`() {
        val pick = setForwardPicker(
            SendToChatResult(longArrayOf(), longArrayOf(CHAT_ID), longArrayOf(CONTACT_ID))
        )

        composeRule.runOnIdle { pick(listOf(1L, 2L)) }

        composeRule.runOnIdle {
            verify(onForwardPicked).invoke(listOf(1L, 2L), listOf(CHAT_ID), listOf(CONTACT_ID))
        }
    }

    @Test
    fun `test that the forward picker returns nothing when the user cancels it`() {
        val pick = setForwardPicker(null)

        composeRule.runOnIdle { pick(listOf(1L)) }

        composeRule.runOnIdle { verify(onForwardPicked, never()).invoke(any(), any(), any()) }
    }

    @Test
    fun `test that the import picker opens the folder picker`() {
        val navigationHandler = navigationHandler(MutableStateFlow(null))
        val pick = setImportPicker(navigationHandler)

        composeRule.runOnIdle { pick(listOf(1L)) }

        verify(navigationHandler).navigate(ImportNavKey(nodeIds = emptyList()), null)
    }

    @Test
    fun `test that the import picker returns the messages with the selected folder`() {
        val results = MutableStateFlow<ImportResult?>(null)
        val navigationHandler = navigationHandler(results)
        val pick = setImportPicker(navigationHandler)

        composeRule.runOnIdle { pick(listOf(1L, 2L)) }
        results.value = ImportResult(nodeIds = emptyList(), target = TARGET_FOLDER)

        composeRule.runOnIdle { verify(onImportPicked).invoke(listOf(1L, 2L), TARGET_FOLDER) }
    }

    @Test
    fun `test that the import picker ignores a result that it did not ask for`() {
        val results =
            MutableStateFlow<ImportResult?>(ImportResult(emptyList(), TARGET_FOLDER))
        setImportPicker(navigationHandler(results))

        composeRule.runOnIdle { verify(onImportPicked, never()).invoke(any(), any()) }
    }

    private fun setForwardPicker(result: SendToChatResult?): (List<Long>) -> Unit {
        val registryOwner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    dispatchResult(requestCode, result)
                }
            }
        }
        lateinit var pick: (List<Long>) -> Unit
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                pick = rememberForwardDestinationsPicker(
                    onPicked = onForwardPicked,
                    contract = FakeSendToChatContract,
                )
            }
        }
        return pick
    }

    private fun setImportPicker(navigationHandler: NavigationHandler): (List<Long>) -> Unit {
        lateinit var pick: (List<Long>) -> Unit
        composeRule.setContent {
            pick = rememberImportFolderPicker(
                navigationHandler = navigationHandler,
                onPicked = onImportPicked,
            )
        }
        return pick
    }

    private fun navigationHandler(results: MutableStateFlow<ImportResult?>) =
        mock<NavigationHandler> {
            on { monitorResult<ImportResult?>(ImportNavKey.RESULT) } doReturn results
            on { takeResult<Any>(ImportNavKey.RESULT) } doAnswer {
                results.value.also { results.value = null }
            }
        }

    private object FakeSendToChatContract : ActivityResultContract<LongArray, SendToChatResult?>() {
        override fun createIntent(context: Context, input: LongArray) = Intent()

        override fun parseResult(resultCode: Int, intent: Intent?): SendToChatResult? = null
    }

    private companion object {
        const val CHAT_ID = 10L
        const val CONTACT_ID = 20L
        val TARGET_FOLDER = NodeId(30L)
    }
}
