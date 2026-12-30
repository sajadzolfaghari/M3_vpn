package com.m3vpn.app.data.subscription

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
class SubscriptionFetcherTest {
    private fun connection(uri: URI, status: Int, body: ByteArray, location: String? = null) =
        object : HttpURLConnection(uri.toURL()) {
            override fun connect() {}
            override fun disconnect() {}
            override fun usingProxy() = false
            override fun getResponseCode() = status
            override fun getInputStream() = ByteArrayInputStream(body)
            override fun getHeaderField(name: String?) = if (name == "Location") location else null
            override fun getContentLengthLong() = -1L
        }

    @Test fun downloadsValidSubscription() = runBlocking {
        val fetcher = SubscriptionFetcher { uri -> connection(uri, 200, "vless://user@example.com:443#one".toByteArray()) }
        assertEquals(1, fetcher.fetch("https://example.com/sub").servers.size)
    }

    @Test fun rejectsHttpWithoutOpeningConnection() = runBlocking {
        val fetcher = SubscriptionFetcher { error("must not connect") }
        val error = runCatching { fetcher.fetch("http://example.com/sub") }.exceptionOrNull() as FetchFailure
        assertEquals("invalid_url", error.code)
    }

    @Test fun rejectsDowngradeRedirect() = runBlocking {
        val fetcher = SubscriptionFetcher { uri -> connection(uri, 302, byteArrayOf(), "http://example.com/sub") }
        val error = runCatching { fetcher.fetch("https://example.com/sub") }.exceptionOrNull() as FetchFailure
        assertEquals("invalid_url", error.code)
    }

    @Test fun rejectsOversizeBodyWithoutContentLength() = runBlocking {
        val fetcher = SubscriptionFetcher { uri -> connection(uri, 200, ByteArray(SubscriptionFetcher.MAX_BYTES + 1)) }
        val error = runCatching { fetcher.fetch("https://example.com/sub") }.exceptionOrNull() as FetchFailure
        assertEquals("response_too_large", error.code)
    }

    @Test fun rejectsEmptyOrHttpError() = runBlocking {
        val empty = SubscriptionFetcher { uri -> connection(uri, 200, byteArrayOf()) }
        assertEquals("no_valid_servers", (runCatching { empty.fetch("https://example.com") }.exceptionOrNull() as FetchFailure).code)
        val failed = SubscriptionFetcher { uri -> connection(uri, 403, byteArrayOf()) }
        assertEquals("http_error", (runCatching { failed.fetch("https://example.com") }.exceptionOrNull() as FetchFailure).code)
    }
}
