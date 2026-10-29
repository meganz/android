package mega.privacy.android.domain.zipbrowser

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import mega.privacy.android.domain.entity.node.NodeSourceType
import org.junit.jupiter.api.Test

/**
 * The serialized value must not change, because navigation keys and saved state that older app
 * versions wrote contain it.
 */
class ZipBrowserNodeSourceTypeTest {

    @Test
    fun `test that encodeToString writes the stable value of ZIP_BROWSER`() {
        assertThat(Json.encodeToString(NodeSourceType.ZIP_BROWSER)).isEqualTo("\"ZIP_BROWSER\"")
    }

    @Test
    fun `test that decodeFromString returns ZIP_BROWSER when the input is its stable value`() {
        assertThat(Json.decodeFromString<NodeSourceType>("\"ZIP_BROWSER\""))
            .isEqualTo(NodeSourceType.ZIP_BROWSER)
    }
}
