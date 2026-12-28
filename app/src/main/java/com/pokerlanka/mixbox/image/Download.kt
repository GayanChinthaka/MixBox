package com.pokerlanka.mixbox.image

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Downloads an https address. Null when the server does not answer with a file of at most [max] bytes. */
fun download(address: String, max: Int): ByteArray? {
    val http = URL(address).openConnection() as HttpsURLConnection
    http.connectTimeout = 10_000
    http.readTimeout = 15_000
    return try {
        if (http.responseCode == 200) http.inputStream.use { it.readUpTo(max) } else null
    } finally {
        http.disconnect()
    }
}

fun InputStream.readUpTo(max: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val n = read(buffer)
        if (n < 0) return out.toByteArray()
        if (out.size() + n > max) return null
        out.write(buffer, 0, n)
    }
}
