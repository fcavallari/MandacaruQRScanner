package com.mandacaru.qrscanner.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File

/** One past scan, as shown in the history. */
@Serializable
data class HistoryEntry(
    val timestampMillis: Long,
    val kind: ContentKind,
    val app: AccountApp? = null,
    val findings: List<LinkFinding> = emptyList(),
    /** A short description of what was scanned. Always null for login and device-link codes. */
    val content: String? = null,
) {
    companion object {
        fun from(result: ScanResult, timestampMillis: Long): HistoryEntry {
            val content = result.content
            return HistoryEntry(
                timestampMillis = timestampMillis,
                kind = content.kind,
                app = (content as? QrContent.AccountLink)?.app,
                findings = result.findings,
                content = summary(content),
            )
        }

        /** Keeps what helps the person recognize the scan, and leaves out tokens and passwords. */
        private fun summary(content: QrContent): String? = when (content) {
            is QrContent.AccountLink -> null
            is QrContent.Link -> content.url
            is QrContent.Wifi -> content.ssid
            is QrContent.Phone -> content.number
            is QrContent.Sms -> content.number
            is QrContent.Crypto -> content.address
            is QrContent.Contact -> content.name ?: content.phone ?: content.email
            is QrContent.Pix -> content.payload
            is QrContent.OtherApp -> content.uri
            is QrContent.PlainText -> content.text
        }
    }
}

/** History kept in a JSON file in the app's private storage. Nothing leaves the device. */
class HistoryStore(dir: File) {
    val file = File(dir, "history.json")

    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun load(): List<HistoryEntry> {
        if (!file.exists()) return emptyList()
        return try {
            json.decodeFromString<List<HistoryEntry>>(file.readText())
        } catch (e: SerializationException) {
            emptyList()
        } catch (e: IllegalArgumentException) {
            emptyList()
        }
    }

    @Synchronized
    fun add(entry: HistoryEntry) = save((listOf(entry) + load()).take(MAX_ENTRIES))

    @Synchronized
    fun clear() = save(emptyList())

    private fun save(entries: List<HistoryEntry>) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeText(json.encodeToString(entries))
        if (!temp.renameTo(file)) {
            file.writeText(temp.readText())
            temp.delete()
        }
    }

    companion object {
        const val MAX_ENTRIES = 200
    }
}
