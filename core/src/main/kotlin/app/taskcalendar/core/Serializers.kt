package app.taskcalendar.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** Reads a date or a time, and refuses other text as any other faulty input is refused. */
private fun <T> readTime(
    decoder: Decoder,
    parse: (String) -> T,
): T {
    val text = decoder.decodeString()
    return try {
        parse(text)
    } catch (refused: DateTimeParseException) {
        throw SerializationException("Not a date or a time", refused)
    }
}

/** JSON format shared by the server, the web API and the phone database. */
val AppJson =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: LocalDate,
    ) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): LocalDate = readTime(decoder, LocalDate::parse)
}

object LocalTimeSerializer : KSerializer<LocalTime> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalTime", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: LocalTime,
    ) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): LocalTime = readTime(decoder, LocalTime::parse)
}
