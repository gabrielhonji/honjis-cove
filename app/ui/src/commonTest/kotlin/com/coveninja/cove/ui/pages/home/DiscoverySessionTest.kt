package com.coveninja.cove.ui.pages.home

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import com.coveninja.cove.shared.data.DiscoveryRepository
import com.coveninja.cove.shared.data.FavoriteTitle
import com.coveninja.cove.shared.fixture.FixtureAppGraph
import com.coveninja.cove.ui.pages.explore.ExploreController
import com.coveninja.cove.ui.pages.explore.rememberExploreController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverySessionTest {
    @Test
    fun `profile library and addon revisions replace controllers and cancel stale requests`() = runTest {
        val graph = FixtureAppGraph()
        var cancelled = 0
        val discovery = object : DiscoveryRepository by graph.discovery {
            override suspend fun favorites(limit: Int): List<FavoriteTitle> {
                try { awaitCancellation() } finally { cancelled++ }
            }
        }
        val clock = BroadcastFrameClock()
        val recomposer = Recomposer(backgroundScope.coroutineContext + clock)
        backgroundScope.launch(clock) { recomposer.runRecomposeAndApplyChanges() }
        val composition = Composition(object : AbstractApplier<Unit>(Unit) {
            override fun insertTopDown(index: Int, instance: Unit) = Unit
            override fun insertBottomUp(index: Int, instance: Unit) = Unit
            override fun remove(index: Int, count: Int) = Unit
            override fun move(from: Int, to: Int, count: Int) = Unit
            override fun onClear() = Unit
        }, recomposer)
        val revision = mutableStateOf(listOf("A", "library-1", "addons-1"))
        lateinit var home: HomeController
        lateinit var explore: ExploreController
        try {
            composition.setContent {
                home = rememberHomeController(graph.content, discovery, graph.addons, revision.value)
                explore = rememberExploreController(discovery, graph.addons, revision.value)
            }
            val unchanged = home
            revision.value = revision.value.toList()
            runCurrent()
            assertSame(unchanged, home)
            for (next in listOf(
                listOf("B", "library-1", "addons-1"),
                listOf("B", "library-2", "addons-1"),
                listOf("B", "library-2", "addons-2"),
                listOf("A", "library-1", "addons-1"),
            )) {
                val oldHome = home
                val oldExplore = explore
                oldHome.loadPersonal()
                runCurrent()
                revision.value = next
                Snapshot.sendApplyNotifications()
                runCurrent()
                clock.sendFrame(0L)
                runCurrent()
                assertNotSame(oldHome, home)
                assertNotSame(oldExplore, explore)
                assertTrue(home.personalRails.isEmpty())
            }
            assertEquals(4, cancelled)
        } finally {
            composition.dispose()
            recomposer.close()
        }
    }
}
