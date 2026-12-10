package com.rentease.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

object MoneyAmountSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("MoneyAmount", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String) {
        val amount = value.toBigDecimal().setScale(2, RoundingMode.UNNECESSARY)
        if (encoder is JsonEncoder) {
            encoder.encodeJsonElement(JsonPrimitive(amount))
        } else {
            encoder.encodeString(amount.toPlainString())
        }
    }

    override fun deserialize(decoder: Decoder): String {
        val raw = if (decoder is JsonDecoder) {
            decoder.decodeJsonElement().jsonPrimitive.content
        } else {
            decoder.decodeString()
        }
        return BigDecimal(raw).setScale(2, RoundingMode.UNNECESSARY).toPlainString()
    }
}
