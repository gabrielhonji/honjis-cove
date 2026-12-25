package com.coveninja.cove.backend.discovery
import kotlin.test.*
class DiverseRecommendationsTest {
 data class Candidate(val id:Int,val relevance:Double,val features:Map<String,Double>)
 @Test fun `diversity distinguishes themes within a genre without promoting irrelevant titles`() {
  val items=listOf(Candidate(1,1.0,mapOf("crime" to 1.0,"heist" to 1.0)),Candidate(2,.98,mapOf("crime" to 1.0,"heist" to 1.0)),Candidate(3,.94,mapOf("crime" to 1.0,"justice" to 1.0)),Candidate(4,-1.0,mapOf("unrelated" to 1.0)))
  val selected=diversifyByAffinity(items,3,{it.relevance},{it.features})
  assertEquals(listOf(1,3,2),selected.map{it.id})
  assertEquals(selected.take(2),diversifyByAffinity(items,2,{it.relevance},{it.features}))
 }
 @Test fun `source budget includes independent positive interests instead of correlated genres`() {
  assertEquals(listOf(1,3),selectSourceInterests(mapOf(1 to 1.0,2 to .95,3 to .7,4 to -.2),mapOf(1 to setOf(10,11),2 to setOf(10,11),3 to setOf(20,21)),2))
 }
}
