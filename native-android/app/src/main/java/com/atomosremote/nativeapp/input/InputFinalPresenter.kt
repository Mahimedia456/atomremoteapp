package com.atomosremote.nativeapp.input

/**
 * 20.03.6.14 final read-only presentation rules.
 *
 * Important:
 * - This layer does not send BLE commands.
 * - It does not infer unsupported values.
 * - Repeated/opaque recorder payloads are presented as capability evidence,
 *   not falsely labelled as a current scalar setting.
 */
object InputFinalPresenter {
    data class FinalValue(
        val text: String,
        val verified: Boolean,
        val capabilityOnly: Boolean = false
    )

    fun current(value: String): FinalValue {
        return when {
            value == "GET mapping pending" ->
                FinalValue(value, verified = false)

            value == "Not reported by recorder" ->
                FinalValue("Not reported by recorder", verified = false)

            value == "Recorder value received" ->
                FinalValue("Recorder reported a value", verified = false)

            value == "Recorder metadata received" ->
                FinalValue("Recorder metadata available", verified = false)

            else ->
                FinalValue(value, verified = true)
        }
    }

    // B48.147: restore visibility without guessing the current scalar from a list.
    fun receivedReadback(value: String, rawHex: String?): FinalValue {
        if (value != "GET mapping pending") return current(value)
        val bytes = rawHex?.takeIf { it.length % 2 == 0 && it.isNotEmpty() }?.let { hex ->
            runCatching { hex.chunked(2).map { it.toInt(16) } }.getOrNull()
        } ?: return current(value)
        // Only count a complete field-1 length-delimited payload interpreted as varints.
        // Its meaning (options, nested message, or actual setting) remains unverified.
        val count = if (bytes.size >= 3 && bytes[0] == 10 && bytes[1] == bytes.size - 2 && bytes[1] < 128 && bytes.last() < 128) {
            val payload = bytes.drop(2)
            if (payload.all { it < 128 }) payload.size else null
        } else null
        return FinalValue(
            if (count != null) "$count data ${if (count == 1) "entry" else "entries"} received" else "GET data received",
            verified = false, capabilityOnly = true
        )
    }

    data class EntryEvidence(val entries: List<Int>, val currentId: Int?)

    // B48.148: only exact scalar field-1 or complete packed field-1 evidence.
    // Packed data has no selected marker, and may be an opaque nested message.
    fun inspectEntries(rawHex: String?): EntryEvidence {
        val empty = EntryEvidence(emptyList(), null)
        val raw = rawHex ?: return empty
        if (raw.length !in 4..1024 || raw.length % 2 != 0 || !raw.all { it in "0123456789abcdefABCDEF" }) return empty
        val bytes = raw.chunked(2).map { it.toInt(16) }
        var pos = 1
        fun readVarint(): Int? {
            var value = 0L
            var shift = 0
            while (pos < bytes.size && shift <= 28) {
                val x = bytes[pos++]
                value = value or ((x and 127).toLong() shl shift)
                if (x < 128) return value.takeIf { it <= Int.MAX_VALUE }?.toInt()
                shift += 7
            }
            return null
        }
        if (bytes[0] == 8) {
            val id = readVarint() ?: return empty
            return if (pos == bytes.size) EntryEvidence(listOf(id), id) else empty
        }
        if (bytes[0] != 10) return empty
        val count = readVarint() ?: return empty
        if (count <= 0 || count != bytes.size - pos) return empty
        val entries = mutableListOf<Int>()
        while (pos < bytes.size) entries.add(readVarint() ?: return empty)
        return EntryEvidence(entries, null)
    }

    fun capability(value: String, rawHex: String?): FinalValue {
        if (value == "Not reported by recorder") {
            return FinalValue("Not reported by recorder", verified = false, capabilityOnly = true)
        }

        if (value != "Recorder value received") {
            return FinalValue(value, verified = true, capabilityOnly = true)
        }

        val count = packedField1Count(rawHex)
        return if (count != null && count > 0) {
            FinalValue(
                "$count recorder option${if (count == 1) "" else "s"} reported",
                verified = true,
                capabilityOnly = true
            )
        } else {
            FinalValue(
                "Recorder capability data received",
                verified = true,
                capabilityOnly = true
            )
        }
    }

    private fun packedField1Count(rawHex: String?): Int? {
        if (rawHex.isNullOrBlank() || rawHex.length < 4) return null
        val bytes = runCatching {
            rawHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        }.getOrNull() ?: return null

        if ((bytes[0].toInt() and 0xFF) != 0x0A) return null
        val len = bytes[1].toInt() and 0xFF
        if (len <= 0 || bytes.size < 2 + len) return null

        var i = 2
        val end = 2 + len
        var count = 0
        while (i < end) {
            var shift = 0
            while (i < end && shift <= 28) {
                val b = bytes[i].toInt() and 0xFF
                i += 1
                if ((b and 0x80) == 0) {
                    count += 1
                    break
                }
                shift += 7
            }
        }
        return count.takeIf { it > 0 }
    }
}
