package com.pabi277.pagepulse.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlValidatorTest {

    @Test
    fun `bare domain gets https and lowercased host`() {
        assertEquals("https://example.com", UrlValidator.normalize("Example.COM"))
    }

    @Test
    fun `existing https url passes through`() {
        assertEquals(
            "https://news.ycombinator.com/item?id=1",
            UrlValidator.normalize("  https://news.ycombinator.com/item?id=1  "),
        )
    }

    @Test
    fun `http is accepted`() {
        assertEquals("http://example.com", UrlValidator.normalize("http://example.com"))
    }

    @Test
    fun `path is preserved`() {
        assertEquals(
            "https://example.com/Pricing#plans",
            UrlValidator.normalize("example.com/Pricing#plans"),
        )
    }

    @Test
    fun `localhost is a valid host`() {
        assertTrue(UrlValidator.isValid("http://localhost:8080"))
    }

    @Test
    fun `empty is invalid`() {
        assertFalse(UrlValidator.isValid(""))
        assertFalse(UrlValidator.isValid("   "))
        assertNull(UrlValidator.normalize(""))
    }

    @Test
    fun `whitespace inside is invalid`() {
        assertNull(UrlValidator.normalize("exa mple.com"))
    }

    @Test
    fun `host without dot is invalid`() {
        assertNull(UrlValidator.normalize("intranet"))
    }

    @Test
    fun `unsupported scheme is invalid`() {
        assertNull(UrlValidator.normalize("ftp://example.com"))
        assertNull(UrlValidator.normalize("javascript:alert(1)"))
    }

    @Test
    fun `garbage is invalid`() {
        assertNull(UrlValidator.normalize("not a url"))
        assertNull(UrlValidator.normalize("https://"))
        assertNull(UrlValidator.normalize("://x.com"))
    }

    @Test
    fun `hostOf extracts host`() {
        assertEquals("example.com", UrlValidator.hostOf("https://Example.com/a/b"))
        assertEquals("weird input", UrlValidator.hostOf("weird input"))
    }
}
