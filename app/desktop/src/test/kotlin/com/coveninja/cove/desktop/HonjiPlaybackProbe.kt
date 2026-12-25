package com.coveninja.cove.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.coveninja.cove.backend.LocalStoreGraph
import com.coveninja.cove.desktop.player.MpvVideoPlayerHost
import com.coveninja.cove.shared.data.*
import com.coveninja.cove.shared.fixture.FixtureAppGraph
import com.coveninja.cove.shared.model.*
import com.coveninja.cove.ui.CoveTheme
import com.coveninja.cove.ui.components.player.PlayerLayer
import com.coveninja.cove.ui.model.MediaEpisode
import com.coveninja.cove.ui.model.MediaSeason
import com.coveninja.cove.ui.model.toUiMedia
import com.coveninja.cove.ui.state.*
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import kotlin.math.roundToInt

/** Development-only real player with synthetic local media and isolated local stores. */
object HonjiPlaybackProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        val data = Path.of(requireNotNull(System.getenv("COVE_DATA_DIR"))).resolve("playback-probe")
        val mediaDirectory = Path.of(requireNotNull(System.getenv("HONJI_PROBE_MEDIA")))
        val profile = System.getenv("HONJI_PROBE_PROFILE") ?: "A"
        val sources = listOf("a", "b").map { key ->
            val file = mediaDirectory.resolve("synthetic-$key.mkv")
            require(Files.isRegularFile(file)) { "Missing synthetic fixture $file" }
            StreamSource(name = "Synthetic ${key.uppercase()}", title = "Same edition · 640x360 H264", url = file.toUri().toString(), addonName = "Local validation", sizeBytes = Files.size(file))
        }
        System.setProperty("compose.interop.blending", "true")
        val stores = LocalStoreGraph.open(data)
        runBlocking {
            val profiles = (stores.profiles.profiles.value as ProfilesState.Ready).profiles
            val target = if (profile == "A") profiles.first() else profiles.firstOrNull { it.name == "Synthetic B" } ?: stores.profiles.create("Synthetic B")
            stores.profiles.activate(target.id)
            stores.settings.update(stores.settings.current().copy(
                openOnMute = true, autoSelectStream = true, autoPlay = false, onboardingDone = true,
                manageYtDlp = false, probeStreams = false, prefetchStreams = false,
                prefetchNextEpisode = false, autoSkipIntro = false, autoSkipRecap = false,
                autoSkipCredits = false, subtitlesEnabled = true, defaultSubtitleLang = "pt-br",
                defaultAudioLang = "pt-br", subtitleLanguages = listOf("pt-br", "pt", "en"),
                audioLanguages = listOf("pt-br", "pt", "en"),
            ))
        }
        val fixture = FixtureAppGraph()
        if (System.getenv("HONJI_POST_UI_PROBE") == "1") runBlocking {
            if ((stores.profiles.profiles.value as ProfilesState.Ready).profiles.size < 2) stores.profiles.create("Synthetic B")
            val ready = fixture.content.home.value as? com.coveninja.cove.shared.data.HomeState.Ready
            ready?.items?.take(4)?.forEachIndexed { index, item ->
                val type=item.mediaType ?: MediaType.Movie
                stores.library.add(item.id,type,item.displayTitle,item.posterPath.orEmpty(),0.0)
                stores.library.setRating(item.id,type,listOf(4.5,3.0,2.5,0.0)[index])
                stores.library.setStatus(item.id,type,listOf(com.coveninja.cove.shared.model.LibraryStatus.Finished,com.coveninja.cove.shared.model.LibraryStatus.Watching,com.coveninja.cove.shared.model.LibraryStatus.WatchLater,com.coveninja.cove.shared.model.LibraryStatus.Dropped)[index])
            }
            val profileId=(stores.profiles.profiles.value as ProfilesState.Ready).activeProfileId
            val review=com.coveninja.cove.shared.data.ImportReviewBatch(imported=4,records=listOf(com.coveninja.cove.shared.data.ImportReviewRecord("fixture-one","Synthetic ambiguous movie","2020","finished",4.0,"homonyms_same_year",listOf(com.coveninja.cove.shared.data.ImportCandidate(123,"Synthetic movie","2020",poster=ready?.items?.firstOrNull()?.posterPath.orEmpty()))),com.coveninja.cove.shared.data.ImportReviewRecord("fixture-two","Synthetic unresolved","2021","watch_later",reason="identity")))
            java.sql.DriverManager.getConnection("jdbc:sqlite:${data.resolve("cove.db")}").use { db -> db.prepareStatement("INSERT OR REPLACE INTO legacy_payloads(profile_id,kind,json,updated_at)VALUES(?,'honji_import_review_v1',?,'')").use { st ->st.setString(1,profileId);st.setString(2,kotlinx.serialization.json.Json.encodeToString(review));st.executeUpdate() } }
        }
        val playback = object : PlaybackRepository by fixture.playback {
            override suspend fun streams(tmdbId: Int, type: MediaType, season: Int?, episode: Int?, refresh: Boolean) = sources
            override fun playUrl(source: StreamSource, season: Int?, episode: Int?) = requireNotNull(source.url)
            override suspend fun timestamps(tmdbId: Int, season: Int?, episode: Int?) = MediaTimestamps.None
            override suspend fun subtitles(tmdbId: Int, type: MediaType, season: Int?, episode: Int?) = emptyList<SubtitleSource>()
            override suspend fun aliveUrls(urls: List<String>) = urls.toSet()
        }
        val graph = AppGraph(content = fixture.content, library = stores.library, settings = stores.settings,
            playback = playback, addons = fixture.addons, profiles = stores.profiles,
            trackMemory = stores.trackMemory, sourceMemory = stores.sourceMemory, fixtures = true)
        val host = MpvVideoPlayerHost(softwareDecoding = true)
        val media = Media(id = 999001, name = "Synthetic station", mediaType = MediaType.Tv, originalLanguage = "pt").toUiMedia()
            .copy(seasons = listOf(MediaSeason(1, "Synthetic season", episodeCount = 2,
                episodes = listOf(MediaEpisode("synthetic-1", 1, "Episode one"), MediaEpisode("synthetic-2", 2, "Episode two")))))
        var fullscreenFailure: Exception? = null
        try {
            application(exitProcessOnExit = false) {
                val scope = rememberCoroutineScope()
                val session = remember { PlaybackSession(graph, scope, host) }
                val status by host.status.collectAsState()
                var probeState by remember { mutableStateOf("Loading synthetic media") }
                val workArea=remember {if(System.getenv("HONJI_MONITOR_PROBE")=="1")startupWorkArea() else null}
                val windowState = rememberWindowState(width = 1120.dp, height = 760.dp,
                    placement=if(workArea!=null)androidx.compose.ui.window.WindowPlacement.Maximized else androidx.compose.ui.window.WindowPlacement.Floating,
                    position=workArea?.let {androidx.compose.ui.window.WindowPosition.Absolute(it.x.dp,it.y.dp)} ?: androidx.compose.ui.window.WindowPosition.PlatformDefault)
                val fullscreen = remember { WindowFullscreenController(windowState) }
                Window(onCloseRequest = { session.close(); exitApplication() }, title = "HONJI synthetic player — $profile",
                    state = windowState) {
                    DisposableEffect(window) {
                        fullscreen.attachWindow(window)
                        val shortcut = GlobalFullscreenShortcut(window, fullscreen)
                        val monitorMemory=if(workArea!=null)WindowMonitorMemory(window) else null
                        onDispose { monitorMemory?.close();shortcut.close(); fullscreen.detachWindow() }
                    }
                    if (System.getenv("HONJI_F11_APP_PROBE") == "1") {
                        CompositionLocalProvider(LocalPlayerControlsHideDelayMillis provides 30_000L) { CoveTheme {
                            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                        if (event.type == androidx.compose.ui.input.pointer.PointerEventType.Press) {
                                            println("HONJI_POINTER local=${event.changes.firstOrNull()?.position} viewport=$size")
                                        }
                                    }
                                }
                            }) { com.coveninja.cove.ui.CoveApp(graph, host, fullscreen) }
                        } }
                        LaunchedEffect(Unit) {
                            delay(System.getenv("HONJI_UI_PROBE_DURATION_MS")?.toLongOrNull() ?: 240_000)
                            exitApplication()
                        }
                        LaunchedEffect(Unit) {
                            fullscreen.isFullscreen.collect { active ->
                                delay(700)
                                println("HONJI_GLOBAL_F11 active=$active bounds=${window.bounds} profile=${stores.profiles.profiles.value} position=${host.status.value.positionSeconds}")
                            }
                        }
                    } else {
                    CompositionLocalProvider(LocalAppGraph provides graph, LocalVideoPlayerHost provides host, LocalFullscreenController provides fullscreen) {
                        CoveTheme {
                            Column(Modifier.fillMaxSize()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    TextButton(onClick = { host.setPaused(true); host.seek(15.0) }) { Text("Intro 15 s") }
                                    TextButton(onClick = { host.setPaused(true); host.seek(40.0) }) { Text("Seek 40 s") }
                                    TextButton(onClick = session::reopenSources) { Text("Sources") }
                                    TextButton(onClick = { host.setPaused(!status.paused) }) { Text("Play/pause") }
                                    TextButton(onClick = { host.setPaused(true); host.seek(111.0) }) { Text("Credits 111 s") }
                                    Text("${status.positionSeconds.roundToInt()} s · delay ${status.subtitleDelaySeconds} s")
                                }
                                Text("SYNTHETIC ONLY · profile $profile · $probeState", modifier = Modifier.padding(6.dp))
                                Box(Modifier.weight(1f).fillMaxWidth()) { PlayerLayer(session) }
                            }
                            LaunchedEffect(Unit) {
                                session.open(media, season = 1, episode = 1)
                                try {
                                    withTimeout(30_000) { host.status.first { it.durationSeconds > 119 && it.audioTracks.size >= 2 && it.subtitleTracks.size >= 5 } }
                                    host.setPaused(true)
                                    host.seek(15.0)
                                    probeState = "Ready: native video, 2 audio tracks, 5 subtitle tracks"
                                    println("HONJI_PROBE_READY profile=$profile data=$data")
                                    if (System.getenv("HONJI_FULLSCREEN_PROBE") == "1") {
                                        val api = com.sun.jna.Native.load("user32", DiagnosisUser32::class.java)
                                        val hwnd = com.sun.jna.Native.getWindowPointer(window)
                                        val original = DiagnosisRect().also { check(api.GetWindowRect(hwnd,it)) }.toString()
                                        host.setPaused(false)
                                        val start = host.status.value.positionSeconds
                                        withTimeout(180_000) {
                                            repeat(6) { index ->
                                                val target = index % 2 == 0
                                                fullscreen.isFullscreen.first { it == target }
                                                delay(700)
                                                check(hwnd == com.sun.jna.Native.getWindowPointer(window))
                                                check(window.graphicsConfiguration.device.fullScreenWindow == null)
                                                check(host.status.value.error == null)
                                                if (target) {
                                                    val monitor = DiagnosisMonitor().also { check(api.GetMonitorInfoW(api.MonitorFromWindow(hwnd,2),it)) }.monitor
                                                    val client = DiagnosisRect().also { check(api.GetClientRect(hwnd,it)) }
                                                    check(client.right == monitor.right-monitor.left && client.bottom == monitor.bottom-monitor.top)
                                                } else {
                                                    val bounds = DiagnosisRect().also { check(api.GetWindowRect(hwnd,it)) }
                                                    check(original == bounds.toString()) { "Player bounds not restored: $bounds != $original" }
                                                }
                                                println("HONJI_PLAYER_FULLSCREEN transition=${index+1} active=$target position=${host.status.value.positionSeconds} samePeer=true")
                                            }
                                        }
                                        check(host.status.value.positionSeconds > start+3)
                                        println("HONJI_PLAYER_FULLSCREEN_OK commands=6 playbackAdvanced=true error=false")
                                        delay(2000)
                                        session.close(); exitApplication()
                                    }
                                } catch (error: Exception) {
                                    probeState = "NOT VALIDATED: ${error.message}"
                                    println("HONJI_PROBE_FAILED ${error.message}; host=${host.status.value.error}")
                                    if (System.getenv("HONJI_FULLSCREEN_PROBE") == "1") {
                                        fullscreenFailure = error
                                        session.close(); exitApplication()
                                    }
                                }
                            }
                            LaunchedEffect(Unit) {
                                while (isActive) {
                                    delay(1000)
                                    val s = host.status.value
                                    val line = buildJsonObject {
                                        put("profile", profile); put("position", s.positionSeconds); put("duration", s.durationSeconds)
                                        put("paused", s.paused); put("end", s.endReached); put("episode", session.request?.episode)
                                        put("error", s.error)
                                        put("delay", s.subtitleDelaySeconds); put("subtitleId", s.selectedSubtitleId); put("audioId", s.selectedAudioId)
                                        put("source", (session.phase as? PlaybackPhase.Playing)?.source?.name)
                                        put("subtitles", JsonArray(s.subtitleTracks.map { buildJsonObject { put("id", it.id); put("lang", it.language); put("title", it.title) } }))
                                        put("collapsed", JsonArray(stores.settings.current().collapsedSubtitleLanguages.map(::JsonPrimitive)))
                                    }.toString()
                                    Files.writeString(data.resolve("trace-$profile.jsonl"), "$line\n", CREATE, APPEND)
                                }
                            }
                        }
                    }
                    }
                }
            }
        } finally {
            host.dispose()
            stores.close()
            fixture.close()
        }
        fullscreenFailure?.let { throw it }
    }
}
