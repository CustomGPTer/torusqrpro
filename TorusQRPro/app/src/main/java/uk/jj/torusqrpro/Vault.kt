// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class Vault(context: Context,private val namespace:String="torusqrpro.vault") {
    private val file=AtomicFile(context.filesDir.resolve("vault.bin"))
    private val ks=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
    private fun alias(protected:Boolean)=if(protected)"$namespace.auth.v2"else "$namespace.v1"
    private fun key(protected:Boolean,create:Boolean):SecretKey {
        val name=alias(protected);(ks.getKey(name,null) as? SecretKey)?.let{return it};if(!create)throw MissingVaultKey()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            val builder=KeyGenParameterSpec.Builder(name,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true)
            if(protected)builder.setUserAuthenticationRequired(true).setUserAuthenticationParameters(1800,KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
            init(builder.build());generateKey()
        }
    }
    @Synchronized fun load():List<Scan> {
        val data=try{file.openRead().use{input->require(input.channel.size() in 29..32_000_000){"Vault data invalid"};val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size().toLong()+n<=32_000_000){"Vault data invalid"};out.write(buf,0,n)};out.toByteArray()}}catch(e:java.io.FileNotFoundException){if(file.baseFile.exists()||file.baseFile.resolveSibling(file.baseFile.name+".bak").exists())throw e;return emptyList()};require(data.size in 29..32_000_000){"Vault data invalid"}
        val version=data[0];require(version in listOf(1.toByte(),2.toByte()));val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(version==2.toByte(),false),GCMParameterSpec(128,data.copyOfRange(1,13)));c.updateAAD(byteArrayOf(version));val clear=c.doFinal(data.copyOfRange(13,data.size));return try{parse(clear)}finally{clear.fill(0)}
    }
    @Synchronized fun save(scans:List<Scan>,protected:Boolean=false) {
        require(scans.size<=5000){"History is full"}
        if(scans.isEmpty()){deleteFile();return}
        val version=if(protected)2.toByte()else 1.toByte();val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(protected,true));c.updateAAD(byteArrayOf(version));val raw=encode(scans)
        val bytes=try{require(raw.size<31_000_000){"History capacity exceeded"};byteArrayOf(version)+c.iv+c.doFinal(raw)}finally{raw.fill(0)};val out=file.startWrite();try {out.write(bytes);file.finishWrite(out)} catch(e:Exception){file.failWrite(out);throw e}
    }
    @Synchronized fun migrate(protected:Boolean) {val records=load();if(records.isNotEmpty())save(records,protected)}
    @Synchronized fun recover(scans:List<Scan>,protected:Boolean){
        require(scans.isNotEmpty()){"Empty replacement is not permitted"}
        try{save(scans,protected)}catch(e:Exception){
            // Only a permanently invalidated key is replaced after explicit, verified backup recovery.
            if(!protected||generateSequence<Throwable>(e){it.cause}.none{it is android.security.keystore.KeyPermanentlyInvalidatedException})throw e
            ks.deleteEntry(alias(true));save(scans,true)
        }
    }
    @Synchronized fun protectionMismatch(protected:Boolean):Boolean {if(!file.baseFile.exists()&&!file.baseFile.resolveSibling(file.baseFile.name+".bak").exists())return false;return file.openRead().use{it.read()}!=(if(protected)2 else 1)}
    @Synchronized fun encryptedSize():Long = file.baseFile.length()
    private fun deleteFile(){file.delete();require(!file.baseFile.exists()&&!file.baseFile.resolveSibling(file.baseFile.name+".bak").exists()&&!file.baseFile.resolveSibling(file.baseFile.name+".new").exists()){ "Could not delete vault" }}
    @Synchronized fun clear():Boolean{deleteFile();var complete=true;listOf(alias(false),alias(true)).forEach{if(runCatching{if(ks.containsAlias(it))ks.deleteEntry(it)}.isFailure)complete=false};return complete}
    companion object {
        private fun validate(s:Scan){require(s.text.length<=65536&&s.format.length in 1..40&&s.hex.length<=131072&&s.hex.length%2==0&&s.hex.all{it in "0123456789abcdefABCDEF"}&&s.ecc.length<=20&&s.timestamp>=0&&s.id.length in 1..80&&s.category.length<=80){"Invalid history record"}}
        fun encode(scans:List<Scan>):ByteArray {require(scans.size<=5000&&scans.map{it.id}.distinct().size==scans.size);return java.io.ByteArrayOutputStream().use{out->out.write('['.code);scans.forEachIndexed{i,s->validate(s);val row=JSONObject().put("text",s.text).put("format",s.format).put("hex",s.hex).put("ecc",s.ecc).put("time",s.timestamp).put("id",s.id).put("fav",s.favourite).put("category",s.category).toString().toByteArray(Charsets.UTF_8);try{require(out.size().toLong()+row.size+2<31_000_000){"History capacity exceeded"};if(i>0)out.write(','.code);out.write(row)}finally{row.fill(0)}};out.write(']'.code);out.toByteArray()}}
        fun parse(bytes:ByteArray):List<Scan> {
            require(bytes.size<=31_000_000)
            val a=JSONArray(Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString());require(a.length()<=5000)
            val ids=HashSet<String>()
            return (0 until a.length()).map { index ->
                val j=a.getJSONObject(index)
                fun string(k:String):String {val value=j.get(k);require(value is String){"Invalid history field: $k"};return value}
                val time=j.get("time");require(time is Int||time is Long){"Invalid history timestamp"}
                val fav=j.get("fav");require(fav is Boolean){"Invalid favourite value"}
                Scan(string("text"),string("format"),string("hex"),string("ecc"),(time as Number).toLong(),string("id"),fav,string("category")).also{validate(it);require(ids.add(it.id)){"Duplicate history record identifier"}}
            }
        }
        private fun derive(pass:CharArray,salt:ByteArray):SecretKey {val spec=PBEKeySpec(pass,salt,310_000,256);return try{SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,"AES")}finally{spec.clearPassword()}}
        fun backup(scans:List<Scan>,pass:CharArray):ByteArray {try{require(pass.size>=12){"Use at least 12 characters"};val salt=ByteArray(16).also{SecureRandom().nextBytes(it)};val iv=ByteArray(12).also{SecureRandom().nextBytes(it)};val magic="TQBK1".toByteArray();val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,derive(pass,salt),GCMParameterSpec(128,iv));c.updateAAD(magic);val raw=encode(scans);return try{require(raw.size<31_000_000);magic+salt+iv+c.doFinal(raw)}finally{raw.fill(0)}}finally{pass.fill('\u0000')}}
        fun restore(bytes:ByteArray,pass:CharArray):List<Scan> {try{val magic="TQBK1".toByteArray();require(bytes.size in 49..32_000_000 && bytes.copyOfRange(0,5).contentEquals(magic)){"Unsupported backup format"};val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,derive(pass,bytes.copyOfRange(5,21)),GCMParameterSpec(128,bytes.copyOfRange(21,33)));c.updateAAD(magic);val raw=c.doFinal(bytes.copyOfRange(33,bytes.size));return try{parse(raw)}finally{raw.fill(0)}}finally{pass.fill('\u0000')}}
    }
}
