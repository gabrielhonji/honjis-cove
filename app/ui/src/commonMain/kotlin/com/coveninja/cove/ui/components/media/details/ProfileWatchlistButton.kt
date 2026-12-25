package com.coveninja.cove.ui.components.media.details

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.coveninja.cove.shared.data.ProfilesState
import com.coveninja.cove.ui.model.Media
import com.coveninja.cove.ui.model.toDomainType
import com.coveninja.cove.ui.state.LocalAppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Local household profiles only; never activates the destination profile. */
@Composable
internal fun ProfileWatchlistButton(media: Media) {
    val graph=LocalAppGraph.current
    val state by graph.profiles.profiles.collectAsState()
    val profiles=state as? ProfilesState.Ready ?: return
    val type=media.type.toDomainType() ?: return
    if (!graph.library.supportsProfileWatchlistWrites || profiles.profiles.size < 2) return
    var expanded by remember(media.id) { mutableStateOf(false) }
    var message by remember(media.id) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    Box {
        OutlinedButton(enabled=!busy,onClick={expanded=true}) { Text(message.ifBlank { "＋ Add to profile…" }) }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
            profiles.profiles.filterNot { it.name == "Teste" }.forEach { profile ->
                DropdownMenuItem(text={Text(profile.name + if(profile.id==profiles.activeProfileId) " (active)" else "")},onClick={
                    expanded=false;busy=true
                    scope.launch {
                        try {
                            val added=graph.library.addToProfileWatchlist(profile.id,media.tmdbId,type,media.title ?: media.name ?: "Untitled",media.posterUrl.orEmpty())
                            message=if(added) "Saved to ${profile.name}" else "Already in ${profile.name}'s library"
                        } catch(cancelled:CancellationException) {throw cancelled}
                        catch(_:Exception) {message="Could not save; try again"}
                        finally {busy=false}
                    }
                })
            }
        }
    }
}
