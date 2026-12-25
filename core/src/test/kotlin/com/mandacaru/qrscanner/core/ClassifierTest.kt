package com.mandacaru.qrscanner.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class ClassifierTest {

    private fun barrierApp(raw: String): AccountApp? =
        (Classifier.classify(raw) as? QrContent.AccountLink)?.app

    // --- Login and device-link codes: these must never reach any other type. ---

    // Telegram QR login, https://core.telegram.org/api/qr-login
    @Test
    fun telegramLoginIsBlocked() {
        assertEquals(AccountApp.TELEGRAM, barrierApp("tg://login?token=AQJjYWJj"))
    }

    @Test
    fun telegramLoginIgnoresCase() {
        assertEquals(AccountApp.TELEGRAM, barrierApp("TG://LOGIN?token=abc"))
    }

    @Test
    fun telegramLoginWithoutSlashesIsBlocked() {
        assertEquals(AccountApp.TELEGRAM, barrierApp("tg:login?token=abc"))
    }

    @Test
    fun telegramLoginWrappedInAndroidIntentIsBlocked() {
        assertEquals(AccountApp.TELEGRAM, barrierApp("intent://login?token=abc#Intent;scheme=tg;end"))
    }

    // Signal device linking. Example from Signal-Desktop ts/util/signalRoutes.std.ts;
    // Signal-Android's manifest also still registers the older tsdevice: scheme for linking.
    @Test
    fun signalLinkDeviceIsBlocked() {
        assertEquals(
            AccountApp.SIGNAL,
            barrierApp("sgnl://linkdevice?uuid=gCkj0T2xiSUaPRhMYiF24w&pub_key=7RshtQrb3UTMowITe79uW9dgw_CLTGWenj0OT80i0HpH"),
        )
        assertEquals(AccountApp.SIGNAL, barrierApp("tsdevice:/?uuid=x&pub_key=y"))
    }

    @Test
    fun whatsAppLinkIsBlocked() {
        assertEquals(AccountApp.WHATSAPP, barrierApp(WhatsAppSample.QR))
        assertEquals(AccountApp.WHATSAPP, barrierApp(WhatsAppSample.QR.replace("https://wa.me", "HTTPS://WWW.WA.ME")))
    }

    @Test
    fun ordinaryWhatsAppChatLinkIsLink() {
        assertIs<QrContent.Link>(Classifier.classify("https://wa.me/5511999999999"))
    }

    @Test
    fun emailListIsNotWhatsApp() {
        assertNotEquals(AccountApp.WHATSAPP, barrierApp("fulano@email.com, beltrano@email.com"))
        assertIs<QrContent.PlainText>(Classifier.classify("fulano@email.com, beltrano@email.com"))
    }

    // Discord remote auth, https://docs.discord.food/remote-authentication/desktop
    @Test
    fun discordRemoteAuthIsBlocked() {
        assertEquals(AccountApp.DISCORD, barrierApp("https://discord.com/ra/abc"))
    }

    @Test
    fun everyDiscordHostIsBlocked() {
        for (host in listOf("ptb.discord.com", "canary.discord.com", "discordapp.com", "www.discord.com")) {
            assertEquals(AccountApp.DISCORD, barrierApp("http://$host/ra/abc"), host)
        }
    }

    // --- Rewrites built to slip past the barrier. Android's Intent.parseUri reads the
    // "#Intent;" part from the last '#', percent-decodes values, lets a later scheme= win,
    // and without scheme= uses the text after "intent:" as the address. ---

    @Test
    fun intentWrapperRewritesAreBlocked() {
        val wrapped = listOf(
            "intent:tg://login?token=abc#Intent;end",
            "intent://login?token=abc#Intent;scheme=t%67;end",
            "intent://login?token=abc#Intent;scheme=http;scheme=tg;end",
            "intent://login?token=abc#Intent;scheme=http;end#Intent;scheme=tg;end",
            "intent:tg://login?token=abc",
        )
        for (raw in wrapped) assertEquals(AccountApp.TELEGRAM, barrierApp(raw), raw)
        assertEquals(AccountApp.SIGNAL, barrierApp("intent://linkdevice?uuid=x#Intent;scheme=sgnl;end"))
        assertEquals(
            AccountApp.WHATSAPP,
            barrierApp("intent://wa.me/settings/linked_devices#Intent;scheme=https;end"),
        )
    }

    @Test
    fun webRewritesAreBlocked() {
        val whatsApp = listOf(
            "https://wa.me/settings/./linked_devices#ref,noise",
            "https://wa.me/x/../settings/linked_devices#ref,noise",
            "https://wa.me//settings/linked%5Fdevices#ref,noise",
            "https://wa.me\\settings\\linked_devices#ref,noise",
            "https://wa.me/settings/linked_devices/#ref,noise",
            "https://wa.me/settings/linked_\ndevices#ref,noise",
        )
        for (raw in whatsApp) assertEquals(AccountApp.WHATSAPP, barrierApp(raw), raw)
        val discord = listOf("https://discord.com/./ra/abc", "https://discord.com/%72a/abc", "https://discord.com/%2e/ra/abc")
        for (raw in discord) assertEquals(AccountApp.DISCORD, barrierApp(raw), raw)
    }

    // Browsers skip any number of slashes after http(s): and drop tabs and line breaks anywhere.
    @Test
    fun webAddressesWithoutTheStandardStartAreBlocked() {
        val starts = listOf(
            "https:/", "https:", """https:\\""", "https:///", "ht\ttps://", "HT\r\nTPS:",
        )
        for (start in starts) {
            assertEquals(AccountApp.DISCORD, barrierApp("${start}discord.com/ra/abc"), start)
            assertEquals(AccountApp.WHATSAPP, barrierApp("${start}wa.me/settings/linked_devices#2@a,b,c,d,1"), start)
        }
        assertEquals(AccountApp.DISCORD, barrierApp("""https:\\discord.com\ra\abc"""))
        assertEquals(AccountApp.DISCORD, barrierApp("intent:/discord.com/ra/abc#Intent;scheme=https;end"))
    }

    // Telegram-Android's LaunchActivity takes any address that starts with tg:login or tg://login
    // and reads the token from its query, whatever comes in between.
    @Test
    fun telegramLoginWithMoreAfterTheNameIsBlocked() {
        val telegram = listOf(
            "tg://loginx?token=abc", "tg:loginx?token=abc", "tg://login.x?token=abc", "tg://login@x?token=abc",
            "tg://login:1?token=abc", "tg://login%20?token=abc", "TG://LOGINX?token=abc",
            "intent://loginx?token=abc#Intent;scheme=tg;end",
        )
        for (raw in telegram) assertEquals(AccountApp.TELEGRAM, barrierApp(raw), raw)
    }

    // Signal-Android's manifest registers sgnl://linkdevice, and Android's Uri.getHost, which intent
    // filters match on, drops user info and port, decodes escapes and ends the host at a backslash too.
    @Test
    fun signalLinkWithARewrittenHostIsBlocked() {
        val signal = listOf(
            "sgnl://linkdevic%65?uuid=x&pub_key=y",
            "sgnl://%6Cinkdevice?uuid=x&pub_key=y",
            "sgnl://a@linkdevice?uuid=x&pub_key=y",
            "sgnl://a@b@linkdevice?uuid=x&pub_key=y",
            "sgnl://linkdevice:1?uuid=x&pub_key=y",
            "sgnl://a:b@LINKDEVIC%45:1/?uuid=x&pub_key=y",
            """sgnl://linkdevice\?uuid=x&pub_key=y""",
            "intent://a@linkdevic%65:1?uuid=x#Intent;scheme=sgnl;end",
            // Dotless and dotted i: Android compares hosts ignoring case, and both equal "i" there.
            "sgnl://l\u0131nkdevice?uuid=x&pub_key=y",
            "sgnl://l%C4%B1nkdevice?uuid=x&pub_key=y",
            "sgnl://l\u0130nkdevice?uuid=x&pub_key=y",
            "intent://l%C4%B0nkdevice?uuid=x#Intent;scheme=sgnl;end",
        )
        for (raw in signal) assertEquals(AccountApp.SIGNAL, barrierApp(raw), raw)
    }

    @Test
    fun addressHiddenInTheIntentSchemeIsBlocked() {
        assertEquals(AccountApp.TELEGRAM, barrierApp("intent:x#Intent;scheme=tg%3A%2F%2Flogin%3Ftoken%3Dabc%26x%3D;end"))
        assertEquals(AccountApp.SIGNAL, barrierApp("intent:x#Intent;scheme=sgnl%3A%2F%2Flinkdevice%3Fuuid%3D;end"))
    }

    @Test
    fun accountLinkNamesOutsideTheHostAreNotBlocked() {
        for (raw in listOf("sgnl://linkdevice@signal.group/x", "sgnl://signal.group/linkdevice", "tg://resolve?domain=a@login")) {
            assertIs<QrContent.OtherApp>(Classifier.classify(raw), raw)
        }
    }

    @Test
    fun bareWebAddressWithAPortIsReadAsHttps() {
        assertEquals(AccountApp.DISCORD, barrierApp("discord.com:443/ra/abc"))
        assertEquals(AccountApp.WHATSAPP, barrierApp("wa.me:443/settings/linked_devices#2@a,b,c,d,1"))
        for (raw in listOf("www.exemplo.test:8443", "exemplo.test:443/x", "bit.ly:443/abc")) {
            assertEquals(QrContent.Link("https://$raw"), Classifier.classify(raw), raw)
        }
        for (raw in listOf("com.exemplo.app:/oauth", "com.exemplo.app://443/x", "com.exemplo.app:abc/x", "exemplo.test:443")) {
            assertIs<QrContent.OtherApp>(Classifier.classify(raw), raw)
        }
    }

    @Test
    fun spaceAfterTheColonIsPlainText() {
        assertIs<QrContent.PlainText>(Classifier.classify("http: muito lento"))
    }

    @Test
    fun bareWebAddressIsReadAsHttps() {
        assertEquals(AccountApp.DISCORD, barrierApp("discord.com/ra/abc"))
        assertEquals(AccountApp.WHATSAPP, barrierApp("wa.me/settings/linked_devices#2@a,b,c,d,1"))
        for (raw in listOf("www.c0rreios-rastreio.test/pacote", "bit.ly/abc", "WWW.exemplo.test", "café.test/x")) {
            assertEquals(QrContent.Link("https://$raw"), Classifier.classify(raw), raw)
        }
    }

    @Test
    fun textThatOnlyResemblesAnAddressStaysPlainText() {
        val texts = listOf(
            "arquivo.txt", "10.50", "fulano@email.com", "Senha: 1234", "site.com.br", "docs/arquivo.pdf",
            "www.exemplo.test e mais", "10.50/2",
        )
        for (raw in texts) assertEquals(QrContent.PlainText(raw), Classifier.classify(raw), raw)
    }

    @Test
    fun lookalikeAccountLinksAreNotBlocked() {
        assertIs<QrContent.OtherApp>(Classifier.classify("tg://resolve?domain=canal"))
        assertIs<QrContent.Link>(Classifier.classify("https://discord.com/ra"))
        assertIs<QrContent.Link>(Classifier.classify("https://discord.com@exemplo.com/ra/abc"))
        assertIs<QrContent.OtherApp>(Classifier.classify("intent://x#Intent;scheme=intent;end"))
    }

    // --- Known types ---

    @Test
    fun httpsIsLink() {
        assertEquals(QrContent.Link("https://exemplo.com"), Classifier.classify("https://exemplo.com"))
    }

    @Test
    fun linkWithSpaceIsStillLink() {
        assertIs<QrContent.Link>(Classifier.classify("https://exa mple.com/"))
    }

    @Test
    fun ordinaryDiscordLinkIsLink() {
        assertIs<QrContent.Link>(Classifier.classify("https://discord.com/invite/abc"))
    }

    @Test
    fun wifi() {
        val wifi = assertIs<QrContent.Wifi>(Classifier.classify("WIFI:T:WPA;S:Casa;P:senha;;"))
        assertEquals("Casa", wifi.ssid)
        assertEquals("senha", wifi.password)
        assertEquals("WPA", wifi.security)
    }

    @Test
    fun wifiWithEscapedSemicolon() {
        val wifi = assertIs<QrContent.Wifi>(Classifier.classify("WIFI:S:Casa\\;2;T:WPA;P:a\\;b;;"))
        assertEquals("Casa;2", wifi.ssid)
        assertEquals("a;b", wifi.password)
    }

    @Test
    fun phone() {
        assertEquals(QrContent.Phone("+5511999999999"), Classifier.classify("tel:+5511999999999"))
    }

    @Test
    fun sms() {
        assertEquals(QrContent.Sms("+5511999999999", "oi"), Classifier.classify("smsto:+5511999999999:oi"))
        assertEquals(QrContent.Sms("+5511999999999", "oi"), Classifier.classify("sms:+5511999999999?body=oi"))
    }

    // An sms: address is a URI, so its text comes percent-encoded; smsto: text is written as is.
    @Test
    fun smsBodyIsDecodedOnlyInAnSmsAddress() {
        assertEquals(
            QrContent.Sms("+5511999999999", "olá mundo & cia + 100%"),
            Classifier.classify("sms:+5511999999999?body=ol%C3%A1%20mundo%20%26%20cia%20+%20100%"),
        )
        assertEquals(QrContent.Sms("+5511999999999", "100%25"), Classifier.classify("smsto:+5511999999999:100%25"))
    }

    @Test
    fun textInPlaceOfANumberIsNotAPhoneOrAnSms() {
        assertIs<QrContent.OtherApp>(Classifier.classify("tel:Seu-celular-tem-virus-ligue-0800"))
        assertIs<QrContent.PlainText>(Classifier.classify("tel:Seu celular tem vírus"))
        assertIs<QrContent.OtherApp>(Classifier.classify("smsto:Banco:oi"))
        assertIs<QrContent.OtherApp>(Classifier.classify("sms:Banco?body=oi"))
        assertEquals(QrContent.Phone("0800 123 4567"), Classifier.classify("tel:0800 123 4567"))
        assertEquals(QrContent.Phone("(11) 99999-9999"), Classifier.classify("tel:(11) 99999-9999"))
    }

    @Test
    fun crypto() {
        val crypto = assertIs<QrContent.Crypto>(
            Classifier.classify("bitcoin:bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq?amount=0.01"),
        )
        assertEquals(Coin.BITCOIN, crypto.coin)
        assertEquals("bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq", crypto.address)
    }

    @Test
    fun contact() {
        val vcard = "BEGIN:VCARD\nVERSION:3.0\nFN:Maria Silva\nTEL:+5511988887777\nEND:VCARD"
        assertEquals(QrContent.Contact("Maria Silva", "+5511988887777", null), Classifier.classify(vcard))
        assertEquals(
            QrContent.Contact("Silva,Maria", "+5511988887777", "m@ex.com"),
            Classifier.classify("MECARD:N:Silva,Maria;TEL:+5511988887777;EMAIL:m@ex.com;;"),
        )
    }

    private fun vCard(vararg lines: String) =
        Classifier.classify("BEGIN:VCARD\nVERSION:3.0\n${lines.joinToString("\n")}\nEND:VCARD")

    @Test
    fun vCardPropertiesInAGroupAreRead() {
        assertEquals(
            QrContent.Contact("Maria Silva", "+5511988887777", "m@ex.com"),
            vCard("item1.FN:Maria Silva", "item2.TEL;TYPE=CELL:+5511988887777", "item3.EMAIL:m@ex.com"),
        )
    }

    @Test
    fun vCardNameWithoutFullNameIsPutInReadingOrder() {
        fun name(value: String) = assertIs<QrContent.Contact>(vCard("N:$value", "TEL:1")).name
        assertEquals("Maria Silva", name("Silva;Maria;;;"))
        assertEquals("Dra. Maria Clara Souza Silva Neta", name("Silva;Maria;Clara,Souza;Dra.;Neta"))
        assertEquals("Maria Silva; Filhos", name("Silva\\; Filhos;Maria"))
        assertEquals("Maria Silva", name("Maria Silva"))
        assertNull(name(";;;;"))
    }

    @Test
    fun vCardFullNameWinsAndIsUnescaped() {
        assertEquals(
            QrContent.Contact("Silva, Maria", null, null),
            vCard("N:Silva;Maria;;;", "FN:Silva\\, Maria"),
        )
    }

    @Test
    fun pix() {
        assertIs<QrContent.Pix>(Classifier.classify(PixSample.STATIC))
        assertIs<QrContent.Pix>(Classifier.classify(PixSample.STATIC.replace("br.gov.bcb.pix", "BR.GOV.BCB.PIX")))
    }

    @Test
    fun labelWithColonIsPlainText() {
        assertIs<QrContent.PlainText>(Classifier.classify("Senha: 1234"))
        assertIs<QrContent.PlainText>(Classifier.classify("Obs: sala 3"))
    }

    @Test
    fun unknownSchemesOpenAnotherApp() {
        assertIs<QrContent.OtherApp>(Classifier.classify("intent://abrir#Intent;scheme=x;end"))
        assertEquals(QrContent.OtherApp("meuapp", "meuapp://qualquer"), Classifier.classify("meuapp://qualquer"))
    }

    @Test
    fun plainText() {
        assertEquals(QrContent.PlainText("apenas um texto"), Classifier.classify("  apenas um texto \n"))
        assertEquals(QrContent.PlainText(""), Classifier.classify(""))
    }
}
