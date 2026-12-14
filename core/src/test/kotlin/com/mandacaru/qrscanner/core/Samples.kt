package com.mandacaru.qrscanner.core

/**
 * WhatsApp linked-device QR, built the way open-source WhatsApp Web clients build it:
 * "https://wa.me/settings/linked_devices#" + ref, noise key, identity key, ADV secret
 * and platform id, joined by commas.
 * Sources: whatsmeow pair.go makeQRData (https://github.com/tulir/whatsmeow/blob/main/pair.go)
 * and Baileys companion-reg-client-utils.ts (https://github.com/WhiskeySockets/Baileys).
 */
object WhatsAppSample {
    const val QR =
        "https://wa.me/settings/linked_devices#2@QWxhZGRpbjpvcGVuIHNlc2FtZQ,ZmFrZU5vaXNlS2V5QmFzZTY0PT0=," +
            "ZmFrZUlkZW50aXR5S2V5PT0=,ZmFrZUFkdlNlY3JldD09,1"
}

/**
 * Static Pix QR from Banco Central do Brasil, "Manual de Padrões para Iniciação do Pix"
 * (https://www.bcb.gov.br/content/estabilidadefinanceira/pix/Regulamento_Pix/II_ManualdePadroesparaIniciacaodoPix.pdf).
 */
object PixSample {
    const val STATIC =
        "00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-4266554400005204000053039865802BR" +
            "5913Fulano de Tal6008BRASILIA62070503***63041D3D"
}
