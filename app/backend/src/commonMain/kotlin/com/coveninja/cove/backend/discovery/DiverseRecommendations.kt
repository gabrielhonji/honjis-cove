package com.coveninja.cove.backend.discovery

/** Relevance-led maximal marginal relevance; similarity covers all demonstrated features.
 * No genre quotas: weak/unrelated candidates do not receive a novelty bonus. */
internal fun <T> diversifyByAffinity(items:List<T>,limit:Int,score:(T)->Double,features:(T)->Map<String,Double>):List<T> {
    if(items.isEmpty())return emptyList()
    val remaining=items.toMutableList()
    val selected=mutableListOf<T>()
    val lowest=items.minOf(score);val range=(items.maxOf(score)-lowest).coerceAtLeast(0.25)
    fun overlap(a:Map<String,Double>,b:Map<String,Double>):Double {
        val keys=a.keys+b.keys
        val union=keys.sumOf {maxOf(a[it] ?: 0.0,b[it] ?: 0.0)}
        return if(union==0.0)0.0 else keys.sumOf {minOf(a[it] ?: 0.0,b[it] ?: 0.0)}/union
    }
    while(selected.size<limit && remaining.isNotEmpty()) {
        val next=remaining.maxBy {candidate ->
            val relevance=(score(candidate)-lowest)/range
            val similarity=selected.maxOfOrNull {overlap(features(candidate),features(it))} ?: 0.0
            0.75*relevance-0.25*similarity
        }
        remaining.remove(next);selected+=next
    }
    return selected
}

/** Correlated interests share candidate sources; keep the request budget for other
 * positive interests supported by different titles, rather than four aliases of one cluster. */
internal fun selectSourceInterests(scores:Map<Int,Double>,examples:Map<Int,Set<Int>>,limit:Int):List<Int> {
    val remaining=scores.filterValues {it>0}.keys.toMutableList();val chosen=mutableListOf<Int>()
    while(chosen.size<limit && remaining.isNotEmpty()) {
        val next=remaining.maxBy {id ->
            val correlation=chosen.maxOfOrNull {other ->
                val a=examples[id].orEmpty();val b=examples[other].orEmpty();val union=a+b
                if(union.isEmpty())0.0 else a.intersect(b).size.toDouble()/union.size
            } ?: 0.0
            scores.getValue(id)/(1.0+2.0*correlation)
        }
        remaining.remove(next);chosen+=next
    }
    return chosen
}
