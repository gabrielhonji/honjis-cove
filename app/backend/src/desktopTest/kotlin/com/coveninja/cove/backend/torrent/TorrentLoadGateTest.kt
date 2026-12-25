package com.coveninja.cove.backend.torrent

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TorrentLoadGateTest {
    @Test fun `a slow metadata lookup does not block another hash and same hash is serialized`() = runTest {
        val gate = TorrentLoadGate()
        val release = CompletableDeferred<Unit>()
        var sameEntered = false
        val slow = async { gate.withLoad("slow") { release.await(); "slow ready" } }
        runCurrent()
        val same = async { gate.withLoad("slow") { sameEntered = true } }
        val chosen = async { gate.withLoad("selected") { "selected ready" } }
        runCurrent()
        assertEquals("selected ready", chosen.await())
        assertFalse(slow.isCompleted)
        assertFalse(sameEntered)
        release.complete(Unit)
        slow.await(); same.await()
        assertTrue(sameEntered)
    }

    @Test fun `cancelled lookup releases its gate and a retry can load`() = runTest {
        val gate = TorrentLoadGate()
        val stalled = async { gate.withLoad("same") { CompletableDeferred<Unit>().await() } }
        runCurrent()
        stalled.cancelAndJoin()
        assertEquals(42, gate.withLoad("same") { 42 })
    }
}
