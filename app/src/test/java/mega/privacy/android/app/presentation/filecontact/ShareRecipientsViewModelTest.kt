package mega.privacy.android.app.presentation.filecontact

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.InstantExecutorExtension
import mega.privacy.android.app.presentation.filecontact.model.FileContactListState
import mega.privacy.android.app.triggeredContent
import mega.privacy.android.core.nodecomponents.mapper.RemoveShareResultMapper
import mega.privacy.android.shared.nodes.mapper.message.NodeMoveRequestMessageMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.SensitiveNodeShareWarning
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.shares.ShareRecipient
import mega.privacy.android.domain.usecase.contact.GetContactHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.foldernode.ShareFolderUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.GetShareFolderSensitiveWarningUseCase
import mega.privacy.android.domain.usecase.shares.GetAllowedSharingPermissionsUseCase
import mega.privacy.android.domain.usecase.shares.MonitorShareRecipientsUseCase
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(
    InstantExecutorExtension::class,
    CoroutineMainDispatcherExtension::class,
)
class ShareRecipientsViewModelTest {
    private lateinit var underTest: ShareRecipientsViewModel

    private val monitorShareRecipientsUseCase = mock<MonitorShareRecipientsUseCase>()
    private val shareFolderUseCase = mock<ShareFolderUseCase>()
    private val shareFolderRequestMapper = mock<NodeMoveRequestMessageMapper>()
    private val getAllowedSharingPermissionsUseCase = mock<GetAllowedSharingPermissionsUseCase>()
    private val getContactVerificationWarningUseCase = mock<GetContactVerificationWarningUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val getShareFolderSensitiveWarningUseCase =
        mock<GetShareFolderSensitiveWarningUseCase>()
    private val getContactHandleUseCase = mock<GetContactHandleUseCase>()

    private val shareResultMapper = RemoveShareResultMapper(
        successString = { TestValues.SUCCESS_STRING },
        errorString = { TestValues.FAILURE_STRING }
    )

    @BeforeEach
    fun setUp() {
        reset(
            monitorShareRecipientsUseCase,
            shareFolderUseCase,
            getAllowedSharingPermissionsUseCase,
            getContactVerificationWarningUseCase,
            getFeatureFlagValueUseCase,
            getShareFolderSensitiveWarningUseCase,
            getContactHandleUseCase,
            shareFolderRequestMapper,
        )
        getContactHandleUseCase.stub {
            onBlocking { invoke(TestValues.CONTACT_EMAIL) } doReturn TestValues.CONTACT_HANDLE
        }
    }

    private fun initUnderTest() {
        underTest = ShareRecipientsViewModel(
            args = ShareRecipientsViewModel.Args(
                folderName = TestValues.FOLDER_NAME,
                folderHandle = TestValues.NODE_HANDLE,
            ),
            monitorShareRecipientsUseCase = monitorShareRecipientsUseCase,
            shareFolderUseCase = shareFolderUseCase,
            removeShareResultMapper = shareResultMapper,
            nodeMoveRequestMessageMapper = shareFolderRequestMapper,
            getAllowedSharingPermissionsUseCase = getAllowedSharingPermissionsUseCase,
            getContactVerificationWarningUseCase = getContactVerificationWarningUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getShareFolderSensitiveWarningUseCase = getShareFolderSensitiveWarningUseCase,
            getContactHandleUseCase = getContactHandleUseCase,
        )
    }

