package nz.mega.sdk

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.test.stub.StubMegaNode
import org.junit.jupiter.api.Test

class StubMegaNodeBaseTest {

    @Test
    fun `test that copy returns the same stub without a native call`() {
        val node = StubMegaNode(handle = 1L, name = "file.txt")

        assertThat(node.copy()).isSameInstanceAs(node)
    }
}
