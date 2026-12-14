package com.mandacaru.qrscanner

import com.mandacaru.qrscanner.core.AccountApp
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.Coin
import com.mandacaru.qrscanner.core.ContentKind
import com.mandacaru.qrscanner.core.LinkFinding
import com.mandacaru.qrscanner.core.PixKeyType
import com.mandacaru.qrscanner.core.mandacaru.Refusal
import com.mandacaru.qrscanner.core.mandacaru.RemoteVerdict
import com.mandacaru.qrscanner.ui.ResultText
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reads the real strings.xml, so a missing or reworded text fails here and not on a phone. */
class ResultTextTest {

    private val texts: Map<String, String> = run {
        val file = File("src/main/res/values/strings.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }

    private val namesById: Map<Int, String> =
        R.string::class.java.fields.associate { it.getInt(null) to it.name }

    private fun text(id: Int): String {
        val name = namesById[id] ?: error("no string resource with id $id")
        return texts[name] ?: error("string '$name' is not in strings.xml")
    }

    @Test
    fun everyKindFindingActionAppAndCoinHasText() {
        ContentKind.entries.forEach { assertTrue(it.name, text(ResultText.kind(it)).isNotBlank()) }
        LinkFinding.entries.forEach { assertTrue(it.name, text(ResultText.finding(it)).isNotBlank()) }
        AccountApp.entries.forEach {
            assertTrue(it.name, text(ResultText.appName(it)).isNotBlank())
            assertTrue(it.name, text(ResultText.barrierWhere(it)).isNotBlank())
        }
        Coin.entries.forEach { assertTrue(it.name, text(ResultText.coin(it)).isNotBlank()) }
        PixKeyType.entries.forEach { assertTrue(it.name, text(ResultText.pixKeyType(it)).isNotBlank()) }
        Action.entries.forEach {
            assertTrue(it.name, text(ResultText.action(it, hasWarning = false)).isNotBlank())
            assertTrue(it.name, text(ResultText.action(it, hasWarning = true)).isNotBlank())
        }
    }

    @Test
    fun barrierTextExplainsAccountAccessAndWhereLinkingReallyHappens() {
        assertTrue(texts.getValue("barrier_body").contains("conta"))
        for (app in AccountApp.entries) {
            val where = text(ResultText.barrierWhere(app))
            assertTrue(app.name, where.contains(text(ResultText.appName(app))))
            assertTrue(app.name, where.contains("conectados") || where.contains("vinculados"))
        }
        assertTrue(texts.getValue("barrier_where_whatsapp").contains("Dispositivos conectados"))
    }

    @Test
    fun cleanLinkSaysNothingSuspiciousAndNeverSafe() {
        assertEquals("Nada suspeito nas checagens rápidas.", texts.getValue("link_nothing_suspicious"))
        texts.forEach { (name, value) ->
            assertFalse("$name says 'seguro'", value.contains("seguro", ignoreCase = true))
        }
    }

    @Test
    fun openingAfterAWarningIsLabelledAsSuch() {
        assertEquals("Abrir mesmo assim", text(ResultText.action(Action.OPEN_LINK, hasWarning = true)))
        assertEquals("Abrir mesmo assim", text(ResultText.action(Action.OPEN_OTHER_APP, hasWarning = true)))
        assertEquals("Abrir no navegador", text(ResultText.action(Action.OPEN_LINK, hasWarning = false)))
    }

    @Test
    fun pixScreenSendsThePersonToTheBankAndNeverVouchesForTheReceiver() {
        assertTrue(texts.getValue("pix_check_in_bank").contains("app do banco"))
        assertTrue(texts.getValue("pix_written_by_author").contains("quem gerou o código"))
        assertTrue(texts.getValue("pix_dynamic").contains("%1\$s"))
    }

    @Test
    fun historyLabelForBarrierCoversLoginAndLinking() {
        assertEquals("QR de login ou vinculação bloqueado", text(ResultText.kind(ContentKind.ACCOUNT_LINK)))
    }

    /** One of each kind of refusal, with and without a wait where the kind can carry one. */
    private val refusals = listOf(
        Refusal.NotInvited,
        Refusal.SignInAgain,
        Refusal.RateLimited(retryAfterSeconds = 900),
        Refusal.RateLimited(retryAfterSeconds = null),
        Refusal.HostNotAllowed,
        Refusal.NotAWebLink,
        Refusal.Unavailable(retryAfterSeconds = 30),
        Refusal.Unavailable(),
        Refusal.NoInternet,
        Refusal.Unknown,
    )

    @Test
    fun everyRemoteVerdictAndRefusalHasText() {
        RemoteVerdict.entries.forEach {
            assertTrue(it.name, text(ResultText.verdict(it)).isNotBlank())
            assertTrue(it.name, text(ResultText.historyVerdict(it)).isNotBlank())
        }
        refusals.forEach { assertTrue(it.toString(), text(ResultText.refusal(it)).isNotBlank()) }
    }

    @Test
    fun remoteVerdictsReadAsAgreedAndNeverSafe() {
        assertEquals("Perigoso", text(ResultText.verdict(RemoteVerdict.MALICIOUS)))
        assertEquals("Suspeito", text(ResultText.verdict(RemoteVerdict.SUSPICIOUS)))
        assertEquals("Nada encontrado pelo Mandacaru.", text(ResultText.verdict(RemoteVerdict.SAFE)))
        assertEquals("Não consegui verificar esta página.", text(ResultText.verdict(RemoteVerdict.UNKNOWN)))
        // The general test above already checks every string for "seguro"; this keeps the new ones named.
        RemoteVerdict.entries.forEach {
            assertFalse(it.name, text(ResultText.verdict(it)).contains("seguro", ignoreCase = true))
            assertFalse(it.name, text(ResultText.historyVerdict(it)).contains("seguro", ignoreCase = true))
        }
        refusals.forEach { assertFalse(it.toString(), text(ResultText.refusal(it)).contains("seguro", ignoreCase = true)) }
    }

    @Test
    fun notInvitedSaysTheAccountWasNotInvitedYet() {
        assertTrue(text(ResultText.refusal(Refusal.NotInvited)).contains("ainda não foi convidada"))
    }

    @Test
    fun rateLimitSaysHowLongToWaitWhenTheGateSaid() {
        assertTrue(text(ResultText.refusal(Refusal.RateLimited(retryAfterSeconds = 900))).contains("%1\$d"))
        assertFalse(text(ResultText.refusal(Refusal.RateLimited(retryAfterSeconds = null))).contains("%"))
        assertEquals(15, ResultText.rateLimitMinutes(900))
        assertEquals(2, ResultText.rateLimitMinutes(61))
        assertEquals(1, ResultText.rateLimitMinutes(0))
    }

    @Test
    fun oneTimeLinkWarningNamesTicketsPaymentsAndLogins() {
        val warning = texts.getValue("mandacaru_one_time_warning")
        assertTrue(warning.contains("ingresso"))
        assertTrue(warning.contains("pagamento"))
        assertTrue(warning.contains("login"))
    }

    @Test
    fun deleteAccountConfirmationSaysWhatStaysAndWhatGoes() {
        val body = texts.getValue("account_delete_confirm_body")
        assertTrue(body.contains("deixam de aparecer"))
        assertTrue(body.contains("histórico deste celular continua"))
        assertTrue(body.contains("lista de convites até o dono"))
        assertTrue(body.contains("30 dias"))
    }
}
