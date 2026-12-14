package com.mandacaru.qrscanner

import com.mandacaru.qrscanner.core.AccountApp
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.Coin
import com.mandacaru.qrscanner.core.ContentKind
import com.mandacaru.qrscanner.core.LinkFinding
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
    fun historyLabelForBarrierCoversLoginAndLinking() {
        assertEquals("QR de login ou vinculação bloqueado", text(ResultText.kind(ContentKind.ACCOUNT_LINK)))
    }
}
