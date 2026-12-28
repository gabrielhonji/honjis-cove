package com.coveninja.cove.backend.discovery

import kotlin.test.*
class PreferenceWeightTest {
    @Test fun `custom thresholds change preference without changing rating`() {
        val thresholds = listOf(1.5, 2.5, 3.5, 5.0)
        assertEquals(-2.0, preferenceWeight(1.0, "finished", thresholds))
        assertEquals(-0.5, preferenceWeight(2.0, "finished", thresholds))
        assertEquals(0.0, preferenceWeight(3.0, "finished", thresholds))
        assertEquals(1.0, preferenceWeight(4.5, "finished", thresholds))
        assertEquals(2.0, preferenceWeight(5.0, "finished", thresholds))
    }
    @Test fun `canonical half star levels and absent ratings remain distinct`() {
        assertEquals(2.0,preferenceWeight(4.5,"finished"));assertEquals(2.0,preferenceWeight(5.0,"finished"))
        assertEquals(0.0,preferenceWeight(3.5,"finished"));assertEquals(1.0,preferenceWeight(4.0,"finished"))
        assertEquals(0.0,preferenceWeight(3.0,"finished"));assertEquals(-0.5,preferenceWeight(2.5,"finished"))
        for(r in listOf(0.5,1.0,1.5,2.0)) assertEquals(-2.0,preferenceWeight(r,"finished"))
        assertEquals(0.0,preferenceWeight(null,"finished"));assertTrue(preferenceWeight(null,"watch_later") in 0.0..0.2)
        assertEquals(0.0,preferenceWeight(3.0,"watch_later"))
        assertTrue(preferenceWeight(0.0,"finished")<0);assertNotEquals(preferenceWeight(null,"finished"),preferenceWeight(0.0,"finished"))
    }
}
