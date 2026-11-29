package mega.privacy.android.feature.zipbrowser.presentation.preview

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.feature.zipbrowser.presentation.PAST_UI_STATE_STOP_TIMEOUT
import mega.privacy.android.feature.zipbrowser.presentation.preview.model.ZipPreviewPageState
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class ZipEntryPreviewViewModelTest {

    private lateinit var underTest: ZipEntryPreviewViewModel

    private val extractZipEntryUseCase = mock<ExtractZipEntryUseCase>()
    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()
    private val getZipArchiveIndexUseCase = mock<GetZipArchiveIndexUseCase>()
    private val zipEntryNodeMapper = mock<ZipEntryNodeMapper>()
    private lateinit var zipArchivePasswords: ZipArchivePasswords
    private lateinit var zipEntryPreviewSiblings: ZipEntryPreviewSiblings

    @BeforeEach
    fun setUp() {
        whenever(getFileTypeInfoByNameUseCase(any(), any()))
            .thenReturn(UnMappedFileTypeInfo(extension = "bin"))
        whenever(extractZipEntryUseCase(any(), any(), anyOrNull()))
            .thenAnswer { invocation ->
                flowOf(ZipExtractionState.Completed("/cache/${invocation.arguments[1]}"))
            }
        zipArchivePasswords = ZipArchivePasswords()
        zipEntryPreviewSiblings = ZipEntryPreviewSiblings()
        underTest = createViewModel(siblings = SIBLINGS)
    }

    @AfterEach
    fun tearDown() {
        reset(
            extractZipEntryUseCase,
            getFileTypeInfoByNameUseCase,
            getZipArchiveIndexUseCase,
            zipEntryNodeMapper,
        )
    }

    @Test
    fun `test that onPageSettled extracts the settled entry and its two neighbours`() = runTest {
        underTest.onPageSettled("b.jpg")

        verify(extractZipEntryUseCase)(ARCHIVE, "a.jpg", null)
        verify(extractZipEntryUseCase)(ARCHIVE, "b.jpg", null)
        verify(extractZipEntryUseCase)(ARCHIVE, "c.jpg", null)
        verify(extractZipEntryUseCase, never())(ARCHIVE, "d.jpg", null)
    }

    @Test
    fun `test that onPageSettled resolves the settled page before its neighbours`() = runTest {
        val requested = mutableListOf<String>()
        whenever(extractZipEntryUseCase(any(), any(), anyOrNull())).thenAnswer { invocation ->
            requested += invocation.arguments[1] as String
            flowOf(ZipExtractionState.Completed("/cache/${invocation.arguments[1]}"))
        }

        underTest.onPageSettled("b.jpg")

        assertThat(requested).containsExactly("b.jpg", "a.jpg", "c.jpg").inOrder()
    }

    @Test
    fun `test that onPageSettled extracts only the one neighbour at the start of the list`() =
        runTest {
            underTest.onPageSettled("a.jpg")

            verify(extractZipEntryUseCase)(ARCHIVE, "a.jpg", null)
            verify(extractZipEntryUseCase)(ARCHIVE, "b.jpg", null)
            verify(extractZipEntryUseCase, never())(ARCHIVE, "c.jpg", null)
        }

    @Test
    fun `test that onPageSettled drops the pages that are no longer adjacent`() = runTest {
        val underTest = createViewModel(siblings = (0..19).map { "$it.jpg" })

        underTest.uiState.test {
            underTest.onPageSettled("0.jpg")
            underTest.onPageSettled("10.jpg")

            assertThat(expectMostRecentItem().pages.keys)
                .containsExactly("9.jpg", "10.jpg", "11.jpg")
        }
    }

    @Test
    fun `test that onPageSettled leaves only the adjacent extractions when flicking past many pages`() =
        runTest {
            whenever(extractZipEntryUseCase(any(), any(), anyOrNull()))
                .thenAnswer { neverCompleting() }
            val underTest = createViewModel(siblings = (0..19).map { "$it.jpg" })

            underTest.uiState.test {
                (0..19).forEach { underTest.onPageSettled("$it.jpg") }

                assertThat(expectMostRecentItem().pages.keys).containsExactly("18.jpg", "19.jpg")
            }
        }

    @Test
    fun `test that onPageSettled leaves the other pages untouched when one page fails`() =
        runTest {
            whenever(extractZipEntryUseCase(ARCHIVE, "b.jpg", null)).thenReturn(
                flowOf(
                    ZipExtractionState.Failed(ZipArchiveException.EntryExtractionFailed("b.jpg"))
                )
            )

            underTest.uiState.test {
                underTest.onPageSettled("b.jpg")

                val pages = expectMostRecentItem().pages
                assertThat(pages["b.jpg"]).isInstanceOf(ZipPreviewPageState.Failed::class.java)
                assertThat(pages["a.jpg"]).isInstanceOf(ZipPreviewPageState.Ready::class.java)
                assertThat(pages["c.jpg"]).isInstanceOf(ZipPreviewPageState.Ready::class.java)
            }
        }

    @Test
    fun `test that onPageSettled reuses a resolved page without extracting it again`() = runTest {
        underTest.onPageSettled("a.jpg")
        clearInvocations(extractZipEntryUseCase)

        underTest.onPageSettled("b.jpg")

        verify(extractZipEntryUseCase, never())(ARCHIVE, "a.jpg", null)
    }

    @Test
    fun `test that onPageSettled reports the progress per page`() = runTest {
        whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null)).thenReturn(
            flowOf(ZipExtractionState.InProgress(bytesExtracted = 1L, totalBytes = 4L))
        )

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")

            assertThat(expectMostRecentItem().pages.getValue("a.jpg"))
                .isEqualTo(ZipPreviewPageState.Extracting(0.25f))
        }
    }

    @Test
    fun `test that onPageSettled sets the size of the extracted file on a ready page`(
        @TempDir dir: File,
    ) = runTest {
        val extracted = File(dir, "a.jpg").apply { writeBytes(ByteArray(42)) }
        whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null))
            .thenReturn(flowOf(ZipExtractionState.Completed(extracted.absolutePath)))

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")

            assertThat(expectMostRecentItem().pages.getValue("a.jpg"))
                .isEqualTo(ZipPreviewPageState.Ready(extracted.absolutePath, sizeInBytes = 42L))
        }
    }

    @Test
    fun `test that onPageSettled asks for the password when the settled entry needs it`() =
        runTest {
            stubPasswordRequired("a.jpg")

            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(triggered)
                assertThat((state.pages.getValue("a.jpg") as ZipPreviewPageState.Failed).cause)
                    .isEqualTo(ZipArchiveException.PasswordRequired)
            }
        }

    @Test
    fun `test that onPageSettled keeps the password prompt when the screen comes back after the state stopped`() =
        runTest {
            stubPasswordRequired("a.jpg")
            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")
                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered)
            }

            advanceTimeBy(PAST_UI_STATE_STOP_TIMEOUT)
            clearInvocations(getZipArchiveIndexUseCase)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered)
                verify(getZipArchiveIndexUseCase).invoke(ARCHIVE)
            }
        }

    @Test
    fun `test that onPageSettled does not ask for the password when only a neighbour needs it`() =
        runTest {
            stubPasswordRequired("b.jpg")

            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(consumed)
                assertThat((state.pages.getValue("b.jpg") as ZipPreviewPageState.Failed).cause)
                    .isEqualTo(ZipArchiveException.PasswordRequired)
            }
        }

    @Test
    fun `test that onPageSettled asks for the password when it settles on a neighbour that needs it`() =
        runTest {
            stubPasswordRequired("b.jpg")

            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")
                underTest.onPageSettled("b.jpg")

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered)
            }
        }

    @Test
    fun `test that onPageSettled does not ask for the password again when the prompt was dismissed`() =
        runTest {
            SIBLINGS.forEach(::stubPasswordRequired)

            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")
                underTest.onPasswordPromptDismissed()
                clearInvocations(extractZipEntryUseCase)

                underTest.onPageSettled("b.jpg")

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(consumed)
            }
            verify(extractZipEntryUseCase, never())(ARCHIVE, "a.jpg", null)
            verify(extractZipEntryUseCase, never())(ARCHIVE, "b.jpg", null)
        }

    @Test
    fun `test that onPasswordEntered extracts the entry again with the password`() = runTest {
        stubPasswordRequired("a.jpg")

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")
            underTest.onPasswordEntered(PASSWORD)

            val state = expectMostRecentItem()
            assertThat(state.passwordPromptEvent).isEqualTo(consumed)
            assertThat(state.pages.getValue("a.jpg"))
                .isEqualTo(ZipPreviewPageState.Ready("/cache/a.jpg", sizeInBytes = 0L))
        }
    }

    @Test
    fun `test that onPasswordEntered asks again when the password is wrong`() = runTest {
        stubWrongPassword("a.jpg")

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")
            underTest.onPasswordEntered(PASSWORD)

            val state = expectMostRecentItem()
            assertThat(state.passwordPromptEvent).isEqualTo(triggered)
            assertThat((state.pages.getValue("a.jpg") as ZipPreviewPageState.Failed).cause)
                .isEqualTo(ZipArchiveException.WrongPassword)
        }
    }

    @Test
    fun `test that onPasswordEntered reuses the password for the other entries`() = runTest {
        listOf("a.jpg", "b.jpg").forEach(::stubPasswordRequired)

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")
            underTest.onPasswordEntered(PASSWORD)
            underTest.onPageSettled("b.jpg")

            val state = expectMostRecentItem()
            assertThat(state.passwordPromptEvent).isEqualTo(consumed)
            assertThat(state.pages.getValue("b.jpg"))
                .isEqualTo(ZipPreviewPageState.Ready("/cache/b.jpg", sizeInBytes = 0L))
        }
    }

    @Test
    fun `test that onPasswordEntered restarts a neighbour that started without the password`() =
        runTest {
            val neighbourTurn = CompletableDeferred<Unit>()
            stubPasswordRequired("a.jpg")
            whenever(extractZipEntryUseCase(ARCHIVE, "b.jpg", null)).thenReturn(
                flow {
                    neighbourTurn.await()
                    emit(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired))
                }
            )
            whenever(extractZipEntryUseCase(eq(ARCHIVE), eq("b.jpg"), any()))
                .thenReturn(flowOf(ZipExtractionState.Completed("/cache/b.jpg")))

            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")
                underTest.onPasswordEntered(PASSWORD)
                neighbourTurn.complete(Unit)

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(consumed)
                assertThat(state.pages.getValue("b.jpg"))
                    .isEqualTo(ZipPreviewPageState.Ready("/cache/b.jpg", sizeInBytes = 0L))
            }
        }

    @Test
    fun `test that onPasswordEntered holds the password when an entry accepts it`() = runTest {
        stubPasswordRequired("a.jpg")

        underTest.onPageSettled("a.jpg")
        underTest.onPasswordEntered(PASSWORD)

        assertThat(zipArchivePasswords[ARCHIVE]).isSameInstanceAs(PASSWORD)
    }

    @Test
    fun `test that onPasswordEntered does not hold the password before an entry accepts it`() =
        runTest {
            whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null))
                .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired)))
            whenever(extractZipEntryUseCase(eq(ARCHIVE), eq("a.jpg"), any()))
                .thenReturn(neverCompleting())

            underTest.onPageSettled("a.jpg")
            underTest.onPasswordEntered(PASSWORD)

            assertThat(zipArchivePasswords[ARCHIVE]).isNull()
        }

    @Test
    fun `test that onPasswordEntered does not hold the password when it is wrong`() = runTest {
        stubWrongPassword("a.jpg")

        underTest.onPageSettled("a.jpg")
        underTest.onPasswordEntered(PASSWORD)

        assertThat(zipArchivePasswords[ARCHIVE]).isNull()
    }

    @Test
    fun `test that onPasswordEntered does not hold the password when only an entry without encryption accepts it`() =
        runTest {
            stubWrongPassword("a.jpg")
            whenever(extractZipEntryUseCase(ARCHIVE, "b.jpg", null)).thenReturn(neverCompleting())
            whenever(extractZipEntryUseCase(eq(ARCHIVE), eq("b.jpg"), any()))
                .thenReturn(flowOf(ZipExtractionState.Completed("/cache/b.jpg")))

            underTest.onPageSettled("a.jpg")
            underTest.onPasswordEntered(PASSWORD)

            assertThat(zipArchivePasswords[ARCHIVE]).isNull()
        }

    @Test
    fun `test that onPageSettled extracts with the password that another screen holds`() =
        runTest {
            zipArchivePasswords.hold(ARCHIVE, PASSWORD.copyOf())
            val underTest = createViewModel(siblings = SIBLINGS)

            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(consumed)
            }
            verify(extractZipEntryUseCase)(ARCHIVE, "a.jpg", PASSWORD)
            verify(extractZipEntryUseCase, never())(ARCHIVE, "a.jpg", null)
        }

    @Test
    fun `test that the password from another screen stays held when that screen releases it`() =
        runTest {
            val heldElsewhere = PASSWORD.copyOf()
            zipArchivePasswords.hold(ARCHIVE, heldElsewhere)
            createViewModel(siblings = SIBLINGS)

            zipArchivePasswords.release(ARCHIVE, heldElsewhere)

            assertThat(zipArchivePasswords[ARCHIVE]).isEqualTo(PASSWORD)
        }

    @Test
    fun `test that onCleared releases the password the screen holds`() = runTest {
        stubPasswordRequired("a.jpg")
        underTest.onPageSettled("a.jpg")
        underTest.onPasswordEntered(PASSWORD)
        val store = ViewModelStore().apply { put(VIEW_MODEL_KEY, underTest) }

        store.clear()

        assertThat(zipArchivePasswords[ARCHIVE]).isNull()
    }

    @Test
    fun `test that onCleared keeps the password that another screen holds`() = runTest {
        val heldElsewhere = PASSWORD.copyOf()
        zipArchivePasswords.hold(ARCHIVE, heldElsewhere)
        val store = ViewModelStore().apply {
            put(VIEW_MODEL_KEY, createViewModel(siblings = SIBLINGS))
        }

        store.clear()

        assertThat(zipArchivePasswords[ARCHIVE]).isSameInstanceAs(heldElsewhere)
    }

    @Test
    fun `test that onPasswordPromptDismissed consumes the prompt`() = runTest {
        stubPasswordRequired("a.jpg")

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")
            underTest.onPasswordPromptDismissed()

            assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that retry asks for the password again when the page stopped on the password`() =
        runTest {
            stubPasswordRequired("a.jpg")

            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")
                underTest.onPasswordPromptDismissed()
                clearInvocations(extractZipEntryUseCase)

                underTest.retry("a.jpg")

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered)
            }
            verify(extractZipEntryUseCase, never())(any(), any(), anyOrNull())
        }

    @Test
    fun `test that retry resolves a failed page again`() = runTest {
        whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null))
            .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.Corrupted())))

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")
            whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null))
                .thenReturn(flowOf(ZipExtractionState.Completed("/cache/a.jpg")))
            underTest.retry("a.jpg")

            assertThat(expectMostRecentItem().pages.getValue("a.jpg"))
                .isEqualTo(ZipPreviewPageState.Ready("/cache/a.jpg", sizeInBytes = 0L))
        }
    }

    @Test
    fun `test that retry resolves only the page it was asked for`() = runTest {
        whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null))
            .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.RemoteReadFailed())))
        underTest.onPageSettled("a.jpg")
        clearInvocations(extractZipEntryUseCase)

        underTest.retry("a.jpg")

        verify(extractZipEntryUseCase)(ARCHIVE, "a.jpg", null)
        verify(extractZipEntryUseCase, never())(ARCHIVE, "b.jpg", null)
    }

    @Test
    fun `test that retry keeps the new job when the job it replaced completes later`() =
        runTest {
            whenever(extractZipEntryUseCase(any(), any(), anyOrNull()))
                .thenAnswer { neverCompleting() }
            underTest.onPageSettled("a.jpg")

            underTest.retry("a.jpg")
            underTest.onPageSettled("a.jpg")

            verify(extractZipEntryUseCase, times(2))(ARCHIVE, "a.jpg", null)
        }

    @Test
    fun `test that uiState opens the pager on the entry that was tapped`() = runTest {
        val underTest = createViewModel(
            entryPath = "c.jpg",
            siblings = listOf("a.jpg", "b.jpg", "c.jpg"),
        )

        underTest.uiState.test {
            val state = expectMostRecentItem()
            assertThat(state.initialPageIndex).isEqualTo(2)
            assertThat(state.entryPaths).containsExactly("a.jpg", "b.jpg", "c.jpg").inOrder()
        }
    }

    @Test
    fun `test that uiState pages through the siblings registered for the entry`() = runTest {
        underTest.uiState.test {
            assertThat(expectMostRecentItem().entryPaths).containsExactlyElementsIn(SIBLINGS)
                .inOrder()
        }
    }

    @Test
    fun `test that onCleared removes the siblings registered for the entry`() = runTest {
        val store = ViewModelStore().apply { put(VIEW_MODEL_KEY, underTest) }

        store.clear()

        assertThat(zipEntryPreviewSiblings.peek(ARCHIVE, "a.jpg")).isNull()
    }

    @Test
    fun `test that uiState pages the entry alone when no siblings are registered`() = runTest {
        val underTest = createViewModel(entryPath = "only.jpg", siblings = emptyList())

        underTest.uiState.test {
            val state = expectMostRecentItem()
            assertThat(state.entryPaths).containsExactly("only.jpg")
            assertThat(state.initialPageIndex).isEqualTo(0)
        }
    }

    @Test
    fun `test that uiState sets the file type of each entry from its name`() = runTest {
        val imageType = StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg")
        whenever(getFileTypeInfoByNameUseCase(eq("a.jpg"), any())).thenReturn(imageType)
        val underTest = createViewModel(entryPath = "dir/a.jpg", siblings = listOf("dir/a.jpg"))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().fileTypes).containsExactly("dir/a.jpg", imageType)
        }
    }

    @Test
    fun `test that uiState describes the pages from the archive index`() = runTest {
        val entry = ZipArchiveEntry(
            index = 0,
            path = "a.jpg",
            name = "a.jpg",
            parentPath = null,
            size = 10L,
            modificationTime = 0L,
            isDirectory = false,
            isEncrypted = false,
            isNameDecodable = true,
        )
        val index = ZipArchiveIndex(ARCHIVE, mapOf("a.jpg" to entry), isEncrypted = false)
        val node = ZipEntryTypedFileNode(
            entryPath = "a.jpg",
            archivePath = ARCHIVE,
            isNestedArchive = false,
            id = NodeId(0L),
            name = "a.jpg",
            size = 10L,
            modificationTime = 0L,
            type = UnMappedFileTypeInfo(extension = "jpg"),
        )
        whenever(getZipArchiveIndexUseCase(ARCHIVE)).thenReturn(index)
        whenever(zipEntryNodeMapper(entry, index)).thenReturn(node)
        val underTest = createViewModel(siblings = listOf("a.jpg"))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().entryNodes).containsExactly("a.jpg", node)
        }
    }

    @Test
    fun `test that onPageSettled explains a damaged entry on screen once`() = runTest {
        whenever(extractZipEntryUseCase(ARCHIVE, "dir/a.jpg", null)).thenReturn(
            flowOf(
                ZipExtractionState.Failed(ZipArchiveException.EntryExtractionFailed("dir/a.jpg"))
            )
        )
        val underTest = createViewModel(entryPath = "dir/a.jpg", siblings = listOf("dir/a.jpg"))

        underTest.uiState.test {
            underTest.onPageSettled("dir/a.jpg")
            assertThat(expectMostRecentItem().damagedEntryEvent).isEqualTo(triggered("a.jpg"))

            underTest.onDamagedEntryEventConsumed()
            underTest.onPageSettled("dir/a.jpg")
            assertThat(expectMostRecentItem().damagedEntryEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onPageSettled reports a corrupted entry as damaged`() = runTest {
        whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null))
            .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.Corrupted())))

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")

            val state = expectMostRecentItem()
            assertThat((state.pages.getValue("a.jpg") as ZipPreviewPageState.Failed).isDamaged)
                .isTrue()
            assertThat(state.damagedEntryEvent).isEqualTo(triggered("a.jpg"))
        }
    }

    @Test
    fun `test that onPageSettled does not report a remote read failure as damaged`() = runTest {
        whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null))
            .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.RemoteReadFailed())))

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")

            val state = expectMostRecentItem()
            assertThat((state.pages.getValue("a.jpg") as ZipPreviewPageState.Failed).isDamaged)
                .isFalse()
            assertThat(state.damagedEntryEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onPageSettled explains a damaged neighbour only when it is settled`() =
        runTest {
            whenever(extractZipEntryUseCase(ARCHIVE, "b.jpg", null)).thenReturn(
                flowOf(
                    ZipExtractionState.Failed(ZipArchiveException.EntryExtractionFailed("b.jpg"))
                )
            )

            underTest.uiState.test {
                underTest.onPageSettled("a.jpg")
                assertThat(expectMostRecentItem().damagedEntryEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)

                underTest.onPageSettled("b.jpg")
                assertThat(expectMostRecentItem().damagedEntryEvent)
                    .isEqualTo(triggered("b.jpg"))
            }
        }

    @Test
    fun `test that onPageSettled does not extract a damaged page again`() = runTest {
        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")
            underTest.onPageDecodeFailed("a.jpg")
            clearInvocations(extractZipEntryUseCase)

            underTest.onPageSettled("a.jpg")

            assertThat(expectMostRecentItem().pages.getValue("a.jpg"))
                .isInstanceOf(ZipPreviewPageState.Failed::class.java)
        }
        verify(extractZipEntryUseCase, never())(ARCHIVE, "a.jpg", null)
    }

    @Test
    fun `test that onPageDecodeFailed marks a ready page damaged and explains it`() = runTest {
        val underTest = createViewModel(entryPath = "dir/a.jpg", siblings = listOf("dir/a.jpg"))

        underTest.uiState.test {
            underTest.onPageSettled("dir/a.jpg")
            underTest.onPageDecodeFailed("dir/a.jpg")

            val state = expectMostRecentItem()
            val page = state.pages.getValue("dir/a.jpg") as ZipPreviewPageState.Failed
            assertThat(page.isDamaged).isTrue()
            assertThat(state.damagedEntryEvent).isEqualTo(triggered("a.jpg"))
        }
    }

    @Test
    fun `test that onPageDecodeFailed explains the entry only once`() = runTest {
        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")
            underTest.onPageDecodeFailed("a.jpg")
            underTest.onDamagedEntryEventConsumed()

            underTest.onPageSettled("b.jpg")
            underTest.onPageSettled("a.jpg")
            underTest.onPageDecodeFailed("a.jpg")

            assertThat(expectMostRecentItem().damagedEntryEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onPageDecodeFailed is ignored when the page is not ready`() = runTest {
        whenever(extractZipEntryUseCase(ARCHIVE, "a.jpg", null)).thenReturn(neverCompleting())

        underTest.uiState.test {
            underTest.onPageSettled("a.jpg")
            underTest.onPageDecodeFailed("a.jpg")

            val state = expectMostRecentItem()
            assertThat(state.pages.getValue("a.jpg")).isEqualTo(ZipPreviewPageState.Pending)
            assertThat(state.damagedEntryEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    private fun stubPasswordRequired(path: String) {
        whenever(extractZipEntryUseCase(ARCHIVE, path, null))
            .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired)))
        whenever(extractZipEntryUseCase(eq(ARCHIVE), eq(path), any()))
            .thenReturn(flowOf(ZipExtractionState.Completed("/cache/$path")))
    }

    private fun stubWrongPassword(path: String) {
        whenever(extractZipEntryUseCase(ARCHIVE, path, null))
            .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired)))
        whenever(extractZipEntryUseCase(eq(ARCHIVE), eq(path), any()))
            .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.WrongPassword)))
    }

    private fun neverCompleting(): Flow<ZipExtractionState> = flow { awaitCancellation() }

    private fun createViewModel(
        entryPath: String = "a.jpg",
        siblings: List<String>,
    ): ZipEntryPreviewViewModel {
        if (siblings.isNotEmpty()) {
            zipEntryPreviewSiblings.put(ZipEntryPreviewNavKey(ARCHIVE, entryPath), siblings)
        }
        return ZipEntryPreviewViewModel(
            extractZipEntryUseCase = extractZipEntryUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            getZipArchiveIndexUseCase = getZipArchiveIndexUseCase,
            zipEntryNodeMapper = zipEntryNodeMapper,
            zipArchivePasswords = zipArchivePasswords,
            zipEntryPreviewSiblings = zipEntryPreviewSiblings,
            ioDispatcher = UnconfinedTestDispatcher(),
            args = ZipEntryPreviewViewModel.Args(archivePath = ARCHIVE, entryPath = entryPath),
        )
    }

    private companion object {
        const val ARCHIVE = "/storage/a.zip"
        const val VIEW_MODEL_KEY = "preview"
        val SIBLINGS = listOf("a.jpg", "b.jpg", "c.jpg", "d.jpg")
        val PASSWORD = "123456".toCharArray()
    }
}
