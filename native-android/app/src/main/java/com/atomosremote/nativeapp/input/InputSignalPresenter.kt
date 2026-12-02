package com.atomosremote.nativeapp.input

object InputSignalPresenter {
    data class SignalView(
        val format: String,
        val codecId: String,
        val available: Boolean,
        val rawAvailable: Boolean
    )

    // B48.147: show confirmed input source when a separate signal format is unavailable.
    fun displayFormatOrSource(format: String, sourceId: Int?): String {
        if (format != "Not reported by recorder") return format
        val source = InputSourceCatalog.protocolFamily.firstOrNull { it.id == sourceId }?.label
        return source?.let { "$it / format pending" } ?: format
    }

    fun build(inputFormatInfo: String?, inputCodecId: Int?, rawHex: String?): SignalView {
        // Source GET 0x8064 is not a signal-format response. It can overwrite
        // the legacy shared inputFormatInfo flow; never present that ID as format.
        val format = inputFormatInfo?.trim()?.takeIf {
            it.isNotEmpty() && !it.startsWith("Input Source ID", ignoreCase = true) &&
                !it.equals("Input source reported", ignoreCase = true) &&
                !it.matches(Regex("(?i)0x[0-9a-f]+"))
        }
            ?: "Not reported by recorder"
        return SignalView(
            format = format,
            codecId = inputCodecId?.toString() ?: "Not reported",
            available = format != "Not reported by recorder" || inputCodecId != null,
            rawAvailable = !rawHex.isNullOrBlank()
        )
    }
}
