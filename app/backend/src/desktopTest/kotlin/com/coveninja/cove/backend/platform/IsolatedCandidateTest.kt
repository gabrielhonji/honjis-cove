package com.coveninja.cove.backend.platform

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class IsolatedCandidateTest {
    @Test
    fun `packaged data directory takes priority over inherited data environment`() {
        val directory = Files.createTempDirectory("honji-isolated-path")
        val packaged = directory.resolve("candidate-data")
        val inherited = directory.resolve("must-not-create")
        val actual = DesktopConfigPaths.dataDirectory(environment = mapOf("COVE_DATA_DIR" to inherited.toString()), overrideDirectory = packaged.toString())
        assertEquals(packaged.toAbsolutePath().normalize(), actual)
        assertTrue(Files.isDirectory(packaged))
        assertTrue(!Files.exists(inherited))
        assertEquals(directory.resolve("env-data"), DesktopConfigPaths.dataDirectory(environment = mapOf("COVE_DATA_DIR" to directory.resolve("env-data").toString()), overrideDirectory = null))
    }

    @Test
    fun `isolated candidate refuses inherited credentials ancestor files and updater keys`() {
        val directory = Files.createTempDirectory("honji-isolated-config")
        Files.writeString(directory.resolve(".env"), "TMDB_API_KEY=synthetic-file-secret")
        val previous = System.getProperty("cove.isolated")
        try {
            System.setProperty("cove.isolated", "true")
            val inherited = runCatching { DesktopBackendEnvironment.tmdbApiKey(mapOf("TMDB_API_KEY" to "synthetic-env-secret"), directory) }.getOrNull()
            val ancestor = runCatching { DesktopBackendEnvironment.tmdbApiKey(emptyMap(), directory) }.getOrNull()
            assertNotEquals("synthetic-env-secret", inherited)
            assertNotEquals("synthetic-file-secret", ancestor)
            assertEquals("synthetic-file-secret", DesktopBackendEnvironment.tmdbApiKey(mapOf("COVE_ENV_FILE" to directory.resolve(".env").toString()), directory))
            assertTrue(runCatching { DesktopBackendEnvironment.tmdbApiKey(mapOf("COVE_ENV_FILE" to directory.resolve("absent.env").toString()), directory) }.exceptionOrNull()?.message?.contains("INICIAR-HONJI.cmd") == true)
            assertEquals("", DesktopBackendEnvironment.updatePublicKeys(mapOf("COVE_UPDATE_PUBLIC_KEYS" to "synthetic-key")))
            assertEquals("", DesktopBackendEnvironment.pluginPublicKeys(mapOf("COVE_PLUGIN_PUBLIC_KEYS" to "synthetic-key")))
            assertEquals(DesktopBackendEnvironment.BindAddress("127.0.0.1", 16970), DesktopBackendEnvironment.remoteBindAddress(16969, mapOf("COVE_REMOTE_ADDR" to "0.0.0.0:1234")))
        } finally {
            if (previous == null) System.clearProperty("cove.isolated") else System.setProperty("cove.isolated", previous)
        }
    }

    @Test
    fun `candidate port override is bounded and defaults preserve the original behavior`() {
        assertEquals(16969, DesktopBackendEnvironment.localPort("16969"))
        for (bad in listOf(null, "", "invalid", "-1", "65535")) assertEquals(6969, DesktopBackendEnvironment.localPort(bad))
    }
}
