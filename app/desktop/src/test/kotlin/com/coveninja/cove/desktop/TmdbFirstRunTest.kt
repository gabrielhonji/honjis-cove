package com.coveninja.cove.desktop

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TmdbFirstRunTest {
    @Test fun `validation distinguishes invalid key and service error`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var status = 200
        server.createContext("/3/configuration") { exchange ->
            exchange.sendResponseHeaders(status, -1)
            exchange.close()
        }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val key = "a".repeat(32)
            assertEquals(TmdbFirstRun.Result.Invalid, TmdbFirstRun.validate("short", base))
            assertEquals(TmdbFirstRun.Result.Valid, TmdbFirstRun.validate(key, base))
            status = 401
            assertEquals(TmdbFirstRun.Result.Invalid, TmdbFirstRun.validate(key, base))
            status = 503
            assertEquals(TmdbFirstRun.Result.Unavailable, TmdbFirstRun.validate(key, base))
        } finally { server.stop(0) }
    }

    @Test fun `saving replaces only tmdb key and keeps other config`() {
        val path = Files.createTempDirectory("cove-tmdb-test").resolve("tmdb.env")
        Files.writeString(path, "OTHER_SETTING=kept\nTMDB_API_KEY=old\n")
        TmdbFirstRun.save(path, "b".repeat(32))
        val lines = Files.readAllLines(path)
        assertTrue("OTHER_SETTING=kept" in lines)
        assertTrue("TMDB_API_KEY=${"b".repeat(32)}" in lines)
        assertFalse("TMDB_API_KEY=old" in lines)
    }

    @Test fun `saving stores the selected setup language without changing other fields`() {
        val path = Files.createTempDirectory("cove-tmdb-language").resolve("tmdb.env")
        Files.writeString(path, "OTHER_SETTING=kept\nHONJI_SETUP_LANGUAGE=en\n")
        TmdbFirstRun.save(path, "c".repeat(32), "pt-BR")
        val lines = Files.readAllLines(path)
        assertTrue("OTHER_SETTING=kept" in lines)
        assertEquals(listOf("HONJI_SETUP_LANGUAGE=pt-BR"), lines.filter { it.startsWith("HONJI_SETUP_LANGUAGE=") })
        assertEquals("pt", TmdbFirstRun.initialLanguage(path))
        assertEquals("en", TmdbFirstRun.initialLanguage(null))
    }
}
