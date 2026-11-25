package mega.privacy.android.domain.usecase.node

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorRootNodeLoadedUseCaseTest {
    private lateinit var underTest: MonitorRootNodeLoadedUseCase

    private val rootNodeExistsUseCase = mock<RootNodeExistsUseCase>()
    private val monitorFetchNodesFinishUseCase = mock<MonitorFetchNodesFinishUseCase>()

    private val fetchNodesFinish = MutableSharedFlow<Boolean>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorRootNodeLoadedUseCase(
            rootNodeExistsUseCase = rootNodeExistsUseCase,
            monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(rootNodeExistsUseCase, monitorFetchNodesFinishUseCase)
        whenever(monitorFetchNodesFinishUseCase()).thenReturn(fetchNodesFinish)
    }

    @Test
    fun `test that invoke emits true first when the root node exists`() = runTest {
        rootNodeExistsUseCase.stub { onBlocking { invoke() }.thenReturn(true) }

        underTest().test {
            assertThat(awaitItem()).isTrue()
        }
    }

    @Test
    fun `test that invoke emits false first when the root node does not exist`() = runTest {
        rootNodeExistsUseCase.stub { onBlocking { invoke() }.thenReturn(false) }

        underTest().test {
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that invoke emits true when fetch nodes finishes after the root node did not exist`() =
        runTest {
            rootNodeExistsUseCase.stub { onBlocking { invoke() }.thenReturn(false) }

            underTest().test {
                assertThat(awaitItem()).isFalse()

                rootNodeExistsUseCase.stub { onBlocking { invoke() }.thenReturn(true) }
                fetchNodesFinish.emit(true)

                assertThat(awaitItem()).isTrue()
            }
        }

    @Test
    fun `test that invoke emits true when fetch nodes finishes while the root node is checked`() =
        runTest {
            var checks = 0
            rootNodeExistsUseCase.stub {
                onBlocking { invoke() }.doSuspendableAnswer {
                    checks++
                    if (checks == 1) {
                        fetchNodesFinish.emit(true)
                        false
                    } else {
                        true
                    }
                }
            }

            underTest().test {
                assertThat(awaitItem()).isFalse()
                assertThat(awaitItem()).isTrue()
            }
        }

    @Test
    fun `test that invoke does not emit a repeated value when fetch nodes finishes after the root node existed`() =
        runTest {
            rootNodeExistsUseCase.stub { onBlocking { invoke() }.thenReturn(true) }

            underTest().test {
                assertThat(awaitItem()).isTrue()

                fetchNodesFinish.emit(true)

                expectNoEvents()
            }
        }

    @Test
    fun `test that invoke throws when the root node check fails`() = runTest {
        val error = RuntimeException("root node check failed")
        rootNodeExistsUseCase.stub { onBlocking { invoke() }.thenThrow(error) }

        underTest().test {
            val actual = awaitError()
            assertThat(actual).isInstanceOf(RuntimeException::class.java)
            assertThat(actual).hasMessageThat().isEqualTo(error.message)
        }
    }
}
