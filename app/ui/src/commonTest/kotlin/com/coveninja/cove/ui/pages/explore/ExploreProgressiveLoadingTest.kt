package com.coveninja.cove.ui.pages.explore

import com.coveninja.cove.shared.data.*
import com.coveninja.cove.shared.model.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreProgressiveLoadingTest {
    @Test fun `editorial and genre shelves do not wait for personalized results`() = runTest {
        val personal=CompletableDeferred<Unit>()
        val metadata=CompletableDeferred<Unit>()
        val discovery=object:DiscoveryRepository by UnavailableDiscoveryRepository {
            override suspend fun favorites(limit:Int):List<FavoriteTitle> { personal.await(); return emptyList() }
            override suspend fun genres(type:MediaType):List<MediaGenre> { metadata.await();return listOf(MediaGenre(28,"Action")) }
            override suspend fun browse(query:BrowseQuery)= (1..10).map {Media(id=1000+(query.genreId ?: 0)*10+it,title="Synthetic $it",posterPath="/fixture.jpg",mediaType=MediaType.Movie)}
        }
        val controller=ExploreController(discovery,UnavailableAddonRepository,backgroundScope)
        controller.loadShelves(com.coveninja.cove.ui.model.MediaType.Movie,emptyList())
        runCurrent()
        assertTrue(controller.personalizing)
        assertTrue(controller.shelves.any{it.title=="Trending now"})
        assertFalse(controller.shelvesLoading)
        metadata.complete(Unit)
        runCurrent()
        assertTrue(controller.shelves.any{it.title=="Action"})
        assertTrue(controller.personalizing)
        personal.complete(Unit)
        runCurrent()
        assertFalse(controller.personalizing)
    }
}
