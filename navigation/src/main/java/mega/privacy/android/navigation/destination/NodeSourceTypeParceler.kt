package mega.privacy.android.navigation.destination

import android.os.Parcel
import kotlinx.parcelize.Parceler
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Writes a [NodeSourceType] to a [Parcel] as its [NodeSourceType.value].
 *
 * Parcelize cannot write [NodeSourceType] without help, because it is a class from a JVM module
 * and is not Parcelable. Use it with
 * `@TypeParceler<NodeSourceType, NodeSourceTypeParceler>()` on a Parcelize class.
 * The value is written as a String, so that a Parcel saved when [NodeSourceType] was an enum
 * (Parcelize wrote the enum name) can still be read.
 */
object NodeSourceTypeParceler : Parceler<NodeSourceType> {

    override fun create(parcel: Parcel) = NodeSourceType(requireNotNull(parcel.readString()))

    override fun NodeSourceType.write(parcel: Parcel, flags: Int) {
        parcel.writeString(value)
    }
}
