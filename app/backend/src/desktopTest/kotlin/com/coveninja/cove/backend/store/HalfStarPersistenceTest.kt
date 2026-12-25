package com.coveninja.cove.backend.store
import com.coveninja.cove.backend.LocalStoreGraph
import com.coveninja.cove.shared.data.ProfilesState
import com.coveninja.cove.shared.model.MediaType
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.*
class HalfStarPersistenceTest {
    @Test fun `all half stars null and legacy zero persist exactly and remain profile isolated`() = runBlocking {
        val dir=Files.createTempDirectory("honji-half-star")
        var profile=""
        LocalStoreGraph.open(dir).use { stores ->
            profile=(stores.profiles.profiles.value as ProfilesState.Ready).activeProfileId
            (0..10).forEach { n ->
                stores.library.add(100+n,MediaType.Movie,"Synthetic $n")
                stores.library.setRating(100+n,MediaType.Movie,n/2.0)
            }
            stores.library.add(200,MediaType.Movie,"Unrated")
            stores.library.setRating(200,MediaType.Movie,4.5)
            stores.library.setRating(200,MediaType.Movie,null)
            val other=stores.profiles.create("Synthetic other")
            stores.profiles.activate(other.id)
            stores.library.add(100,MediaType.Movie,"Same title other profile")
            stores.library.setRating(100,MediaType.Movie,1.5)
        }
        LocalStoreGraph.open(dir).use { stores ->
            val records=stores.databaseHandle.coveQueries.selectLibraryEntries(profile).executeAsList().associateBy{it.tmdb_id.toInt()}
            (0..10).forEach {assertEquals(it/2.0,records.getValue(100+it).rating)}
            assertNull(records.getValue(200).rating)
        }
    }
}
