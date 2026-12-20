// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import org.junit.Assert.*
import org.junit.Test

class HistoryPolicyTest {
    private val now=1_800_000_000_000L
    private fun item(id:String,age:Int=0)=Scan("Record $id","QR_CODE",timestamp=now-age*86_400_000L,id=id)
    @Test fun expiredReplacementDoesNotQualify(){val r=HistoryPolicy.merge(emptyList(),listOf(item("expired",40)),1,30,now);assertEquals(0,r.added);assertEquals(1,r.removed);assertTrue(r.records.isEmpty())}
    @Test fun exactCountsAndDuplicatePreservation(){val old=item("a").copy(favourite=true);val r=HistoryPolicy.merge(listOf(old),listOf(item("a"),item("b"),item("old",50)),4,30,now);assertEquals(1,r.added);assertEquals(1,r.duplicates);assertEquals(1,r.excluded);assertEquals(1,r.removed);assertTrue(r.records.first{it.id=="a"}.favourite)}
    @Test fun retentionExtensionUsesRequestedPolicy(){val record=item("a",14);assertTrue(HistoryPolicy.retain(listOf(record),7,now).isEmpty());assertEquals(listOf(record),HistoryPolicy.retain(listOf(record),30,now))}
    @Test fun capacityAdmitsOnlyNew(){val full=(1..499).map{item("$it")};val got=HistoryPolicy.admit(full,listOf(full.first(),item("new"),item("overflow")));assertEquals(listOf("new"),got.map{it.id});assertTrue(HistoryPolicy.admit(full+got,listOf(item("another"))).isEmpty())}
    @Test fun repeatedBatchInputsCountOnce(){val item=item("sample");assertEquals(1,HistoryPolicy.admit(emptyList(),listOf(item,item.copy(id="other"))).size)}
    @Test fun retentionLimitIsDeterministic(){val input=(1..5001).map{item("$it").copy(timestamp=now+it)};val got=HistoryPolicy.retain(input,0,now);assertEquals(5000,got.size);assertEquals("5001",got.first().id);assertFalse(got.any{it.id=="1"})}
    @Test fun identityKeepsNativeAndTextBytesConsistent(){assertEquals(Scan("Café","QR_CODE").identity,Scan("Café","QR_CODE","436166c3a9").identity);assertNotEquals(Scan("Café","QR_CODE").identity,Scan("Café","DATA_MATRIX").identity)}
}
