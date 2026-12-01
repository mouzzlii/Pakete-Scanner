package at.trakuna.app

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Optional metadata kept separately from the legacy parcel TSV.
 *
 * recipientGroupId is an opaque key created only after a person has explicitly
 * confirmed that parcels belong to the same recipient. A surname is display
 * metadata only and is never a grouping key.
 */
data class RecipientWarehouseMetadata(
    val parcelId: String,
    val recipientGroupId: String?,
    val recipientLastName: String?,
    val acceptedAtEpochMillis: Long?
) {
    fun toSortingParcel(): WarehouseParcelForSorting = WarehouseParcelForSorting(
        parcelId = parcelId,
        recipientIdentityKey = recipientGroupId,
        recipientLastName = recipientLastName,
        acceptedAtEpochMillis = acceptedAtEpochMillis
    )
}

/**
 * Strict, versioned text codec for the optional recipient metadata sidecar.
 *
 * Every field is UTF-8 encoded as hexadecimal, so tabs, newlines and Unicode
 * cannot corrupt the tab-separated record structure. Unknown versions and
 * malformed records fail closed instead of silently discarding user data.
 */
object RecipientWarehouseMetadataCodec {
    private const val HEADER = "#TRAKUNA-RECIPIENT-METADATA\t1"
    private const val MAX_PARCEL_ID_LENGTH = 128
    private const val MAX_GROUP_ID_LENGTH = 128
    private const val MAX_SURNAME_LENGTH = 120

    fun encode(records: List<RecipientWarehouseMetadata>): String {
        require(records.map { it.parcelId }.distinct().size == records.size) {
            "Duplicate parcel metadata IDs are not allowed."
        }
        records.forEach(::validate)

        return buildList {
            add(HEADER)
            records.forEach { record ->
                add(
                    listOf(
                        encodeField(record.parcelId),
                        encodeField(record.recipientGroupId),
                        encodeField(record.recipientLastName),
                        record.acceptedAtEpochMillis?.toString() ?: "-"
                    ).joinToString("\t")
                )
            }
        }.joinToString("\n")
    }

    fun decode(content: String): List<RecipientWarehouseMetadata> {
        if (content.isEmpty()) return emptyList()
        val lines = content.removeSuffix("\n").split("\n")
        require(lines.firstOrNull()?.removeSuffix("\r") == HEADER) {
            "Unsupported or missing recipient metadata file version."
        }

        val records = lines.drop(1).mapIndexed { index, rawLine ->
            val line = rawLine.removeSuffix("\r")
            require(line.isNotEmpty()) { "Empty recipient metadata row at line ${index + 2}." }
            val fields = line.split('\t')
            require(fields.size == 4) { "Invalid recipient metadata row at line ${index + 2}." }

            val record = RecipientWarehouseMetadata(
                parcelId = decodeField(fields[0]) ?: "",
                recipientGroupId = decodeField(fields[1]),
                recipientLastName = decodeField(fields[2]),
                acceptedAtEpochMillis = fields[3].takeUnless { it == "-" }?.toLongOrNull()
                    ?: if (fields[3] == "-") null else throw IllegalArgumentException(
                        "Invalid acceptance timestamp at line ${index + 2}."
                    )
            )
            validate(record)
            record
        }

        require(records.map { it.parcelId }.distinct().size == records.size) {
            "Duplicate parcel metadata IDs are not allowed."
        }
        return records
    }

    private fun validate(record: RecipientWarehouseMetadata) {
        require(record.parcelId.isNotBlank() && record.parcelId.length <= MAX_PARCEL_ID_LENGTH)
        require(record.parcelId.none(Char::isISOControl))
        require(record.recipientGroupId == null ||
            (record.recipientGroupId.isNotBlank() &&
                record.recipientGroupId.length <= MAX_GROUP_ID_LENGTH &&
                record.recipientGroupId.none(Char::isISOControl)))
        require(record.recipientLastName == null ||
            (record.recipientLastName.isNotBlank() &&
                record.recipientLastName.length <= MAX_SURNAME_LENGTH &&
                record.recipientLastName.none(Char::isISOControl)))
        require(record.acceptedAtEpochMillis == null || record.acceptedAtEpochMillis >= 0L)
    }

    private fun encodeField(value: String?): String {
        if (value.isNullOrEmpty()) return "-"
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        return buildString(bytes.size * 2) {
            bytes.forEach { byte ->
                val unsigned = byte.toInt() and 0xff
                append(HEX[unsigned ushr 4])
                append(HEX[unsigned and 0x0f])
            }
        }
    }

    private fun decodeField(value: String): String? {
        if (value == "-") return null
        require(value.isNotEmpty() && value.length % 2 == 0 && value.all { it in HEX }) {
            "Invalid encoded recipient metadata field."
        }
        val bytes = ByteArray(value.length / 2) { index ->
            val high = HEX.indexOf(value[index * 2])
            val low = HEX.indexOf(value[index * 2 + 1])
            ((high shl 4) or low).toByte()
        }
        return StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    }

    private const val HEX = "0123456789abcdef"
}