    @Test
    fun `test that loading state is emitted while loading`() = runTest {
        monitorShareRecipientsUseCase.stub { on { invoke(any()) }.thenReturn(flow { awaitCancellation() }) }
        initUnderTest()
        underTest.state.test {
            assertThat(awaitItem()).isInstanceOf(FileContactListState.Loading::class.java)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that data state is emitted once use case returns`() = runTest {
        stubForData()

        initUnderTest()

        underTest.state.test {
            assertThat(awaitItem()).isInstanceOf(FileContactListState.Data::class.java)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that removeShare calls share folder use case when the contact handle matches`() =
        runTest {
            monitorShareRecipientsUseCase.stub { on { invoke(any()) }.thenReturn(flow { awaitCancellation() }) }
            initUnderTest()

            underTest.removeShare(
                listOf(
                    TestValues.contactMock,
                    TestValues.nonContactMock,
                )
            )

            verify(shareFolderUseCase).invoke(
                nodeIds = listOf(TestValues.NODE_ID),
                contactData = listOf(TestValues.CONTACT_EMAIL, TestValues.NON_CONTACT_EMAIL),
                accessPermission = AccessPermission.UNKNOWN
            )
        }

    @Test
    fun `test that error removing a share returns an error message in shareRemovedEvent`() =
        runTest {
            stubForData()
            shareFolderUseCase.stub {
                on {
                    invoke(
                        any(),
                        any(),
                        any()
                    )
                }.thenAnswer { throw RuntimeException("Error") }
            }
            initUnderTest()

            underTest.state.test {
                awaitItem()
                underTest.removeShare(
                    listOf(TestValues.contactMock)
                )
                val actual = awaitItem() as? FileContactListState.Data
                assertThat(actual?.shareRemovedEvent?.triggeredContent()).isEqualTo(TestValues.FAILURE_STRING)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that removing a share success result is displayed if returned`() = runTest {
        stubForData()

        shareFolderUseCase.stub {
            on {
                invoke(
                    any(),
                    any(),
                    any()
                )
            }.thenReturn(
                MoveRequestResult.ShareMovement(
                    count = 1,
                    errorCount = 0,
                    nodes = listOf(TestValues.NODE_HANDLE)
                )
            )
        }
        initUnderTest()

        underTest.state.test {
            assert(awaitItem() is FileContactListState.Data)
            underTest.removeShare(
                listOf(
                    TestValues.contactMock,
                )
            )
            val actual = awaitItem() as? FileContactListState.Data
            assertThat(actual?.shareRemovedEvent?.triggeredContent()).isEqualTo(TestValues.SUCCESS_STRING)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that when share removed event is handled it is set to consumed`() = runTest {
        stubForData()
        shareFolderUseCase.stub {
            on {
                invoke(
                    any(),
                    any(),
                    any()
                )
            }.thenAnswer { throw RuntimeException("Error") }
        }
        initUnderTest()

        underTest.state.test {
            awaitItem()
            underTest.removeShare(
                listOf(
                    TestValues.contactMock,
                )
            )
            assertThat((awaitItem() as? FileContactListState.Data)?.shareRemovedEvent?.triggeredContent()).isEqualTo(
                TestValues.FAILURE_STRING
            )
            underTest.onShareRemovedEventHandled()
            assertThat((awaitItem() as? FileContactListState.Data)?.shareRemovedEvent).isInstanceOf(
                StateEventWithContentConsumed::class.java
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that share folder use case is called with correct parameters when shareFolder is called`() =
        runTest {
            stubForData()
            shareFolderRequestMapper.stub { on { invoke(any()) }.thenReturn(TestValues.SUCCESS_STRING) }
            shareFolderUseCase.stub {
                on {
                    invoke(
                        any(),
                        any(),
                        any()
                    )
                } doReturn MoveRequestResult.ShareMovement(2, 0, emptyList())
            }
            initUnderTest()

            val expectedPermission = AccessPermission.READWRITE
            underTest.shareFolder(
                listOf(
                    TestValues.CONTACT_EMAIL,
                    TestValues.NON_CONTACT_EMAIL,
                ),
                expectedPermission
            )

            verify(shareFolderUseCase).invoke(
                nodeIds = listOf(TestValues.NODE_ID),
                contactData = listOf(TestValues.CONTACT_EMAIL, TestValues.NON_CONTACT_EMAIL),
                accessPermission = expectedPermission
            )
        }

    @Test
    fun `test that sharing in progress is true while the use case is in progress`() = runTest {
        stubForData()
        shareFolderRequestMapper.stub { on { invoke(any()) }.thenReturn(TestValues.SUCCESS_STRING) }
        val gate = CompletableDeferred<MoveRequestResult.ShareMovement>()
        shareFolderUseCase.stub {
            on {
                invoke(
                    any(),
                    any(),
                    any()
                )
            }.doSuspendableAnswer {
                gate.await()
            }
        }
        val result = MoveRequestResult.ShareMovement(
            count = 1,
            errorCount = 0,
            nodes = listOf(TestValues.NODE_HANDLE)
        )
        val expectedPermission = AccessPermission.READWRITE
        initUnderTest()

        underTest.state.test {
            awaitItem()
            underTest.shareFolder(
                listOf(
                    TestValues.CONTACT_EMAIL,
                ),
                expectedPermission,
            )
            val sharingStartedEvent = awaitItem() as? FileContactListState.Data
            assertThat(sharingStartedEvent?.sharingCompletedEvent).isInstanceOf(
                StateEventWithContentConsumed::class.java
            )
            assertThat(sharingStartedEvent?.sharingInProgress).isTrue()
            gate.complete(result)
            val actual = awaitItem() as? FileContactListState.Data
            assertThat(actual?.sharingCompletedEvent?.triggeredContent()).isEqualTo(TestValues.SUCCESS_STRING)
            assertThat(actual?.sharingInProgress).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that error sharing a folder returns an error message in sharingCompletedEvent`() =
        runTest {
            stubForData()
            shareFolderRequestMapper.stub { on { invoke(any()) }.thenReturn(TestValues.FAILURE_STRING) }
            shareFolderUseCase.stub {
                on {
                    invoke(
                        any(),
                        any(),
                        any()
                    )
                }.thenAnswer { throw RuntimeException("Error") }
            }
            val expectedPermission = AccessPermission.READWRITE
            initUnderTest()

            underTest.state.test {
                awaitItem()
                underTest.shareFolder(
                    listOf(TestValues.CONTACT_EMAIL),
                    expectedPermission,
                )
                val actual = awaitItem() as? FileContactListState.Data
                assertThat(actual?.sharingCompletedEvent?.triggeredContent()).isEqualTo(TestValues.FAILURE_STRING)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that a share folder success result is displayed if returned`() = runTest {
        stubForData()
        shareFolderRequestMapper.stub { on { invoke(any()) }.thenReturn(TestValues.SUCCESS_STRING) }
        shareFolderUseCase.stub {
            on {
                invoke(
                    any(),
                    any(),
                    any()
                )
            }.thenReturn(
                MoveRequestResult.ShareMovement(
                    count = 1,
                    errorCount = 0,
                    nodes = listOf(TestValues.NODE_HANDLE)
                )
            )
        }
        val expectedPermission = AccessPermission.READWRITE
        initUnderTest()

        underTest.state.test {
            awaitItem()
            underTest.shareFolder(
                listOf(
                    TestValues.CONTACT_EMAIL,
                ),
                expectedPermission,
            )
            val actual = awaitItem() as? FileContactListState.Data
            assertThat(actual?.sharingCompletedEvent?.triggeredContent()).isEqualTo(TestValues.SUCCESS_STRING)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that when share folder completed event is handled it is set to consumed`() = runTest {
        stubForData()
        shareFolderRequestMapper.stub { on { invoke(any()) }.thenReturn(TestValues.FAILURE_STRING) }
        shareFolderUseCase.stub {
            on {
                invoke(
                    any(),
                    any(),
                    any()
                )
            }.thenAnswer { throw RuntimeException("Error") }
        }
        val expectedPermission = AccessPermission.READWRITE
        initUnderTest()

        underTest.state.test {
            awaitItem()
            underTest.shareFolder(
                listOf(
                    TestValues.CONTACT_EMAIL,
                ),
                expectedPermission,
            )
            assertThat((awaitItem() as? FileContactListState.Data)?.sharingCompletedEvent?.triggeredContent()).isEqualTo(
                TestValues.FAILURE_STRING
            )
            underTest.onSharingCompletedEventHandled()
            assertThat((awaitItem() as? FileContactListState.Data)?.sharingCompletedEvent).isInstanceOf(
                StateEventWithContentConsumed::class.java
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that changePermissions calls share folder use case when the contact handle matches`() =
        runTest {
            monitorShareRecipientsUseCase.stub { on { invoke(any()) }.thenReturn(flow { awaitCancellation() }) }
            initUnderTest()

            val newPermission = AccessPermission.READWRITE
            underTest.changePermissions(
                listOf(
                    TestValues.contactMock,
                    TestValues.nonContactMock,
                ),
                newPermission
            )

            verify(shareFolderUseCase).invoke(
                nodeIds = listOf(TestValues.NODE_ID),
                contactData = listOf(TestValues.CONTACT_EMAIL, TestValues.NON_CONTACT_EMAIL),
                accessPermission = newPermission
            )
        }

    @Test
    fun `test that removeShare does not call share folder use case when the contact handle does not match`() =
        runTest {
            stubForData()
            getContactHandleUseCase.stub {
                onBlocking { invoke(TestValues.CONTACT_EMAIL) } doReturn TestValues.OTHER_USER_HANDLE
            }
            initUnderTest()

            underTest.state.test {
                awaitItem()
                underTest.removeShare(listOf(TestValues.contactMock))
                val actual = awaitItem() as? FileContactListState.Data
                assertThat(actual?.shareRemovedEvent?.triggeredContent())
                    .isEqualTo(TestValues.FAILURE_STRING)
                cancelAndIgnoreRemainingEvents()
            }
            verify(shareFolderUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that removeShare only removes the matching recipients when one contact handle does not match`() =
        runTest {
            monitorShareRecipientsUseCase.stub { on { invoke(any()) }.thenReturn(flow { awaitCancellation() }) }
            getContactHandleUseCase.stub {
                onBlocking { invoke(TestValues.CONTACT_EMAIL) } doReturn null
            }
            initUnderTest()

            underTest.removeShare(
                listOf(
                    TestValues.contactMock,
                    TestValues.nonContactMock,
                )
            )

            verify(shareFolderUseCase).invoke(
                nodeIds = listOf(TestValues.NODE_ID),
                contactData = listOf(TestValues.NON_CONTACT_EMAIL),
                accessPermission = AccessPermission.UNKNOWN
            )
        }

    @Test
    fun `test that changePermissions does not call share folder use case when the contact handle does not match`() =
        runTest {
            stubForData()
            shareFolderRequestMapper.stub { on { invoke(any()) }.thenReturn(TestValues.FAILURE_STRING) }
            getContactHandleUseCase.stub {
                onBlocking { invoke(TestValues.CONTACT_EMAIL) } doReturn TestValues.OTHER_USER_HANDLE
            }
            initUnderTest()

            underTest.state.test {
                awaitItem()
                underTest.changePermissions(
                    listOf(TestValues.contactMock),
                    AccessPermission.FULL,
                )
                val actual = awaitItem() as? FileContactListState.Data
                assertThat(actual?.sharingCompletedEvent?.triggeredContent())
                    .isEqualTo(TestValues.FAILURE_STRING)
                cancelAndIgnoreRemainingEvents()
            }
            verify(shareFolderUseCase, never()).invoke(any(), any(), any())
            verify(shareFolderRequestMapper).invoke(
                argThat { count == 1 && errorCount == 1 }
            )
        }

    @Test
    fun `test that changePermissions only changes the matching recipients when one contact handle does not match`() =
        runTest {
            monitorShareRecipientsUseCase.stub { on { invoke(any()) }.thenReturn(flow { awaitCancellation() }) }
            getContactHandleUseCase.stub {
                onBlocking { invoke(TestValues.CONTACT_EMAIL) } doReturn TestValues.OTHER_USER_HANDLE
            }
            shareFolderUseCase.stub {
                onBlocking { invoke(any(), any(), any()) } doReturn MoveRequestResult.ShareMovement(
                    count = 1,
                    errorCount = 0,
                    nodes = listOf(TestValues.NODE_HANDLE),
                )
            }
            initUnderTest()

            val newPermission = AccessPermission.READ
            underTest.changePermissions(
                listOf(
                    TestValues.contactMock,
                    TestValues.nonContactMock,
                ),
                newPermission
            )

            verify(shareFolderUseCase).invoke(
                nodeIds = listOf(TestValues.NODE_ID),
                contactData = listOf(TestValues.NON_CONTACT_EMAIL),
                accessPermission = newPermission
            )
        }

    @Test
    fun `test that ui data state contains the expected data`() = runTest {
        val expectedPermissions = setOf(AccessPermission.FULL, AccessPermission.READ)
        val expectedRecipients = listOf(
            mock<ShareRecipient.Contact>(),
            mock<ShareRecipient.NonContact>(),
        )
        getAllowedSharingPermissionsUseCase.stub {
            on { invoke(any()) }.thenReturn(expectedPermissions)
        }
        monitorShareRecipientsUseCase.stub {
            on { invoke(any()) }.thenReturn(
                flow {
                    emit(
                        expectedRecipients
                    )
                    awaitCancellation()
                }
            )
        }

        initUnderTest()

        underTest.state.test {
            val actual = awaitItem()
            assertThat(actual).isInstanceOf(FileContactListState.Data::class.java)
            assertThat((actual as FileContactListState.Data).recipients).isEqualTo(
                expectedRecipients
            )
            assertThat(actual.accessPermissions).isEqualTo(expectedPermissions)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that show verified contact warning field is set to true if use case returns true`() =
        runTest {
            stubForData()
            getContactVerificationWarningUseCase.stub {
                on { invoke() }.thenReturn(true)
            }

            initUnderTest()

            underTest.state.test {
                val actual = awaitItem()
                assertThat((actual as FileContactListState.Data).isContactVerificationWarningEnabled).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that navigateToAddContactEvent is triggered when onAddContactClicked and compose picker disabled`() =
        runTest {
            stubForData()
            getFeatureFlagValueUseCase.stub {
                on { invoke(ApiFeatures.ContactComposeFeature) } doReturn false
            }
            initUnderTest()

            underTest.state.test {
                awaitItem()
                underTest.onAddContactClicked()
                val actual = awaitItem() as FileContactListState.Data
                assertThat(actual.navigateToAddContactEvent.triggeredContent())
                    .isEqualTo(TestValues.NODE_HANDLE)
                assertThat(actual.sensitiveNodeShareWarning)
                    .isEqualTo(SensitiveNodeShareWarning.None)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that navigateToAddContactEvent is triggered when onAddContactClicked and no sensitive warning`() =
        runTest {
            stubForData()
            getFeatureFlagValueUseCase.stub {
                on { invoke(ApiFeatures.ContactComposeFeature) } doReturn true
            }
            getShareFolderSensitiveWarningUseCase.stub {
                on { invoke(any()) } doReturn SensitiveNodeShareWarning.None
            }
            initUnderTest()

            underTest.state.test {
                awaitItem()
                underTest.onAddContactClicked()
                val actual = awaitItem() as FileContactListState.Data
                assertThat(actual.navigateToAddContactEvent.triggeredContent())
                    .isEqualTo(TestValues.NODE_HANDLE)
                assertThat(actual.sensitiveNodeShareWarning)
                    .isEqualTo(SensitiveNodeShareWarning.None)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that warning is shown when onAddContactClicked and folder is sensitive`() = runTest {
        stubForData()
        getFeatureFlagValueUseCase.stub {
            on { invoke(ApiFeatures.ContactComposeFeature) } doReturn true
        }
        getShareFolderSensitiveWarningUseCase.stub {
            on { invoke(any()) } doReturn SensitiveNodeShareWarning.Folder
        }
        initUnderTest()

        underTest.state.test {
            awaitItem()
            underTest.onAddContactClicked()
            val actual = awaitItem() as FileContactListState.Data
            assertThat(actual.sensitiveNodeShareWarning).isEqualTo(SensitiveNodeShareWarning.Folder)
            assertThat(actual.navigateToAddContactEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that confirming the warning triggers navigateToAddContactEvent and clears the warning`() =
        runTest {
            stubForData()
            getFeatureFlagValueUseCase.stub {
                on { invoke(ApiFeatures.ContactComposeFeature) } doReturn true
            }
            getShareFolderSensitiveWarningUseCase.stub {
                on { invoke(any()) } doReturn SensitiveNodeShareWarning.Folder
            }
            initUnderTest()

            underTest.state.test {
                awaitItem()
                underTest.onAddContactClicked()
                awaitItem()
                underTest.onShareHiddenNodeWarningConfirmed()
                val actual = awaitItem() as FileContactListState.Data
                assertThat(actual.sensitiveNodeShareWarning)
                    .isEqualTo(SensitiveNodeShareWarning.None)
                assertThat(actual.navigateToAddContactEvent.triggeredContent())
                    .isEqualTo(TestValues.NODE_HANDLE)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that dismissing the warning clears it without navigating`() = runTest {
        stubForData()
        getFeatureFlagValueUseCase.stub {
            on { invoke(ApiFeatures.ContactComposeFeature) } doReturn true
        }
        getShareFolderSensitiveWarningUseCase.stub {
            on { invoke(any()) } doReturn SensitiveNodeShareWarning.Folders
        }
        initUnderTest()

        underTest.state.test {
            awaitItem()
            underTest.onAddContactClicked()
            awaitItem()
            underTest.clearAddContactState()
            val actual = awaitItem() as FileContactListState.Data
            assertThat(actual.sensitiveNodeShareWarning).isEqualTo(SensitiveNodeShareWarning.None)
            assertThat(actual.navigateToAddContactEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun stubForData() {
        getAllowedSharingPermissionsUseCase.stub {
            on { invoke(any()) }.thenReturn(setOf(AccessPermission.FULL))
        }
        monitorShareRecipientsUseCase.stub {
            on { invoke(any()) }.thenReturn(
                flow {
                    emit(
                        listOf(
                            mock<ShareRecipient.Contact>(),
                            mock<ShareRecipient.NonContact>(),
                        )
                    )
                    awaitCancellation()
                }
            )
        }
        getContactVerificationWarningUseCase.stub { on { invoke() } doReturn false }
    }


    private data object TestValues {
        const val CONTACT_EMAIL = "contactEmail"
        const val CONTACT_HANDLE = 456L
        const val OTHER_USER_HANDLE = 789L
        val contactMock = mock<ShareRecipient.Contact> {
            on { email }.thenReturn(CONTACT_EMAIL)
            on { handle }.thenReturn(CONTACT_HANDLE)
        }
        const val NON_CONTACT_EMAIL = "nonContactEmail"
        val nonContactMock = mock<ShareRecipient.NonContact> {
            on { email }.thenReturn(NON_CONTACT_EMAIL)
        }
        const val FAILURE_STRING = "NoSuccessResult"
        const val SUCCESS_STRING = "NoSuccessResult"
        const val NODE_HANDLE = 123L
        val NODE_ID = NodeId(NODE_HANDLE)
        const val FOLDER_NAME = "folderName"
    }
}