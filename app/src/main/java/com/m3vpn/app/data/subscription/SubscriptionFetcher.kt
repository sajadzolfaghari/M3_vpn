package com.m3vpn.app.data.subscription

import com.m3vpn.app.domain.parser.SubscriptionParseResult
import com.m3vpn.app.domain.parser.SubscriptionParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest

/** Does not log or include subscription URLs, credentials or response bodies in errors. */
class SubscriptionFetcher(
    private val openConnection: (URI) -> HttpURLConnection = { it.toURL().openConnection() as HttpURLConnection }
) {
    companion object {
        const val MAX_BYTES = 4 * 1024 * 1024
        private const val TIMEOUT_MS = 15_000
        private const val MAX_REDIRECTS = 5
    }

    suspend fun fetch(url: String): SubscriptionParseResult = withContext(Dispatchers.IO) {
        try {
            var uri = checkedUri(url)
            for (hop in 0..MAX_REDIRECTS) {
                val connection = openConnection(uri)
                try {
                    connection.instanceFollowRedirects = false
                    connection.connectTimeout = TIMEOUT_MS
                    connection.readTimeout = TIMEOUT_MS
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("Accept-Encoding", "identity")
                    val status = connection.responseCode
                    if (status in listOf(301, 302, 303, 307, 308)) {
                        if (hop == MAX_REDIRECTS) throw FetchFailure("too_many_redirects")
                        val location = connection.getHeaderField("Location") ?: throw FetchFailure("invalid_redirect")
                        uri = checkedUri(uri.resolve(location).toString())
                        continue
                    }
                    if (status !in 200..299) throw FetchFailure("http_error")
                    if (connection.contentLengthLong > MAX_BYTES) throw FetchFailure("response_too_large")
                    val output = java.io.ByteArrayOutputStream()
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (output.size() + count > MAX_BYTES) throw FetchFailure("response_too_large")
                            output.write(buffer, 0, count)
                        }
                    }
                    val text = Charsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(java.nio.ByteBuffer.wrap(output.toByteArray())).toString()
                    val parsed = SubscriptionParser.parse(text)
                    if (parsed.servers.isEmpty()) throw FetchFailure("no_valid_servers")
                    return@withContext parsed
                } finally {
                    connection.disconnect()
                }
            }
            throw FetchFailure("too_many_redirects")
        } catch (e: CancellationException) {
            throw e
        } catch (e: FetchFailure) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw FetchFailure("timeout")
        } catch (e: Exception) {
            throw FetchFailure("fetch_failed")
        }
    }

    private fun checkedUri(value: String): URI {
        val uri = URI(value)
        if (!uri.scheme.equals("https", true) || uri.host.isNullOrBlank() ||
            uri.rawUserInfo != null || uri.rawFragment != null ||
            (uri.port != -1 && uri.port !in 1..65535)) throw FetchFailure("invalid_url")
        return uri
    }
}

class FetchFailure(val code: String) : Exception(code)
