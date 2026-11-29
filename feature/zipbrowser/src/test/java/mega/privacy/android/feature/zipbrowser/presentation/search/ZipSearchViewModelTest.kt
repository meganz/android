package mega.privacy.android.feature.zipbrowser.presentation.search

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ValidateZipPasswordUseCase
import mega.privacy.android.feature.zipbrowser.model.ZipEntryOpenState
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.feature.zipbrowser.presentation.PAST_UI_STATE_STOP_TIMEOUT
import mega.privacy.android.feature.zipbrowser.presentation.preview.ZipEntryPreviewSiblings
import mega.privacy.android.feature.zipbrowser.presentation.search.mapper.ZipDateFilterRangeMapper
import mega.privacy.android.feature.zipbrowser.presentation.search.mapper.ZipEntryTypeFilterMapper
import mega.privacy.android.feature.zipbrowser.presentation.search.model.ZipSearchFilterType
import mega.privacy.android.feature.zipbrowser.presentation.search.model.ZipSearchUiState
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import mega.privacy.android.shared.nodes.model.NodeSubtitleText
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class ZipSearchViewModelTest {

    private lateinit var underTest: ZipSearchViewModel

    private val getZipArchiveIndexUseCase = mock<GetZipArchiveIndexUseCase>()
    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()
    private val nodeViewItemMapper = mock<NodeViewItemMapper>()
    private val extractZipEntryToFileUseCase = mock<ExtractZipEntryToFileUseCase>()
    private val validateZipPasswordUseCase = mock<ValidateZipPasswordUseCase>()
    private val zipEntryNodeMapper = ZipEntryNodeMapper(getFileTypeInfoByNameUseCase)
    private lateinit var zipArchivePasswords: ZipArchivePasswords
    private lateinit var zipEntryPreviewSiblings: ZipEntryPreviewSiblings

    @BeforeEach
    fun setUp() {
        zipArchivePasswords = ZipArchivePasswords()
        zipEntryPreviewSiblings = ZipEntryPreviewSiblings()
        whenever(getFileTypeInfoByNameUseCase(any(), any()))
            .thenReturn(UnMappedFileTypeInfo(extension = "bin"))
        nodeViewItemMapper.stub {
            on {
                invoke(any(), any(), anyOrNull(), any(), anyOrNull(), any(), any())
            } doAnswer { invocation ->
                @Suppress("UNCHECKED_CAST")
                (invocation.arguments[0] as List<TypedNode>).map { NodeViewItem(node = it) }
            }
        }
        stubIndex()
        underTest = createViewModel()
    }

    @AfterEach
    fun tearDown() {
        reset(
            getZipArchiveIndexUseCase,
            getFileTypeInfoByNameUseCase,
            nodeViewItemMapper,
            extractZipEntryToFileUseCase,
            validateZipPasswordUseCase,
        )
    }

    @Test
    fun `test that onQueryChanged matches entry names at every depth`() = runTest {
        stubIndex(
            entry(0, "docs", isDirectory = true),
            entry(1, "docs/marker_01.txt"),
            entry(2, "docs/deep", isDirectory = true),
            entry(3, "docs/deep/marker_02.txt"),
            entry(4, "other.txt"),
        )

        underTest.uiState.test {
            underTest.onQueryChanged("marker")

            assertThat(awaitResults().resultNames())
                .containsExactly("marker_01.txt", "marker_02.txt")
        }
    }

    @Test
    fun `test that onQueryChanged matches regardless of case`() = runTest {
        stubIndex(entry(0, "00_README.md"))

        underTest.uiState.test {
            underTest.onQueryChanged("readme")

            assertThat(awaitResults().results).hasSize(1)
        }
    }

    @Test
    fun `test that onQueryChanged matches a CJK name`() = runTest {
        stubIndex(entry(0, "简体中文.txt"), entry(1, "other.txt"))

        underTest.uiState.test {
            underTest.onQueryChanged("中文")

            assertThat(awaitResults().resultNames()).containsExactly("简体中文.txt")
        }
    }

    @Test
    fun `test that onQueryChanged matches an emoji name`() = runTest {
        stubIndex(entry(0, "emoji_🎉_file.txt"), entry(1, "other.txt"))

        underTest.uiState.test {
            underTest.onQueryChanged("🎉")

            assertThat(awaitResults().results).hasSize(1)
        }
    }

    @Test
    fun `test that onQueryChanged matches folder names as well as file names`() = runTest {
        stubIndex(
            entry(0, "marker", isDirectory = true),
            entry(1, "marker/a.txt"),
            entry(2, "docs", isDirectory = true),
            entry(3, "docs/marker.txt"),
        )

        underTest.uiState.test {
            underTest.onQueryChanged("marker")

            assertThat(awaitResults().resultNames()).containsExactly("marker", "marker.txt")
        }
    }

    @Test
    fun `test that onQueryChanged searches only below the folder it was opened at`() = runTest {
        stubIndex(
            entry(0, "docs", isDirectory = true),
            entry(1, "docs/a.txt"),
            entry(2, "elsewhere", isDirectory = true),
            entry(3, "elsewhere/a.txt"),
        )
        val underTest = createViewModel(entryPath = "docs")

        underTest.uiState.test {
            underTest.onQueryChanged("a.txt")

            assertThat(
                awaitResults().results.map { (it.node as ZipEntryTypedFileNode).entryPath }
            ).containsExactly("docs/a.txt")
        }
    }

    @Test
    fun `test that onQueryChanged shows results when the query came before the archive was read`() =
        runTest {
            val indexRead = CompletableDeferred<ZipArchiveIndex>()
            getZipArchiveIndexUseCase.stub {
                on { invoke(ARCHIVE) } doSuspendableAnswer { indexRead.await() }
            }

            underTest.uiState.test {
                underTest.onQueryChanged("marker")
                assertThat(awaitUntil { it.query == "marker" }.isPreSearch).isTrue()

                indexRead.complete(index(entry(0, "marker.txt"), entry(1, "other.txt")))

                assertThat(awaitResults().resultNames()).containsExactly("marker.txt")
            }
        }

    @Test
    fun `test that onQueryChanged returns to the landing state when the query is empty`() =
        runTest {
            stubIndex(entry(0, "a.txt"))

            underTest.uiState.test {
                underTest.onQueryChanged("a")
                awaitResults()

                underTest.onQueryChanged("")

                val state = awaitUntil { it.isPreSearch }
                assertThat(state.results).isEmpty()
                assertThat(state.isEmpty).isFalse()
            }
        }

    @Test
    fun `test that onQueryChanged reports the empty state when nothing matches`() = runTest {
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test {
            underTest.onQueryChanged("nothing here")

            assertThat(awaitResults().isEmpty).isTrue()
        }
    }

    @Test
    fun `test that onQueryChanged does not let a slower earlier search replace a later one`() =
        runTest {
            stubIndex(entry(0, "05_animated.gif"), entry(1, "marker_08.txt"))
            val slowFirstSearch = CompletableDeferred<Unit>()
            nodeViewItemMapper.stub {
                on {
                    invoke(any(), any(), anyOrNull(), any(), anyOrNull(), any(), any())
                } doSuspendableAnswer { invocation ->
                    @Suppress("UNCHECKED_CAST")
                    val nodes = invocation.arguments[0] as List<TypedNode>
                    // The query that matches both entries is the earlier, slower one.
                    if (nodes.size > 1) slowFirstSearch.await()
                    nodes.map { NodeViewItem(node = it) }
                }
            }

            underTest.uiState.test {
                underTest.onQueryChanged("ma")
                underTest.onQueryChanged("marker")
                assertThat(awaitResults().resultNames()).containsExactly("marker_08.txt")

                slowFirstSearch.complete(Unit)

                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState has a load error when the archive cannot be read`() = runTest {
        getZipArchiveIndexUseCase.stub {
            on { invoke(ARCHIVE) } doAnswer {
                throw ZipArchiveException.UnsupportedFormat("rar")
            }
        }

        underTest.uiState.test {
            val state = awaitUntil { it.loadError != null }
            assertThat(state.loadError)
                .isInstanceOf(ZipArchiveException.UnsupportedFormat::class.java)
            assertThat(state.archiveName).isEqualTo("a.zip")
        }
    }

    @Test
    fun `test that onRetry clears the load error and searches when the archive can be read again`() =
        runTest {
            var isReadable = false
            val index = index(entry(0, "marker.txt"))
            getZipArchiveIndexUseCase.stub {
                on { invoke(ARCHIVE) } doAnswer {
                    if (isReadable) index else throw ZipArchiveException.RemoteReadFailed()
                }
            }

            underTest.uiState.test {
                underTest.onQueryChanged("marker")
                awaitUntil { it.loadError != null }

                isReadable = true
                underTest.onRetry()

                val state = awaitResults()
                assertThat(state.loadError).isNull()
                assertThat(state.resultNames()).containsExactly("marker.txt")
            }
        }

    @Test
    fun `test that uiState names the folder the search is rooted at`() = runTest {
        assertThat(createViewModel(entryPath = "docs/deep").uiState.value.scopeName)
            .isEqualTo("deep")
        assertThat(underTest.uiState.value.scopeName).isEqualTo("a.zip")
        assertThat(createViewModel(archiveName = "Nested.zip").uiState.value.scopeName)
            .isEqualTo("Nested.zip")
    }

    @Test
    fun `test that uiState lists only the image results in the order shown`() = runTest {
        stubIndex(entry(0, "b.jpg"), entry(1, "a.jpg"), entry(2, "a.pdf"))
        stubImage("a.jpg", "b.jpg")

        underTest.uiState.test {
            underTest.onQueryChanged("a")
            assertThat(awaitResults().imageResultPaths).containsExactly("a.jpg").inOrder()

            underTest.onQueryChanged(".")
            assertThat(awaitUntil { it.results.size == 3 }.imageResultPaths)
                .containsExactly("a.jpg", "b.jpg")
                .inOrder()
        }
    }

    @Test
    fun `test that putPreviewSiblings stores the image results for the preview`() = runTest {
        stubIndex(entry(0, "b.jpg"), entry(1, "a.jpg"), entry(2, "a.pdf"))
        stubImage("a.jpg", "b.jpg")
        val key = ZipEntryPreviewNavKey(zipFilePath = ARCHIVE, entryPath = "b.jpg")

        underTest.uiState.test {
            underTest.onQueryChanged(".")
            awaitUntil { it.results.size == 3 }

            underTest.putPreviewSiblings(key)

            assertThat(zipEntryPreviewSiblings.peek(ARCHIVE, "b.jpg"))
                .containsExactly("a.jpg", "b.jpg")
                .inOrder()
        }
    }

    @Test
    fun `test that openEntry reports where the result was extracted to`() = runTest {
        stubExtraction { EXTRACTED }

        underTest.uiState.test {
            underTest.openEntry(fileNode())

            assertThat(awaitEntryOpenEvent()).isEqualTo(
                ZipEntryOpenState.Extracted(
                    localPath = EXTRACTED,
                    name = "plan.pdf",
                    size = 1L,
                    type = UnMappedFileTypeInfo(extension = "pdf"),
                    isNestedArchive = false,
                )
            )
        }
    }

    @Test
    fun `test that openEntry shows the result as extracting until it is extracted`() = runTest {
        val extraction = CompletableDeferred<String>()
        extractZipEntryToFileUseCase.stub {
            on { invoke(eq(ARCHIVE), eq(ENTRY), anyOrNull()) } doSuspendableAnswer {
                extraction.await()
            }
        }

        underTest.uiState.test {
            underTest.openEntry(fileNode())
            assertThat(awaitUntil { it.extractingEntry != null }.extractingEntry)
                .isEqualTo(ZipEntryOpenState.Extracting("plan.pdf"))

            extraction.complete(EXTRACTED)

            assertThat(awaitUntil { it.extractingEntry == null }.entryOpenEvent)
                .isInstanceOf(StateEventWithContentTriggered::class.java)
        }
    }

    @Test
    fun `test that openEntry reports the failure when the result cannot be extracted`() =
        runTest {
            stubExtraction { throw ZipArchiveException.EntryExtractionFailed(ENTRY) }

            underTest.uiState.test {
                underTest.openEntry(fileNode())

                assertThat((awaitEntryOpenEvent() as ZipEntryOpenState.Failed).cause)
                    .isInstanceOf(ZipArchiveException.EntryExtractionFailed::class.java)
            }
        }

    @Test
    fun `test that openEntry names the result when it does not fit on the device`() = runTest {
        stubExtraction {
            throw ZipArchiveException.InsufficientStorage(requiredBytes = 100L, availableBytes = 40L)
        }

        underTest.uiState.test {
            underTest.openEntry(fileNode())

            val notEnoughSpace = (awaitEntryOpenEvent() as ZipEntryOpenState.Failed).notEnoughSpace
            assertThat(notEnoughSpace?.fileName).isEqualTo("plan.pdf")
            assertThat(notEnoughSpace?.bytesToFree).isEqualTo(60L)
        }
    }

    @Test
    fun `test that openEntry refuses the result when its name cannot be decoded`() = runTest {
        stubIndex(entry(0, "docs", isDirectory = true), entry(1, ENTRY, isNameDecodable = false))

        underTest.uiState.test {
            underTest.onQueryChanged("plan")
            awaitResults()

            underTest.openEntry(fileNode())

            assertThat((awaitEntryOpenEvent() as ZipEntryOpenState.Failed).cause)
                .isInstanceOf(ZipArchiveException.EntryNameUndecodable::class.java)
            verifyNoInteractions(extractZipEntryToFileUseCase)
        }
    }

    @Test
    fun `test that rejectIfNameUnreadable lets the result through when its name was decoded`() =
        runTest {
            stubIndex(entry(0, "docs", isDirectory = true), entry(1, ENTRY))

            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()

                assertThat(underTest.rejectIfNameUnreadable(fileNode())).isFalse()
                expectNoEvents()
            }
        }

    @Test
    fun `test that onEntryOpenEventConsumed consumes the result so that it is not opened twice`() =
        runTest {
            stubExtraction { EXTRACTED }

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                awaitEntryOpenEvent()

                underTest.onEntryOpenEventConsumed()

                assertThat(awaitItem().entryOpenEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that onEntryMenuClicked opens the options of a result that is not locked`() =
        runTest {
            stubIndex(entry(0, ENTRY))

            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()

                underTest.onEntryMenuClicked(fileNode())

                val state = awaitUntil { it.entryOptionsEvent is StateEventWithContentTriggered }
                assertThat(state.entryOptionsEvent.content()).isEqualTo(fileNode())
                verifyNoInteractions(validateZipPasswordUseCase)
            }
        }

    @Test
    fun `test that onEntryMenuClicked asks for the password before the options of a locked result`() =
        runTest {
            stubIndex(entry(0, ENTRY, isEncrypted = true))

            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()

                underTest.onEntryMenuClicked(fileNode())

                val state = awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }
                assertThat(state.passwordPromptEvent.content()).isFalse()
                assertThat(state.entryOptionsEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that onEntryMenuClicked keeps the password prompt when the screen comes back after the state stopped`() =
        runTest {
            stubIndex(entry(0, ENTRY, isEncrypted = true))
            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()
                underTest.onEntryMenuClicked(fileNode())
                awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }
            }

            advanceTimeBy(PAST_UI_STATE_STOP_TIMEOUT)
            clearInvocations(getZipArchiveIndexUseCase)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(false))
                verify(getZipArchiveIndexUseCase).invoke(ARCHIVE)
            }
        }

    @Test
    fun `test that onEntryMenuClicked opens the options and holds the password once it is correct`() =
        runTest {
            stubIndex(entry(0, ENTRY, isEncrypted = true))
            whenever(validateZipPasswordUseCase(ARCHIVE, PASSWORD)).thenReturn(true)

            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()
                underTest.onEntryMenuClicked(fileNode())
                awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

                underTest.onPasswordEntered(PASSWORD)

                val state = awaitUntil { it.entryOptionsEvent is StateEventWithContentTriggered }
                assertThat(state.entryOptionsEvent.content()).isEqualTo(fileNode())
                assertThat(zipArchivePasswords[ARCHIVE]).isEqualTo(PASSWORD)
            }
        }

    @Test
    fun `test that onEntryMenuClicked asks again when the password for the options is wrong`() =
        runTest {
            stubIndex(entry(0, ENTRY, isEncrypted = true))
            whenever(validateZipPasswordUseCase(ARCHIVE, WRONG_PASSWORD)).thenReturn(false)

            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()
                underTest.onEntryMenuClicked(fileNode())
                awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

                underTest.onPasswordEntered(WRONG_PASSWORD)

                val state = awaitUntil {
                    (it.passwordPromptEvent as? StateEventWithContentTriggered)?.content == true
                }
                assertThat(state.entryOptionsEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that onEntryMenuClicked opens the options without a prompt when another screen holds the password`() =
        runTest {
            zipArchivePasswords.hold(ARCHIVE, PASSWORD)
            stubIndex(entry(0, ENTRY, isEncrypted = true))
            val underTest = createViewModel()

            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()

                underTest.onEntryMenuClicked(fileNode())

                val state = awaitUntil { it.entryOptionsEvent is StateEventWithContentTriggered }
                assertThat(state.entryOptionsEvent.content()).isEqualTo(fileNode())
                assertThat(state.passwordPromptEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
                verifyNoInteractions(validateZipPasswordUseCase)
            }
        }

    @Test
    fun `test that onEntryMenuClicked does not open the options when the prompt is dismissed`() =
        runTest {
            stubIndex(entry(0, ENTRY, isEncrypted = true))

            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()
                underTest.onEntryMenuClicked(fileNode())
                awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

                underTest.onPasswordPromptDismissed()

                val state = awaitUntil { it.passwordPromptEvent is StateEventWithContentConsumed }
                assertThat(state.entryOptionsEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
                verifyNoInteractions(validateZipPasswordUseCase)
            }
        }

    @Test
    fun `test that onEntryMenuClicked reports the failure when the password cannot be checked`() =
        runTest {
            stubIndex(entry(0, ENTRY, isEncrypted = true))
            val cause = ZipArchiveException.RemoteReadFailed()
            whenever(validateZipPasswordUseCase(ARCHIVE, PASSWORD)).thenAnswer { throw cause }

            underTest.uiState.test {
                underTest.onQueryChanged("plan")
                awaitResults()
                underTest.onEntryMenuClicked(fileNode())
                awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

                underTest.onPasswordEntered(PASSWORD)

                val state = awaitUntil { it.entryOpenEvent is StateEventWithContentTriggered }
                assertThat(state.entryOpenEvent.content()).isEqualTo(ZipEntryOpenState.Failed(cause))
                assertThat(state.entryOptionsEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
                assertThat(state.extractingEntry).isNull()
                assertThat(zipArchivePasswords[ARCHIVE]).isNull()
            }
        }

    @Test
    fun `test that onEntryOptionsEventConsumed consumes the options event`() = runTest {
        stubIndex(entry(0, ENTRY))

        underTest.uiState.test {
            underTest.onQueryChanged("plan")
            awaitResults()
            underTest.onEntryMenuClicked(fileNode())
            awaitUntil { it.entryOptionsEvent is StateEventWithContentTriggered }

            underTest.onEntryOptionsEventConsumed()

            assertThat(awaitUntil { it.entryOptionsEvent is StateEventWithContentConsumed }
                .entryOptionsEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that openEntry asks for the password when the result is locked`() = runTest {
        stubExtraction { throw ZipArchiveException.PasswordRequired }

        underTest.uiState.test {
            underTest.openEntry(fileNode())

            val state = awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }
            assertThat(state.passwordPromptEvent.content()).isFalse()
            assertThat(state.entryOpenEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onPasswordEntered opens the result that was waiting on it`() = runTest {
        stubLockedEntry(acceptedPassword = PASSWORD)

        underTest.uiState.test {
            underTest.openEntry(fileNode())
            awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

            underTest.onPasswordEntered(PASSWORD)

            val state = awaitUntil { it.entryOpenEvent is StateEventWithContentTriggered }
            assertThat((state.entryOpenEvent.content() as ZipEntryOpenState.Extracted).localPath)
                .isEqualTo(EXTRACTED)
            assertThat(state.passwordPromptEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onPasswordEntered asks again when the password is wrong`() = runTest {
        stubLockedEntry(acceptedPassword = PASSWORD)

        underTest.uiState.test {
            underTest.openEntry(fileNode())
            awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

            underTest.onPasswordEntered(WRONG_PASSWORD)

            val state = awaitUntil {
                (it.passwordPromptEvent as? StateEventWithContentTriggered)?.content == true
            }
            assertThat(state.entryOpenEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onPasswordPromptDismissed drops the result that was waiting on it`() =
        runTest {
            stubLockedEntry(acceptedPassword = PASSWORD)

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

                underTest.onPasswordPromptDismissed()
                underTest.onPasswordEntered(PASSWORD)

                assertThat(expectMostRecentItem().entryOpenEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that openEntry asks without the incorrect password error after a wrong password is dismissed`() =
        runTest {
            stubLockedEntry(acceptedPassword = PASSWORD)

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }
                underTest.onPasswordEntered(WRONG_PASSWORD)
                awaitUntil { it.passwordPromptEvent == triggered(true) }
                underTest.onPasswordPromptDismissed()

                underTest.openEntry(fileNode())

                assertThat(awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }
                    .passwordPromptEvent).isEqualTo(triggered(false))
            }
        }

    @Test
    fun `test that openEntry holds the password once a locked result opens with it`() = runTest {
        stubLockedEntry(acceptedPassword = PASSWORD)

        underTest.uiState.test {
            underTest.openEntry(fileNode())
            awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

            underTest.onPasswordEntered(PASSWORD)
            awaitEntryOpenEvent()

            assertThat(zipArchivePasswords[ARCHIVE]).isSameInstanceAs(PASSWORD)
        }
    }

    @Test
    fun `test that onPasswordEntered does not hold the password when the archive rejects it`() =
        runTest {
            stubLockedEntry(acceptedPassword = PASSWORD)

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }

                underTest.onPasswordEntered(WRONG_PASSWORD)
                awaitUntil {
                    (it.passwordPromptEvent as? StateEventWithContentTriggered)?.content == true
                }

                assertThat(zipArchivePasswords[ARCHIVE]).isNull()
            }
        }

    @Test
    fun `test that openEntry uses the password that another screen of the archive holds`() =
        runTest {
            val heldByBrowser = PASSWORD.copyOf()
            zipArchivePasswords.hold(ARCHIVE, heldByBrowser)
            stubLockedEntry(acceptedPassword = PASSWORD)
            val underTest = createViewModel()

            underTest.uiState.test {
                underTest.openEntry(fileNode())

                assertThat((awaitEntryOpenEvent() as ZipEntryOpenState.Extracted).localPath)
                    .isEqualTo(EXTRACTED)
                verify(extractZipEntryToFileUseCase).invoke(
                    eq(ARCHIVE),
                    eq(ENTRY),
                    argThat { this !== heldByBrowser && contentEquals(PASSWORD) },
                )
            }
        }

    @Test
    fun `test that openEntry replaces the copied password once another password is accepted`() =
        runTest {
            val heldByBrowser = WRONG_PASSWORD.copyOf()
            zipArchivePasswords.hold(ARCHIVE, heldByBrowser)
            stubLockedEntry(acceptedPassword = PASSWORD)
            val underTest = createViewModel()

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                awaitUntil {
                    (it.passwordPromptEvent as? StateEventWithContentTriggered)?.content == true
                }

                underTest.onPasswordEntered(PASSWORD)
                awaitEntryOpenEvent()
                zipArchivePasswords.release(ARCHIVE, heldByBrowser)

                assertThat(zipArchivePasswords[ARCHIVE]).isSameInstanceAs(PASSWORD)
            }
        }

    @Test
    fun `test that onCleared releases the password that the search holds`() = runTest {
        stubLockedEntry(acceptedPassword = PASSWORD)

        underTest.uiState.test {
            underTest.openEntry(fileNode())
            awaitUntil { it.passwordPromptEvent is StateEventWithContentTriggered }
            underTest.onPasswordEntered(PASSWORD)
            awaitEntryOpenEvent()

            underTest.clear()

            assertThat(zipArchivePasswords[ARCHIVE]).isNull()
        }
    }

    @Test
    fun `test that onFilterOptionSelected keeps only the selected type`() = runTest {
        stubIndex(
            entry(0, "photos", isDirectory = true),
            entry(1, "photos/a.jpg"),
            entry(2, "a.pdf"),
            entry(3, "a.txt"),
        )
        stubImage("a.jpg")

        underTest.uiState.test {
            underTest.onQueryChanged("a")
            underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, "Images")

            val state = awaitUntil { it.resultNames() == listOf("a.jpg") }
            assertThat(state.typeFilter).isEqualTo(TypeFilterOption.Images)
        }
    }

    @Test
    fun `test that onFilterOptionSelected keeps only folders when the folder type is selected`() =
        runTest {
            stubIndex(entry(0, "photos", isDirectory = true), entry(1, "photos/a.jpg"))

            underTest.uiState.test {
                underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, "Folder")

                assertThat(awaitResults().resultNames()).containsExactly("photos")
            }
        }

    @Test
    fun `test that onFilterOptionSelected keeps only entries modified in the selected range`() =
        runTest {
            stubIndex(
                entry(0, "recent.txt", modificationTime = System.currentTimeMillis()),
                entry(1, "ancient.txt", modificationTime = EARLIEST_ZIP_TIME),
            )

            underTest.uiState.test {
                underTest.onQueryChanged("txt")
                underTest.onFilterOptionSelected(ZipSearchFilterType.LastModified.name, "Today")

                val today = awaitUntil { it.resultNames() == listOf("recent.txt") }
                assertThat(today.dateModifiedFilter).isEqualTo(DateFilterOption.Today)

                underTest.onFilterOptionSelected(ZipSearchFilterType.LastModified.name, "Older")

                assertThat(
                    awaitUntil { it.resultNames() == listOf("ancient.txt") }.dateModifiedFilter
                ).isEqualTo(DateFilterOption.Older)
            }
        }

    @Test
    fun `test that onFilterOptionSelected leaves out a folder without a modification time`() =
        runTest {
            stubIndex(
                entry(0, "docs", isDirectory = true, modificationTime = 0L),
                entry(1, "docs/a.txt", modificationTime = System.currentTimeMillis()),
            )

            underTest.uiState.test {
                underTest.onFilterOptionSelected(ZipSearchFilterType.LastModified.name, "Today")

                awaitUntil { it.resultNames() == listOf("a.txt") }

                underTest.onFilterOptionSelected(ZipSearchFilterType.LastModified.name, "Older")

                val older = awaitUntil {
                    it.dateModifiedFilter == DateFilterOption.Older && it.results.isEmpty()
                }
                assertThat(older.isPreSearch).isFalse()
            }
        }

    @Test
    fun `test that onFilterOptionSelected combines the type and date filters with the query`() =
        runTest {
            val now = System.currentTimeMillis()
            stubIndex(
                entry(0, "trip.jpg", modificationTime = now),
                entry(1, "trip_old.jpg", modificationTime = 0L),
                entry(2, "home.jpg", modificationTime = now),
                entry(3, "trip.txt", modificationTime = now),
            )
            stubImage("trip.jpg", "trip_old.jpg", "home.jpg")

            underTest.uiState.test {
                underTest.onQueryChanged("trip")
                underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, "Images")
                underTest.onFilterOptionSelected(ZipSearchFilterType.LastModified.name, "Last7Days")

                val state = awaitUntil { it.resultNames() == listOf("trip.jpg") }
                assertThat(state.typeFilter).isEqualTo(TypeFilterOption.Images)
                assertThat(state.dateModifiedFilter).isEqualTo(DateFilterOption.Last7Days)
            }
        }

    @Test
    fun `test that onFilterOptionSelected lists every match when the query is empty`() = runTest {
        stubIndex(entry(0, "a.jpg"), entry(1, "docs", isDirectory = true), entry(2, "docs/b.jpg"))
        stubImage("a.jpg", "b.jpg")

        underTest.uiState.test {
            underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, "Images")

            assertThat(awaitResults().resultNames()).containsExactly("a.jpg", "b.jpg")
        }
    }

    @Test
    fun `test that onFilterOptionSelected returns to the landing state when the last filter is cleared without a query`() =
        runTest {
            stubIndex(entry(0, "a.jpg"))
            stubImage("a.jpg")

            underTest.uiState.test {
                underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, "Images")
                awaitResults()

                underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, null)

                val state = awaitUntil { it.isPreSearch && it.typeFilter == null }
                assertThat(state.results).isEmpty()
            }
        }

    @Test
    fun `test that onFilterOptionSelected widens the results again when a filter is cleared`() =
        runTest {
            stubIndex(entry(0, "a.jpg"), entry(1, "a.txt"))
            stubImage("a.jpg")

            underTest.uiState.test {
                underTest.onQueryChanged("a")
                underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, "Images")
                awaitUntil { it.resultNames() == listOf("a.jpg") }

                underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, null)

                val state = awaitUntil { it.resultNames().size == 2 }
                assertThat(state.resultNames()).containsExactly("a.jpg", "a.txt")
                assertThat(state.typeFilter).isNull()
            }
        }

    @Test
    fun `test that onFilterOptionSelected shows results when the filter came before the archive was read`() =
        runTest {
            val indexRead = CompletableDeferred<ZipArchiveIndex>()
            getZipArchiveIndexUseCase.stub {
                on { invoke(ARCHIVE) } doSuspendableAnswer { indexRead.await() }
            }

            underTest.uiState.test {
                underTest.onFilterOptionSelected(ZipSearchFilterType.Type.name, "Folder")
                assertThat(awaitUntil { it.typeFilter != null }.isPreSearch).isTrue()

                indexRead.complete(
                    index(entry(0, "photos", isDirectory = true), entry(1, "photos/a.txt"))
                )

                assertThat(awaitResults().resultNames()).containsExactly("photos")
            }
        }

    @Test
    fun `test that filterOptions marks the selected option`() = runTest {
        underTest.onFilterOptionSelected(ZipSearchFilterType.LastModified.name, "ThisYear")

        val options = underTest.filterOptions(ZipSearchFilterType.LastModified.name)

        assertThat(options?.selectedOptionId).isEqualTo("ThisYear")
        assertThat(options?.options?.map { it.id })
            .containsExactlyElementsIn(DateFilterOption.entries.map { it.name })
            .inOrder()
        assertThat(underTest.filterOptions("DateAdded")).isNull()
    }

    @Test
    fun `test that uiState starts each result subtitle with the folder it came from`() = runTest {
        stubIndex(
            entry(0, "Photos", isDirectory = true),
            entry(1, "Photos/a.jpg"),
            entry(2, "b.jpg"),
        )

        underTest.uiState.test {
            underTest.onQueryChanged("jpg")

            val locations = awaitResults().results.associate {
                it.node.name to (it.subtitle as NodeSubtitleText.WithLocation).location
            }
            assertThat(locations).containsExactly("a.jpg", "Photos", "b.jpg", "a.zip")
        }
    }

    @Test
    fun `test that uiState records the folder each result came from`() = runTest {
        stubIndex(
            entry(0, "docs", isDirectory = true),
            entry(1, "docs/deep", isDirectory = true),
            entry(2, "docs/deep/a.txt"),
        )

        underTest.uiState.test {
            underTest.onQueryChanged("a.txt")

            assertThat(awaitResults().resultPaths["docs/deep/a.txt"]).isEqualTo("docs/deep")
        }
    }

    @Test
    fun `test that onCleared keeps the password that another screen of the archive holds`() =
        runTest {
            val heldByBrowser = PASSWORD.copyOf()
            zipArchivePasswords.hold(ARCHIVE, heldByBrowser)

            createViewModel().clear()

            assertThat(zipArchivePasswords[ARCHIVE]).isSameInstanceAs(heldByBrowser)
        }

    private fun createViewModel(
        entryPath: String? = null,
        archiveName: String? = null,
    ) = ZipSearchViewModel(
        getZipArchiveIndexUseCase = getZipArchiveIndexUseCase,
        zipEntryNodeMapper = zipEntryNodeMapper,
        nodeViewItemMapper = nodeViewItemMapper,
        extractZipEntryToFileUseCase = extractZipEntryToFileUseCase,
        zipEntryTypeFilterMapper = ZipEntryTypeFilterMapper(),
        zipDateFilterRangeMapper = ZipDateFilterRangeMapper(),
        zipArchivePasswords = zipArchivePasswords,
        zipEntryPreviewSiblings = zipEntryPreviewSiblings,
        validateZipPasswordUseCase = validateZipPasswordUseCase,
        defaultDispatcher = UnconfinedTestDispatcher(),
        args = ZipSearchViewModel.Args(
            archivePath = ARCHIVE,
            entryPath = entryPath,
            archiveName = archiveName,
        ),
    )

    private fun ZipSearchViewModel.clear() {
        ZipSearchViewModel::class.java.getDeclaredMethod("onCleared")
            .apply { isAccessible = true }
            .invoke(this)
    }

    private suspend fun ReceiveTurbine<ZipSearchUiState>.awaitUntil(
        predicate: (ZipSearchUiState) -> Boolean,
    ): ZipSearchUiState {
        var item = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private suspend fun ReceiveTurbine<ZipSearchUiState>.awaitResults(): ZipSearchUiState =
        awaitUntil { !it.isPreSearch }

    private suspend fun ReceiveTurbine<ZipSearchUiState>.awaitEntryOpenEvent(): ZipEntryOpenState =
        awaitUntil { it.entryOpenEvent is StateEventWithContentTriggered }.entryOpenEvent.content()

    private fun <T> StateEventWithContent<T>.content(): T =
        (this as StateEventWithContentTriggered<T>).content

    private fun ZipSearchUiState.resultNames() = results.map { it.node.name }

    private fun fileNode() = ZipEntryTypedFileNode(
        entryPath = ENTRY,
        archivePath = ARCHIVE,
        isNestedArchive = false,
        id = NodeId(1L),
        name = "plan.pdf",
        size = 1L,
        modificationTime = 0L,
        type = UnMappedFileTypeInfo(extension = "pdf"),
    )

    private fun stubExtraction(answer: () -> String) {
        extractZipEntryToFileUseCase.stub {
            on { invoke(eq(ARCHIVE), eq(ENTRY), anyOrNull()) } doAnswer { answer() }
        }
    }

    private fun stubLockedEntry(acceptedPassword: CharArray) {
        extractZipEntryToFileUseCase.stub {
            on { invoke(eq(ARCHIVE), eq(ENTRY), anyOrNull()) } doAnswer { invocation ->
                val password = invocation.arguments[2] as CharArray?
                when {
                    password == null -> throw ZipArchiveException.PasswordRequired
                    password.contentEquals(acceptedPassword) -> EXTRACTED
                    else -> throw ZipArchiveException.WrongPassword
                }
            }
        }
    }

    private fun stubImage(vararg names: String) = names.forEach { name ->
        whenever(getFileTypeInfoByNameUseCase(eq(name), any()))
            .thenReturn(StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg"))
    }

    private fun stubIndex(vararg entries: ZipArchiveEntry) {
        val index = index(*entries)
        getZipArchiveIndexUseCase.stub { on { invoke(ARCHIVE) } doAnswer { index } }
    }

    private fun index(vararg entries: ZipArchiveEntry) =
        ZipArchiveIndex(ARCHIVE, entries.associateBy { it.path }, isEncrypted = false)

    private fun entry(
        index: Int,
        path: String,
        isDirectory: Boolean = false,
        isNameDecodable: Boolean = true,
        isEncrypted: Boolean = false,
        modificationTime: Long = 0L,
    ) = ZipArchiveEntry(
        index = index,
        path = path,
        name = path.substringAfterLast('/'),
        parentPath = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() },
        size = 1L,
        modificationTime = modificationTime,
        isDirectory = isDirectory,
        isEncrypted = isEncrypted,
        isNameDecodable = isNameDecodable,
    )

    private companion object {
        const val ARCHIVE = "/storage/a.zip"
        const val ENTRY = "docs/plan.pdf"

        /**
         * 1 January 1980 00:00 UTC in epoch milliseconds, the earliest time that a zip header can
         * store.
         */
        const val EARLIEST_ZIP_TIME = 315_532_800_000L
        const val EXTRACTED = "/cache/zip_browser/plan.pdf"
        val PASSWORD = "123456".toCharArray()
        val WRONG_PASSWORD = "nope".toCharArray()
    }
}
