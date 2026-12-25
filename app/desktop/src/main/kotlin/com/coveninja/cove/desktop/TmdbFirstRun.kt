package com.coveninja.cove.desktop

import java.awt.Desktop
import java.awt.GridLayout
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Duration
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JPasswordField
import javax.swing.SwingUtilities

internal object TmdbFirstRun {
    internal enum class Result { Valid, Invalid, Unavailable }

    internal fun initialLanguage(path: Path?): String {
        if (path == null || !Files.isRegularFile(path)) return "en"
        val selected = runCatching { Files.readAllLines(path).firstOrNull { it.startsWith("HONJI_SETUP_LANGUAGE=") }?.substringAfter('=') }.getOrNull()
        return if (selected == "pt-BR") "pt" else "en"
    }

    internal fun validate(key: String, base: String = "https://api.themoviedb.org"): Result {
        if (!key.matches(Regex("[a-fA-F0-9]{32}"))) return Result.Invalid
        return try {
            val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()
            val request = HttpRequest.newBuilder(URI.create("$base/3/configuration?api_key=$key"))
                .timeout(Duration.ofSeconds(12)).GET().build()
            when (client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode()) {
                200 -> Result.Valid
                401, 403 -> Result.Invalid
                else -> Result.Unavailable
            }
        } catch (_: Exception) { Result.Unavailable }
    }

    internal fun save(path: Path, key: String, language: String? = null) {
        require(key.matches(Regex("[a-fA-F0-9]{32}")))
        require(language == null || language in setOf("en", "pt-BR"))
        Files.createDirectories(path.toAbsolutePath().parent)
        val lines = if (Files.exists(path)) Files.readAllLines(path) else emptyList()
        val preserved = lines.filterNot { Regex("^\\s*(?:export\\s+)?TMDB_API_KEY\\s*=").containsMatchIn(it) || language != null && Regex("^\\s*(?:export\\s+)?HONJI_SETUP_LANGUAGE\\s*=").containsMatchIn(it) }
        val tmp = Files.createTempFile(path.toAbsolutePath().parent, "tmdb-", ".tmp")
        try {
            val updated = preserved + "TMDB_API_KEY=$key" + (language?.let { listOf("HONJI_SETUP_LANGUAGE=$it") } ?: emptyList())
            Files.writeString(tmp, updated.joinToString("\n", postfix = "\n"))
            try { Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
            catch (_: java.nio.file.AtomicMoveNotSupportedException) { Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING) }
        } finally { Files.deleteIfExists(tmp) }
    }

    fun ensureConfigured(): Boolean {
        val current = runCatching { com.coveninja.cove.backend.platform.DesktopBackendEnvironment.tmdbApiKey() }.getOrNull()
        if (current?.matches(Regex("[a-fA-F0-9]{32}")) == true) return true
        val path = System.getProperty("cove.env.file")?.let(Path::of) ?: return false
        var success = false
        SwingUtilities.invokeAndWait {
            val field = JPasswordField(36)
            val panel = JPanel(GridLayout(0, 1, 0, 8))
            val language = JComboBox(arrayOf("English", "Português (Brasil)"))
            val hint = JLabel()
            val privacy = JLabel()
            val site = JButton()
            fun portuguese() = language.selectedIndex == 1
            fun updateText() {
                hint.text = if (portuguese()) "Para carregar filmes e séries, informe sua chave API v3 do TMDB." else "To load movies and series, enter your TMDB API v3 key."
                privacy.text = if (portuguese()) "Ela tem 32 caracteres. A chave fica somente neste computador." else "It has 32 characters. Your key stays on this computer."
                site.text = if (portuguese()) "Abrir o site do TMDB para criar sua chave" else "Open TMDB to request your key"
            }
            language.addActionListener { updateText() }
            updateText()
            panel.add(JLabel("Setup language / Idioma da configuração"))
            panel.add(language)
            panel.add(hint)
            panel.add(privacy)
            site.addActionListener { runCatching { Desktop.getDesktop().browse(URI.create("https://www.themoviedb.org/settings/api")) } }
            panel.add(site)
            panel.add(field)
            while (true) {
                val choice = JOptionPane.showConfirmDialog(null, panel, if (portuguese()) "Configurar HONJI Cove" else "Set up HONJI Cove", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)
                if (choice != JOptionPane.OK_OPTION) break
                val key = String(field.password).trim()
                when (validate(key)) {
                    Result.Valid -> {
                        try { save(path, key, if (portuguese()) "pt-BR" else "en"); success = true; break }
                        catch (_: Exception) { JOptionPane.showMessageDialog(null, if (portuguese()) "Não foi possível salvar a chave. Confira as permissões da pasta e tente novamente." else "Could not save the key. Check folder permissions and try again.", "HONJI Cove", JOptionPane.ERROR_MESSAGE) }
                    }
                    Result.Invalid -> JOptionPane.showMessageDialog(null, if (portuguese()) "Chave inválida. Confira a chave API v3 do TMDB e tente novamente." else "Invalid key. Check your TMDB API v3 key and try again.", "HONJI Cove", JOptionPane.ERROR_MESSAGE)
                    Result.Unavailable -> JOptionPane.showMessageDialog(null, if (portuguese()) "Não foi possível verificar a chave. Confira sua conexão e tente novamente." else "Could not verify the key. Check your connection and try again.", "HONJI Cove", JOptionPane.ERROR_MESSAGE)
                }
            }
            field.text = ""
        }
        return success
    }
}
