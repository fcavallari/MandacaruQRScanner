package com.mandacaru.qrscanner.core.mandacaru

import java.security.MessageDigest

/**
 * The Play Integrity request hash the gate expects: lowercase hex SHA-256 of the UTF-8 bytes of
 * the exact `url` string sent in the body. Built by hand because the app's minimum Android
 * version has no hex formatter.
 */
fun requestHash(url: String): String =
    MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
