package com.mandacaru.qrscanner.core.rules

/** A short list of references for warnings about names often seen in Brazilian payments and services. */
internal object BrazilianDomainRules {
    private class Reference(val domains: Set<String>, vararg val names: String)

    private val references = listOf(
        Reference(setOf("correios.com.br"), "correios"),
        Reference(setOf("gov.br"), "govbr", "receitafederal", "detran"),
        Reference(setOf("bb.com.br", "bancodobrasil.com.br"), "bancodobrasil"),
        Reference(setOf("caixa.gov.br"), "caixatem", "caixaeconomica", "caixaeconomicafederal"),
        Reference(setOf("itau.com.br"), "itau"),
        Reference(setOf("bradesco.com.br", "banco.bradesco"), "bradesco"),
        Reference(setOf("nubank.com.br", "nu.com.br", "nubank.com"), "nubank"),
        Reference(setOf("santander.com.br", "santander.com", "santandernetibe.com.br"), "santander"),
        Reference(
            setOf(
                "mercadopago.com.br", "mercadopago.com",
                "mercadolivre.com.br", "mercadolivre.com", "mercadolibre.com",
            ),
            "mercadopago", "mercadolivre",
        ),
        Reference(
            setOf("pagbank.com.br", "pagbank.com", "pagseguro.com.br", "pagseguro.com", "pagseguro.uol.com.br"),
            "pagbank", "pagseguro",
        ),
        Reference(setOf("picpay.com", "picpay.com.br"), "picpay"),
    )

    private val qualifiers = listOf(
        "atendimento", "pagamentos", "pagamento", "rastreio", "suporte", "acesso", "login", "taxas", "taxa",
        "br", "meu", "minha", "app", "oficial",
    )
    private val ambiguousWords = setOf("correio", "correias")

    fun resemblesReference(host: String): Boolean {
        val labels = host.split('.')
        if (labels.size < 2) return false
        val paddedHost = ".$host."
        // Check complete labels even when they are subdomains of an unrelated site. This is an
        // imitation hint, so we don't need to guess which labels form the registrable domain.
        val candidates = labels.dropLast(1).flatMap { label ->
            if (label.startsWith("xn--")) emptyList() else nameCandidates(label)
        }.flatMap { listOf(it, it.replace("rn", "m")) }.toSet()

        return references.any { reference ->
            val underReference = reference.domains.any { host == it || host.endsWith(".$it") }
            !underReference && (reference.domains.any { ".$it." in paddedHost } || reference.names.any { name ->
                candidates.any { it == name || (name.length >= 6 && oneEditAway(it, name)) }
            })
        }
    }

    private fun nameCandidates(label: String): List<String> = buildList {
        addAll(label.split('-').filterNot { it in ambiguousWords })
        // Match names with a hyphen between words, and with one common qualifier before or after.
        val compact = label.replace("-", "")
        if (compact !in ambiguousWords) add(compact)
        for (qualifier in qualifiers) {
            if (compact.startsWith(qualifier)) add(compact.removePrefix(qualifier))
            if (compact.endsWith(qualifier)) add(compact.removeSuffix(qualifier))
        }
    }

    /** One insertion, deletion, replacement, or adjacent transposition. */
    private fun oneEditAway(candidate: String, name: String): Boolean {
        if (kotlin.math.abs(candidate.length - name.length) > 1) return false
        val shared = candidate.commonPrefixWith(name).length
        if (candidate.length != name.length) {
            val longer = if (candidate.length > name.length) candidate else name
            val shorter = if (candidate.length > name.length) name else candidate
            return longer.drop(shared + 1) == shorter.drop(shared)
        }
        if (shared == name.length) return false
        if (candidate.drop(shared + 1) == name.drop(shared + 1)) return true
        return shared + 1 < name.length && candidate[shared] == name[shared + 1] &&
            candidate[shared + 1] == name[shared] && candidate.drop(shared + 2) == name.drop(shared + 2)
    }
}
