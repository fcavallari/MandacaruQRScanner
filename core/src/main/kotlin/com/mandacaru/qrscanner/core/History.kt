package com.mandacaru.qrscanner.core

import com.mandacaru.qrscanner.core.mandacaru.RemoteResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import java.io.File
import java.util.UUID

enum class CheckStatus {
    PENDING,
    DONE,

    /** The account was deleted while the scan was still running; its result will never come. */
    INTERRUPTED,
}

/** A Mandacaru check the person asked for on a link. */
@Serializable
data class MandacaruCheck(
    val scanId: String,
    val status: CheckStatus,
    /** Set once [status] is [CheckStatus.DONE]. */
    val result: RemoteResult? = null,
    val finishedAtMillis: Long? = null,
    /**
     * The Google account it was sent with: the gate shows a scan only to its owner. Null for
     * checks saved before this was recorded, taken as the signed-in person's.
     */
    val account: String? = null,
)

@Serializable
data class HistoryEntry(
    val timestampMillis: Long,
    val kind: ContentKind,
    val app: AccountApp? = null,
    val findings: List<LinkFinding> = emptyList(),
    /** A short description of what was scanned. Always null for login and device-link codes. */
    val content: String? = null,
    /** Null only for entries saved before entries had ids. */
    val id: String? = null,
    /** Only ever set on links. */
    val check: MandacaruCheck? = null,
    /** A warning that [findings] cannot carry, such as a Pix whose check code does not match. */
    val warning: Boolean = false,
) {
    /** What the history marks as "with a warning". The barrier is not counted: its kind already says it was blocked. */
    val hasWarning: Boolean get() = warning || findings.isNotEmpty() || kind == ContentKind.OTHER_APP

    companion object {
        fun from(result: ScanResult, timestampMillis: Long): HistoryEntry {
            val content = result.content
            return HistoryEntry(
                timestampMillis = timestampMillis,
                kind = content.kind,
                app = (content as? QrContent.AccountLink)?.app,
                findings = result.findings,
                content = summary(content),
                id = UUID.randomUUID().toString(),
                warning = (content as? QrContent.Pix)?.hasWarning == true,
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
            is QrContent.Pix -> content.code
                ?.let { listOfNotNull(it.receiverName, it.amountBrl ?: it.amount).joinToString(" · ") }
                ?.ifEmpty { null }
                ?: content.payload
            // Only the scheme: the rest of an "opens another app" code can hold a secret, such as an authenticator key.
            is QrContent.OtherApp -> "${content.scheme}:"
            is QrContent.PlainText -> content.text
        }
    }
}

class HistoryStore(dir: File) {
    internal val file = File(dir, "history.json")

    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun load(): List<HistoryEntry> {
        if (!file.exists()) return emptyList()
        return try {
            json.parseToJsonElement(file.readText()).jsonArray.mapNotNull(::decodeEntry)
        } catch (e: IllegalArgumentException) {
            // Also covers SerializationException, which extends it: a corrupt file reads as empty.
            emptyList()
        }
    }

    private fun decodeEntry(element: JsonElement): HistoryEntry? = try {
        val entry = json.decodeFromJsonElement<HistoryEntry>(element)
        // Older versions saved the whole text of an "opens another app" code, secret included.
        if (entry.kind != ContentKind.OTHER_APP) entry
        else entry.copy(content = entry.content?.substringBefore(':')?.plus(":"))
    } catch (e: IllegalArgumentException) {
        null
    }

    @Synchronized
    fun add(entry: HistoryEntry) = save((listOf(entry) + load()).take(MAX_ENTRIES))

    @Synchronized
    fun clear() = save(emptyList())

    /**
     * Records [check] on the link entry with [id]. Does nothing when the entry is gone (the history
     * was cleared) or is not a link, so a login or device-link code never gets a check.
     */
    @Synchronized
    fun updateCheck(id: String, check: MandacaruCheck) {
        val entries = load()
        val index = entries.indexOfFirst { it.id == id && it.kind == ContentKind.LINK }
        if (index < 0) return
        save(entries.toMutableList().also { it[index] = it[index].copy(check = check) })
    }

    @Synchronized
    fun pendingChecks(): List<HistoryEntry> = load().filter { it.check?.status == CheckStatus.PENDING }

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
