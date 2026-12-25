package com.coveninja.cove.ui.pages.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coveninja.cove.shared.data.*
import com.coveninja.cove.ui.state.LocalAppGraph
import com.coveninja.cove.ui.state.LocalLetterboxdImportService
import com.coveninja.cove.ui.state.LetterboxdPreview
import com.coveninja.cove.ui.state.LetterboxdResult
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@Composable internal fun ImportReviewSettings() {
    val graph=LocalAppGraph.current
    if(!graph.library.supportsImportReview) return
    val profileState by graph.profiles.profiles.collectAsState()
    val profiles=profileState as? ProfilesState.Ready ?: return
    val profile=profiles.profiles.firstOrNull { it.id==profiles.activeProfileId } ?: return
    val importer = LocalLetterboxdImportService.current
    val settings by graph.settings.settings.collectAsState()
    val pt = (settings as? SettingsState.Ready)?.settings?.uiLanguage == "pt"
    var batch by remember(profile.id) { mutableStateOf(ImportReviewBatch()) }
    var expanded by remember(profile.id) { mutableStateOf(false) }
    var selected by remember(profile.id) { mutableStateOf<ImportReviewRecord?>(null) }
    var picked by remember(profile.id,selected?.id) {mutableStateOf<ImportCandidate?>(null)}
    var query by remember(profile.id) { mutableStateOf("") }
    var choices by remember(profile.id) { mutableStateOf(emptyList<ImportCandidate>()) }
    var busy by remember(profile.id) { mutableStateOf(false) }
    var error by remember(profile.id) { mutableStateOf("") }
    var preview by remember(profile.id) { mutableStateOf<LetterboxdPreview?>(null) }
    var result by remember(profile.id) { mutableStateOf<LetterboxdResult?>(null) }
    val scope=rememberCoroutineScope()
    LaunchedEffect(profile.id) {
        try {batch=graph.library.importReview(profile.id)}
        catch(cancelled:CancellationException){throw cancelled}
        catch(_:Exception){error=if(pt) "Não foi possível ler as pendências." else "Could not read import review."}
    }
    fun decide(record:ImportReviewRecord,choice:ImportCandidate?,ignore:Boolean=false) {
        if(busy) return
        busy=true
        scope.launch {
            try {graph.library.resolveImportReview(profile.id,record.id,choice,ignore,replaceConflict=true);batch=graph.library.importReview(profile.id);selected=null;error=""}
            catch(cancelled:CancellationException){throw cancelled}
            catch(_:Exception){error=if(pt) "Não foi possível salvar a decisão. Confira o perfil e tente novamente." else "Could not apply decision. Check profile and try again."}
            finally{busy=false}
        }
    }
    val pending=batch.records.filter { it.decision=="pending" }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Column(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Letterboxd - ${profile.name}",style=MaterialTheme.typography.titleMedium)
        if (importer != null) {
            Text(if (pt) "Importe um ZIP ou CSV exportado do Letterboxd. Título e ano serão consultados no TMDB." else "Import a Letterboxd ZIP or CSV. Title and year are checked with TMDB.")
            OutlinedButton(enabled = !busy, onClick = {
                val path = runCatching { importer.chooseFile() }.getOrNull()
                if (path != null) {
                    busy = true; error = ""; preview = null; result = null
                    scope.launch {
                        try { preview = importer.prepare(path) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { error = if (pt) "Não foi possível ler ou identificar o arquivo. Confira o ZIP ou CSV e a conexão." else "Could not read or identify the file. Check the ZIP or CSV and your connection." }
                        finally { busy = false }
                    }
                }
            }) { Text(if (busy) { if (pt) "Aguarde..." else "Please wait..." } else if (pt) "Selecionar ZIP ou CSV" else "Choose ZIP or CSV") }
            preview?.let { p ->
                Text(if (pt) "Prévia: ${p.watched} assistidos, ${p.watchlist} na lista, ${p.ratings} avaliações. ${p.matched} identificados; ${p.review} para revisão." else "Preview: ${p.watched} watched, ${p.watchlist} watchlist, ${p.ratings} ratings. ${p.matched} identified; ${p.review} need review.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = {
                        busy = true; error = ""
                        scope.launch {
                            try {
                                result = importer.apply(profile.id)
                                preview = null
                                try { batch = graph.library.importReview(profile.id) }
                                catch (cancelled: CancellationException) { throw cancelled }
                                catch (_: Exception) { /* The import succeeded; review can be refreshed later. */ }
                            }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { error = if (pt) "Importação não concluída. Confira o perfil e tente novamente." else "Import did not finish. Check the profile and try again." }
                            finally { busy = false }
                        }
                    }) { Text(if (pt) "Confirmar importação" else "Confirm import") }
                    TextButton(enabled = !busy, onClick = { preview = null }) { Text(if (pt) "Cancelar" else "Cancel") }
                }
            }
            result?.let { r -> Text(if (pt) "Resultado: ${r.imported} importados, ${r.ignored} já existentes ou ignorados, ${r.conflicts} conflitos, ${r.review} para revisão." else "Result: ${r.imported} imported, ${r.ignored} existing or ignored, ${r.conflicts} conflicts, ${r.review} need review.") }
        }
        Text("${if(pt) "Na biblioteca" else "In library"}: ${batch.imported+batch.records.count{it.decision=="imported" || it.decision=="existing"}} | ${if(pt) "Ignorados" else "Ignored"}: ${batch.ignored+batch.records.count{it.decision=="ignored"}}")
        Text("${if(pt) "Revisão" else "Review"}: ${pending.size} ${if(pt) "registros" else "records"} | ${pending.map{it.title.lowercase() to it.year}.distinct().size} ${if(pt) "títulos" else "titles"} | ${pending.count{it.reason=="conflict"}} ${if(pt) "conflitos" else "conflicts"}",color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(pending.isEmpty()) Text(if(pt) "Nenhuma pendência de importação." else "No import records need review.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        else OutlinedButton(onClick={expanded=!expanded}) {Text(if(pt) {if(expanded) "Recolher pendências" else "Revisar pendências"} else if(expanded) "Collapse import review" else "Review import records")}
        if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
        if(expanded) pending.forEach { record ->
            HorizontalDivider()
            Text("${record.title} (${record.year})",style=MaterialTheme.typography.titleSmall)
            Text(when(record.reason) {
                "conflict" -> if(pt) "O estado ou a avaliação existente é diferente." else "Existing library status or rating differs."
                "homonyms_same_year" -> if(pt) "Mais de um título tem este nome e ano." else "More than one title has this name and year."
                "release_year_differs" -> if(pt) "O ano disponível é diferente." else "The available title has a different release year."
                else -> if(pt) "Não foi possível identificar o título com segurança." else "The title could not be identified uniquely."
            })
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled=!busy,onClick={selected=record;query=parentTitleSearchQuery(record.title);choices=record.candidates}) {Text(if(pt) "Encontrar título" else "Find correct title")}
                TextButton(enabled=!busy,onClick={decide(record,null,true)}) {Text(if(pt) "Ignorar registro" else "Ignore this record")}
            }
        }
    }
    }
    selected?.let { record ->
        AlertDialog(onDismissRequest={if(!busy)selected=null},title={Text("${if(pt) "Confirmar título" else "Confirm title"} - ${record.title}")},text={
            Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value=query,onValueChange={query=it;picked=null},label={Text(if(pt) "Buscar título" else "Search title")},singleLine=true)
                OutlinedButton(enabled=!busy&&query.isNotBlank(),onClick={busy=true;scope.launch {
                    try {
                        graph.content.search(query)
                        choices=(graph.content.searchResults.value as? SearchState.Ready)?.results.orEmpty().take(10).map {
                            ImportCandidate(it.id,it.displayTitle,it.displayDate.orEmpty().take(4),if(it.mediaType==com.coveninja.cove.shared.model.MediaType.Tv) "tv" else "movie",it.posterPath.orEmpty())
                        }
                    } catch(cancelled:CancellationException){throw cancelled}
                    catch(_:Exception){error=if(pt) "Busca falhou; tente novamente." else "Search failed; try again."}
                    finally{busy=false}
                }}) {Text(if(pt) "Buscar" else "Search")}
                Text(if(pt) "Escolha o título correspondente para aplicar os dados a este perfil." else "Select the matching title, then apply its Letterboxd status/rating to this profile.",style=MaterialTheme.typography.bodySmall)
                choices.take(10).forEach { choice ->
                    OutlinedButton(enabled=!busy,onClick={picked=choice},modifier=Modifier.fillMaxWidth(),
                        shape=androidx.compose.foundation.shape.RoundedCornerShape(12.dp),contentPadding=PaddingValues(12.dp),
                        border=androidx.compose.foundation.BorderStroke(if(picked==choice)2.dp else 1.dp,if(picked==choice)MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                            val posterUrl=when {
                                choice.poster.startsWith("/")->"https://image.tmdb.org/t/p/w185${choice.poster}"
                                choice.poster.startsWith("https://image.tmdb.org/")->choice.poster
                                else->null
                            }
                            if(posterUrl!=null) com.coveninja.cove.ui.components.common.CoveAsyncImage(
                                model=posterUrl,contentDescription=null,
                                modifier=Modifier.size(72.dp,108.dp),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                            Column(Modifier.weight(1f)) {
                                Text(choice.title,style=MaterialTheme.typography.titleSmall)
                                Text("${choice.year} · ${if(choice.type=="tv") if(pt) "Série" else "Series" else if(pt) "Filme" else "Movie"}",style=MaterialTheme.typography.bodyMedium)
                                Text("TMDB ${choice.id}",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                if(picked==choice) Text(if(pt) "Selecionado" else "Selected",color=MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                }
                if(choices.isEmpty()) Text(if(pt) "Busque um título. Nenhum resultado é selecionado automaticamente." else "Search to find a title. No match is selected automatically.")
            }
        },confirmButton={TextButton(enabled=!busy&&picked!=null,onClick={picked?.let{decide(record,it)}}){Text(if(pt) "Aplicar seleção" else "Apply selected")}},dismissButton={TextButton(enabled=!busy,onClick={selected=null}){Text(if(pt) "Fechar" else "Close")}})
    }
}

/** Search assistance only. The viewer must still confirm the series identity. */
internal fun parentTitleSearchQuery(title:String):String = title.replace(
    Regex("""(?i)\s*(?:[:–—-]\s*)?(?:season|temporada)\s+\d+\s*$"""), ""
).trim().ifBlank { title }
