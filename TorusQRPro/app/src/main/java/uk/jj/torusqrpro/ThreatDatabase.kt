// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.content.Context
import android.util.AtomicFile
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.security.Signature
import java.security.cert.CertificateFactory
import java.time.LocalDate

data class ThreatSnapshot(val date: String, val source: String, val hashes: HashThreats, val revision:Long=0) {val ageDays get()=java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(date),LocalDate.now()).coerceAtLeast(0)}
class ThreatDatabase(private val context: Context) {
    private val saved = AtomicFile(context.filesDir.resolve("threat.tqdb"))
    private val key by lazy { context.assets.open("threat-cert.der").use { CertificateFactory.getInstance("X.509").generateCertificate(it).publicKey } }
    @Volatile private var current: ThreatSnapshot? = null
    @Volatile var status:String="";private set
    val snapshot get() = current
    fun load() {
        val bundledResult=runCatching { context.assets.open("threat.tqdb").use { verify(it.readBytes()) } };val bundled=bundledResult.getOrNull()
        val updatedResult=runCatching { verify(saved.readFully()) };val updated=updatedResult.getOrNull()
        current=when{updated==null->bundled;bundled==null->updated;compare(updated,bundled)>=0->updated;else->bundled}
        status=if(current!=null)"" else if(bundledResult.exceptionOrNull() is SnapshotClockException||updatedResult.exceptionOrNull() is SnapshotClockException)"Check the Android date and time: the signed database appears to be from the future." else "No verified threat database is available. Import a current signed snapshot."
    }
    private fun compare(a:ThreatSnapshot,b:ThreatSnapshot)=compareValuesBy(a,b,{it.date},{it.revision})
    @Synchronized
    fun import(bytes: ByteArray): ThreatSnapshot {
        val next=verify(bytes)
        require(current == null || compare(next,current!!)>0) { "This database is not newer than the installed snapshot." }
        val out=saved.startWrite();try { out.write(bytes); saved.finishWrite(out) } catch (e:Exception) {saved.failWrite(out);throw e}
        current=next;status=""; return next
    }
    private fun verify(bytes: ByteArray): ThreatSnapshot {
        require(bytes.size in 32..32_100_000) { "Invalid database size" }
        val input=DataInputStream(ByteArrayInputStream(bytes)); val size=input.readInt();require(size in 20..32_005_000 && size < bytes.size-8)
        val payload=ByteArray(size).also{input.readFully(it)}; val sigLen=input.readInt();require(sigLen in 128..1024 && input.available()==sigLen)
        val signature=ByteArray(sigLen).also{input.readFully(it)}
        val verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(key);verifier.update(payload);require(verifier.verify(signature)){"Unrecognised database signature"}
        val data=DataInputStream(ByteArrayInputStream(payload));val version=data.readUTF();require(version in setOf("TQDB1","TQDB2"))
        val date=data.readUTF();if(LocalDate.parse(date).isAfter(LocalDate.now().plusDays(2)))throw SnapshotClockException();val source=data.readUTF();require(source.length in 1..160);val revision=if(version=="TQDB2")data.readLong().also{require(it>0)}else 0L
        val count=data.readInt();require(count in 1..2_000_000 && data.available()==count*16)
        val hashes=ByteArray(count*16).also{data.readFully(it)}
        for(i in 1 until count){ var cmp=0; for(j in 0 until 16){cmp=(hashes[(i-1)*16+j].toInt() and 255)-(hashes[i*16+j].toInt() and 255);if(cmp!=0)break};require(cmp<0){"Database ordering invalid"} }
        return ThreatSnapshot(date,source,HashThreats(hashes),revision)
    }
}
private class SnapshotClockException:IllegalArgumentException("Check the device date: database publication is in the future")
