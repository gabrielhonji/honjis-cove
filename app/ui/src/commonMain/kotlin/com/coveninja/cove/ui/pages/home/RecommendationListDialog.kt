package com.coveninja.cove.ui.pages.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.coveninja.cove.ui.model.Media
import com.coveninja.cove.ui.model.toUiMedia
import com.coveninja.cove.ui.state.LocalAppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** One ranked sequence, requested in20-item prefixes; never enrich hundreds ahead of use. */
@Composable internal fun RecommendationListDialog(initial:List<Media>,type:com.coveninja.cove.shared.model.MediaType,onDismiss:()->Unit,onOpen:(Media)->Unit) {
    val graph=LocalAppGraph.current
    var items by remember {mutableStateOf(initial)}
    var loading by remember {mutableStateOf(false)}
    var exhausted by remember {mutableStateOf(initial.size<20)}
    var error by remember {mutableStateOf(false)}
    var selectionChanged by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    fun loadMore(){
        loading=true;error=false
        scope.launch {
            try {
                val requested=(items.size+20).coerceAtMost(60)
                val result=graph.discovery.recommended(type,requested).map {it.toUiMedia()}
                if (result.take(items.size).map { it.id } == items.map { it.id }) {
                    items = result
                    exhausted = result.size < requested || result.size >= 60
                } else {
                    selectionChanged = true
                    exhausted = true
                }
            } catch(cancelled:CancellationException){throw cancelled}
            catch(_:Exception){error=true}
            finally {loading=false}
        }
    }
    Dialog(onDismissRequest=onDismiss) {
        Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surfaceContainerHigh,contentColor=MaterialTheme.colorScheme.onSurface) {
            Column(Modifier.widthIn(max=1000.dp).fillMaxWidth().padding(20.dp).heightIn(max=(com.coveninja.cove.ui.pages.common.PageLayoutDefaults.Viewport.height-140.dp).coerceAtLeast(240.dp)),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("Picked for you",style=MaterialTheme.typography.titleLarge)
                    TextButton(onClick=onDismiss){Text("Close")}
                }
                Text("Across your positively rated films and themes",color=MaterialTheme.colorScheme.onSurfaceVariant)
                LazyVerticalGrid(columns=GridCells.Adaptive(140.dp),modifier=Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    items(items,key={it.id}){media -> com.coveninja.cove.ui.components.media.card.MediaCard(media,onClick={onOpen(media)})}
                }
                if(error)Text("Could not load more recommendations. Try again.",color=MaterialTheme.colorScheme.error)
                if(!exhausted || error)OutlinedButton(onClick={loadMore()},enabled=!loading){Text(if(loading)"Loading…" else if(error)"Retry" else "Load more")}
                else if (selectionChanged) Text("Recommendations changed. Reopen See all to view the updated selection.")
                else Text("${items.size} recommendations available in this selection.",style=MaterialTheme.typography.labelSmall)
            }
        }
    }
}
