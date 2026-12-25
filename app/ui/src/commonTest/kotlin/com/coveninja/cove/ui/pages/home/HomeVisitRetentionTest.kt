package com.coveninja.cove.ui.pages.home

import com.coveninja.cove.shared.model.homeRecommendationRowKey
import kotlin.test.*

class HomeVisitRetentionTest {
    @Test fun `exposed recommendation stays stable but unseen slots and explicit hide take new data`() {
        val exposed = HomeRail("because-1", "Because synthetic A", "", "", emptyList(), section = "because")
        val fresh = exposed.copy(id = "because-2", title = "Because synthetic B")
        assertEquals(exposed, retainedRecommendation(fresh, exposed, emptySet()))
        assertEquals(fresh, retainedRecommendation(fresh, null, emptySet()))
        assertEquals(fresh, retainedRecommendation(fresh, exposed, setOf(homeRecommendationRowKey(exposed.id))))
    }
}
