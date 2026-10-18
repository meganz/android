package mega.privacy.android.navigation.destination

import android.os.Parcel
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.parcelize.parcelableCreator
import mega.privacy.android.domain.entity.node.NodeSourceType
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NodeSourceTypeParcelerTest {

    private val parcel = Parcel.obtain()

    @After
    fun tearDown() {
        parcel.recycle()
    }

    @Test
    fun `test that write writes the value as a string`() {
        with(NodeSourceTypeParceler) { NodeSourceType.INCOMING_SHARES.write(parcel, 0) }
        parcel.setDataPosition(0)

        assertThat(parcel.readString()).isEqualTo("INCOMING_SHARES")
    }

    @Test
    fun `test that create returns the constant when the parcel contains the former enum name`() {
        parcel.writeString("RUBBISH_BIN")
        parcel.setDataPosition(0)

        assertThat(NodeSourceTypeParceler.create(parcel)).isEqualTo(NodeSourceType.RUBBISH_BIN)
    }

    @Test
    fun `test that CloudDriveNavKey keeps the node source type after a parcel round trip`() {
        val navKey = CloudDriveNavKey(
            nodeHandle = 123L,
            nodeSourceType = NodeSourceType.INCOMING_SHARES,
        )

        navKey.writeToParcel(parcel, 0)
        parcel.setDataPosition(0)

        assertThat(parcelableCreator<CloudDriveNavKey>().createFromParcel(parcel))
            .isEqualTo(navKey)
    }
}
