package com.coveninja.cove.backend.discovery

import com.coveninja.cove.backend.addons.DesktopAddonUrlPolicy
import com.coveninja.cove.backend.content.TmdbClient
import com.coveninja.cove.backend.content.MediaCatalog
import com.coveninja.cove.backend.db.DesktopDatabase
import com.coveninja.cove.backend.store.*
import com.coveninja.cove.shared.model.*
import com.coveninja.cove.shared.network.CoveJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import java.nio.file.*
import java.net.*
import java.sql.DriverManager
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.test.*
import org.junit.Assume.assumeTrue

/** Opt-in local evidence. Personal input, raw fixtures and Top20 never enter Git. */
class PersonalRecommendationEvaluationTest {
    @Test fun `compare shipped baseline and current ranking on a private frozen copy`() = runBlocking {
        assumeTrue(System.getenv("HONJI_EVAL_DIR")!=null)
        val root=Path.of(System.getenv("HONJI_EVAL_DIR"));Files.createDirectories(root)
        val source=Path.of(System.getenv("HONJI_EVAL_SOURCE"));val dbPath=root.resolve("evaluation.db")
        check(!Files.exists(dbPath)) {"Use a new evaluation directory; preserve earlier evidence"}
        Class.forName("org.sqlite.JDBC")
        DriverManager.getConnection("jdbc:sqlite:${source.toAbsolutePath().toUri()}?mode=ro").use {db ->
            db.prepareStatement("VACUUM INTO ?").use {s ->s.setString(1,dbPath.toString());s.execute()}
        }
        val key=Files.readAllLines(Path.of(System.getenv("HONJI_EVAL_CONFIG"))).first {it.trim().startsWith("TMDB_API_KEY=")}.substringAfter('=').trim()
        val cache=Path.of(System.getenv("HONJI_EVAL_CACHE"));Files.createDirectories(cache)
        val calls=AtomicInteger();val hits=AtomicInteger();val failures=AtomicInteger()
        val recorder=java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build()
        val http=HttpClient(MockEngine {request ->
            val params=request.url.parameters.entries().filter {it.key!="api_key"}.sortedBy{it.key}.flatMap {e ->e.value.map {e.key to it}}
            fun enc(s:String)=URLEncoder.encode(s,Charsets.UTF_8)
            val publicQuery=params.joinToString("&"){enc(it.first)+"="+enc(it.second)}
            val signature=request.url.encodedPath+"?"+publicQuery
            val hash=MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString(""){"%02x".format(it)}
            val file=cache.resolve("$hash.json")
            val body=if(Files.exists(file)){hits.incrementAndGet();Files.readString(file)}else {
                check(System.getenv("HONJI_EVAL_RECORD")=="1" && failures.get()==0 && calls.incrementAndGet()<=550) {"Missing fixture or recording stopped"}
                try {
                    val response=withContext(Dispatchers.IO) { recorder.send(java.net.http.HttpRequest.newBuilder(URI.create("https://api.themoviedb.org${request.url.encodedPath}?$publicQuery&api_key="+enc(key))).timeout(java.time.Duration.ofSeconds(15)).GET().build(),java.net.http.HttpResponse.BodyHandlers.ofString()) }
                    check(response.statusCode()==200) {"Metadata request failed"}
                    Files.writeString(file,response.body());response.body()
                } catch(_:Exception){failures.incrementAndGet();error("Metadata fixture incomplete; no request details logged")}
            }
            respond(body,HttpStatusCode.OK,headersOf(HttpHeaders.ContentType,"application/json"))
        }) {install(ContentNegotiation){json(CoveJson)}}
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val fixed=kotlin.time.Clock.System.now();val clock=object:kotlin.time.Clock {override fun now()=fixed}
        try {DesktopDatabase.open(dbPath).use {store ->
            val primary=store.database.coveQueries.selectProfiles().executeAsList().single {it.name=="Honji"}
            val session=ActiveProfileSession(store.database);session.activate(primary.id)
            val settings=LocalSettingsRepository(store.database,session,scope,{fixed.toString()}){"evaluation"}
            settings.update(settings.current().copy(discoveryAlgorithm="smart"))
            val all=store.database.coveQueries.selectLibraryEntries(primary.id).executeAsList()
            val holdout=all.filter {it.media_type=="movie" && (it.rating ?: -1.0)>=4.5}.sortedBy{it.tmdb_id}.take(System.getenv("HONJI_EVAL_HOLDOUT")?.toIntOrNull()?.coerceIn(0,5) ?: 5)
            // Only the frozen COPY is changed. Reserved ratings cannot contribute to either run.
            holdout.forEach {store.database.coveQueries.deleteLibraryEntry(primary.id,it.tmdb_id,it.media_type)}
            val catalog=TmdbClient(http,"fixture",baseUrl="https://tmdb.fixture/3")
            val legacyJar=Path.of(System.getenv("HONJI_EVAL_BASELINE"))
            val loader=object:URLClassLoader(arrayOf(legacyJar.toUri().toURL()),javaClass.classLoader) {
                override fun loadClass(name:String,resolve:Boolean):Class<*> {
                    val cls=if(name.startsWith("com.coveninja.cove.backend.discovery.")) findLoadedClass(name) ?: runCatching{findClass(name)}.getOrElse{super.loadClass(name,false)} else super.loadClass(name,false)
                    if(resolve)resolveClass(cls);return cls
                }
            }
            loader.use {
                val cls=loader.loadClass("com.coveninja.cove.backend.discovery.DiscoveryService")
                val legacy=cls.constructors.single {it.parameterCount==7}.newInstance(store.database,session,settings,catalog,http,DesktopAddonUrlPolicy,clock)
                suspend fun before():List<Media> = suspendCoroutine {continuation ->
                    @Suppress("UNCHECKED_CAST")
                    try {val result=cls.getMethod("recommend",String::class.java,Int::class.javaPrimitiveType,Boolean::class.javaPrimitiveType,Continuation::class.java).invoke(legacy,"movie",20,false,continuation)
                        if(result!==COROUTINE_SUSPENDED)continuation.resume(result as List<Media>)
                    }catch(error:Throwable){continuation.resumeWithException(error)}
                }
                val started=System.nanoTime();val previous=before();val beforeMs=(System.nanoTime()-started)/1_000_000
                val service=DiscoveryService(store.database,session,settings,catalog,http,DesktopAddonUrlPolicy,clock)
                val start=System.nanoTime();val current=service.recommend("movie",20);val afterMs=(System.nanoTime()-start)/1_000_000
                check(failures.get()==0) {"Incomplete recording; quality comparison not accepted"}
                val excluded=all.filter {it !in holdout}.map{it.tmdb_id.toInt()}.toSet()
                assertTrue(current.none {it.id in excluded});assertEquals(current.size,current.distinctBy{it.id}.size)
                val reserved=holdout.map{it.tmdb_id.toInt()}.toSet()
                val genres=service.topGenres(MediaType.Movie,20).associate {it.id to it.name}
                val keywords=service.topKeywords(20).associate {it.id to it.name}
                val evidence=service.recommendationEvidence(MediaType.Movie)
                val lines=mutableListOf("# Top20 — comparação privada", "", "Mesma cópia congelada; ${reserved.size} títulos com4,5–5 reservados e excluídos dos sinais de treino. Não é garantia de gosto subjetivo.","", "|#|Antes (candidato homologado)|Depois|Motivos disponíveis|","|---|---|---|---|")
                for(i in 0 until maxOf(previous.size,current.size)) {
                    val item=current.getOrNull(i)
                    val detail=item?.let {catalog.details(it.id,MediaType.Movie)}
                    val reasons=(item?.genreIds.orEmpty().mapNotNull(genres::get)+detail?.keywords?.let{it.keywords+it.results}.orEmpty().mapNotNull{keywords[it.id]}).distinct().take(3)
                    lines+="|${i+1}|${previous.getOrNull(i)?.displayTitle.orEmpty()}|${item?.displayTitle.orEmpty()}|${reasons.joinToString("; ").ifBlank{"Exploração de catálogo; afinidade explícita limitada"}}; score=${item?.let {evidence[it.id]?.first}}; features=${item?.let {evidence[it.id]?.second?.keys}}|"
                }
                lines+="\nReservados reencontrados no Top20: antes=${previous.count{it.id in reserved}}, depois=${current.count{it.id in reserved}} de${reserved.size}."
                lines+="\nFrequências de gêneros (todas as associações): antes="+previous.flatMap{it.genreIds}.groupingBy{genres[it] ?: it.toString()}.eachCount().toList().sortedByDescending{it.second}+"; depois="+current.flatMap{it.genreIds}.groupingBy{genres[it] ?: it.toString()}.eachCount().toList().sortedByDescending{it.second}
                lines+="\nGêneros distintos no Top20: antes=${previous.flatMap{it.genreIds}.distinct().size}, depois=${current.flatMap{it.genreIds}.distinct().size}."
                lines+="\nTempos desta gravação (não comparáveis como benchmark, pois o segundo passo reutiliza fixtures): antes=${beforeMs}ms;depois=${afterMs}ms."
                lines+="\nDistribuição original de notas: "+all.groupingBy{it.rating?.toString() ?: "Sem nota"}.eachCount().toSortedMap().toString()
                Files.writeString(root.resolve("COMPARACAO_TOP20.md"),lines.joinToString("\n"))
                println("PERSONAL_EVALUATION_OK input=${all.size} heldout=${reserved.size} oldHit=${previous.count{it.id in reserved}} newHit=${current.count{it.id in reserved}} network=${calls.get()} cacheHits=${hits.get()}")
            }
        }}finally{scope.cancel();http.close()}
    }
}
