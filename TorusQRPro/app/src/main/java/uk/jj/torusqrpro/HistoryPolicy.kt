// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

/** Deterministic retention and import accounting shared by the vault and regression tests. */
internal object HistoryPolicy {
    const val CAPACITY=5000
    fun retain(items:List<Scan>,days:Int,now:Long=System.currentTimeMillis()):List<Scan>{
        require(days>=0)
        val cutoff=if(days==0)0L else now-days*86_400_000L
        return items.filter{it.timestamp>=cutoff}.sortedByDescending{it.timestamp}.take(CAPACITY)
    }
    data class Merge(val records:List<Scan>,val added:Int,val duplicates:Int,val excluded:Int,val expired:Int,val capacity:Int){val removed get()=expired+capacity}
    fun merge(existing:List<Scan>,eligible:List<Scan>,total:Int,days:Int,now:Long=System.currentTimeMillis()):Merge{
        val merged=(existing+eligible).distinctBy{it.id}
        val cutoff=if(days==0)0L else now-days*86_400_000L;val eligibleTime=merged.count{it.timestamp>=cutoff};val kept=retain(merged,days,now)
        val ids=existing.map{it.id}.toHashSet()
        return Merge(kept,kept.count{it.id !in ids},existing.size+eligible.size-merged.size,total-eligible.size,merged.size-eligibleTime,eligibleTime-kept.size)
    }
    fun admit(session:List<Scan>,items:List<Scan>,limit:Int=500):List<Scan>{
        val ids=session.mapTo(HashSet()){it.identity}
        return items.filter{ids.add(it.identity)}.take((limit-session.size).coerceAtLeast(0))
    }
}
