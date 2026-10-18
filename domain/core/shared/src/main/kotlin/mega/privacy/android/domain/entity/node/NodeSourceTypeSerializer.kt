package mega.privacy.android.domain.entity.node

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Writes a [NodeSourceType] as its [NodeSourceType.value] only, so that the serialized form is
 * a bare string and is the same as the name that the former enum wrote.
 */
internal object NodeSourceTypeSerializer : KSerializer<NodeSourceType> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        "mega.privacy.android.domain.entity.node.NodeSourceType",
        PrimitiveKind.STRING,
    )

    override fun serialize(encoder: Encoder, value: NodeSourceType) {
        encoder.encodeString(value.value)
    }

    override fun deserialize(decoder: Decoder) = NodeSourceType(decoder.decodeString())
}
