package com.mandacaru.qrscanner.core.mandacaru

import kotlinx.coroutines.CompletableDeferred
import java.io.IOException

/** A gate that answers from a script, in order, and records every request it gets. */
class FakeTransport : Transport {
    val requests = mutableListOf<HttpRequest>()
    private val script = ArrayDeque<suspend () -> HttpResponse>()

    fun reply(status: Int, body: String = "", headers: Map<String, String> = emptyMap()) = apply {
        script += { HttpResponse(status, headers, body) }
    }

    fun failConnection() = apply { script += { throw IOException("offline") } }

    /** Answers only once [gate] completes, like a slow request still on the wire. */
    fun replyAfter(gate: CompletableDeferred<Unit>, status: Int, body: String = "") = apply {
        script += { gate.await(); HttpResponse(status, emptyMap(), body) }
    }

    override suspend fun send(request: HttpRequest): HttpResponse {
        requests += request
        val next = script.removeFirstOrNull() ?: error("unexpected request ${request.method} ${request.path}")
        return next()
    }

    companion object {
        fun queued(scanId: String, pollAfter: Int = 5) =
            """{"scan_id": "$scanId", "status": "queued", "poll_after_seconds": $pollAfter}"""

        fun running(scanId: String) = """{"scan_id": "$scanId", "status": "running", "result": null, "error": null}"""

        fun completed(scanId: String, verdict: String = "malicious") = """
            {"scan_id": "$scanId", "status": "completed", "error": null,
             "result": {"verdict": "$verdict", "final_url": "https://fim.example/", "redirect_count": 2,
                        "cloaking": false, "findings": ["x"], "reused": false}}
        """.trimIndent()

        fun failed(scanId: String) = """
            {"scan_id": "$scanId", "status": "failed", "error": "The scan could not be completed.",
             "result": {"verdict": "unknown", "final_url": null, "redirect_count": null, "cloaking": null, "findings": []}}
        """.trimIndent()
    }
}

/** Hands out "token-1", then "token-2"... on each renewal, and counts renewals. */
class FakeIdTokens(signedIn: Boolean = true) : IdTokenSource {
    var renewals = 0
        private set
    private var current = if (signedIn) "token-1" else null

    override suspend fun current(): String? = current

    override suspend fun renewed(): String? {
        renewals++
        current = "token-${renewals + 1}"
        return current
    }
}
