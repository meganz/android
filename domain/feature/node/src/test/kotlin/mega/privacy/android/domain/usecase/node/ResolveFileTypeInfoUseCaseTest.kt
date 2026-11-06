package mega.privacy.android.domain.usecase.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.TypedFileNode
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResolveFileTypeInfoUseCaseTest {
    private lateinit var underTest: ResolveFileTypeInfoUseCase

    private val getFileTypeInfoByContentUseCase = mock<GetFileTypeInfoByContentUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = ResolveFileTypeInfoUseCase(
            getFileTypeInfoByContentUseCase = getFileTypeInfoByContentUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getFileTypeInfoByContentUseCase)
    }

    @Test
    fun `test that invoke returns the mapped type without reading the content`() = runTest {
        val node = mock<TypedFileNode> { on { type } doReturn PdfFileTypeInfo }

        assertThat(underTest(node)).isEqualTo(PdfFileTypeInfo)
        verify(getFileTypeInfoByContentUseCase, never()).invoke(any(), any())
    }

    @Test
    fun `test that invoke returns the type from the content when the type is unmapped`() =
        runTest {
            val node = mock<TypedFileNode> { on { type } doReturn UnMappedFileTypeInfo("") }
            val expected = TextFileTypeInfo("text/plain", "")
            getFileTypeInfoByContentUseCase.stub {
                onBlocking { invoke(node) } doReturn expected
            }

            assertThat(underTest(node)).isEqualTo(expected)
        }

    @Test
    fun `test that invoke returns the unmapped type when the content gives no type`() =
        runTest {
            val unmapped = UnMappedFileTypeInfo("")
            val node = mock<TypedFileNode> { on { type } doReturn unmapped }
            getFileTypeInfoByContentUseCase.stub {
                onBlocking { invoke(node) } doReturn null
            }

            assertThat(underTest(node)).isEqualTo(unmapped)
        }
}
