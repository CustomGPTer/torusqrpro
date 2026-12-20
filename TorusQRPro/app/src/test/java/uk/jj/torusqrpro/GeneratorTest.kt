// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.*
import org.junit.Test

class GeneratorTest {
    @Test fun wifiEscaping(){assertEquals("a\\:b\\;c\\\\d",Generator.escapeWifi("a:b;c\\d"))}
    @Test fun contrast(){assertEquals(21.0,Generator.contrast(0xff000000.toInt(),0xffffffff.toInt()),0.001)}
    @Test fun csvSimple(){assertEquals(listOf("one","two","three"),Generator.csvRows("one\r\ntwo\nthree\n"))}
    @Test fun csvQuotes(){assertEquals(listOf("one,two","quoted\"text"),Generator.csvRows("\"one,two\"\n\"quoted\"\"text\""))}
    @Test fun qrRoundTrip(){val text="https://example.test/hello?item=1";for(ecc in listOf("L","M","Q","H")){val code=Generator.create(text,BarcodeFormat.QR_CODE,ecc,0xff000000.toInt(),0xffffffff.toInt());val matrix=code.matrix;val scale=12;val w=matrix.width*scale;val h=matrix.height*scale;val pixels=IntArray(w*h){j->if(matrix[j%w/scale,j/w/scale])0xff000000.toInt()else 0xffffffff.toInt()};val result=MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w,h,pixels))),mapOf(DecodeHintType.TRY_HARDER to true));assertEquals(BarcodeFormat.QR_CODE,result.barcodeFormat);assertEquals(text,result.text);assertTrue(code.svg().toString(Charsets.UTF_8).contains("<svg"))}}
    @Test(expected=IllegalArgumentException::class) fun contrastReject(){Generator.create("Text",BarcodeFormat.QR_CODE,"M",0xff999999.toInt(),0xffaaaaaa.toInt())}
    @Test fun plainLinesPreserveQuotesAndCommas(){assertEquals(listOf("He said \"hello\"","a,b"),Generator.plainRows("He said \"hello\"\na,b"))}
    @Test(expected=IllegalStateException::class) fun csvRejectsMultipleColumns(){Generator.csvRows("first,second")}
    @Test fun csvMultilineQuotedField(){assertEquals(listOf("First\nSecond","Third"),Generator.csvRows("\"First\nSecond\"\r\nThird"))}
    @Test fun validVcardContainsStructuredName(){val card=Generator.vCard("Jonathan Jackson","","person+label@example.test","","Jonathan","Jackson");assertTrue(card.contains("N:Jackson;Jonathan;;;"));assertTrue(card.contains("FN:Jonathan Jackson"))}
    @Test(expected=IllegalArgumentException::class) fun weakWifiPasswordRejected(){Generator.wifiPayload("Example","short","WPA",false)}
    @Test fun wifiPayloadUsesEscaping(){assertTrue(Generator.wifiPayload("Example; network","example123","WPA",false).contains("S:Example\\; network"))}
    @Test(expected=IllegalArgumentException::class) fun multibyteWpaRejected(){Generator.wifiPayload("Example","é".repeat(60),"WPA",false)}
    @Test(expected=IllegalArgumentException::class) fun nonAsciiWepRejected(){Generator.wifiPayload("Example","é".repeat(5),"WEP",false)}
    @Test fun hexadecimalWifiKeysAccepted(){assertTrue(Generator.wifiPayload("Example","a".repeat(64),"WPA",false).contains("P:"+"a".repeat(64)));assertTrue(Generator.wifiPayload("Example","ab".repeat(5),"WEP",false).contains("P:"+"ab".repeat(5)))}
    @Test fun internationalMatrixRoundTrip(){val text="Café 東京";for(format in listOf(BarcodeFormat.QR_CODE,BarcodeFormat.DATA_MATRIX,BarcodeFormat.AZTEC,BarcodeFormat.PDF_417)){val code=Generator.create(text,format,"L",0xff000000.toInt(),0xffffffff.toInt());val matrix=code.matrix;val scale=6;val w=matrix.width*scale;val h=matrix.height*scale;val pixels=IntArray(w*h){j->if(matrix[j%w/scale,j/w/scale])0xff000000.toInt()else 0xffffffff.toInt()};val result=MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w,h,pixels))),mapOf(DecodeHintType.TRY_HARDER to true));assertEquals("$format",text,result.text)}}
    @Test fun qrCapacityDistinguishesMode(){assertEquals(7089,Generator.qrCapacity("123","L").second);assertEquals(1270,Generator.qrCapacity("é","H").second);assertEquals(2,Generator.qrCapacity("é","H").first)}
    @Test fun svgRoundTrip(){val payload="https://example.test/qr";val generated=Generator.create(payload,BarcodeFormat.QR_CODE,"M",0xff000000.toInt(),0xffffffff.toInt());val xml=generated.svg().toString(Charsets.UTF_8);val doc=javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream());val path=doc.getElementsByTagName("path").item(0).attributes.getNamedItem("d").nodeValue;val matrix=com.google.zxing.common.BitMatrix(generated.matrix.width,generated.matrix.height);val pattern=Regex("M(\\d+) (\\d+) h(\\d+) v1 h-\\d+ z");pattern.findAll(path).forEach{m->val (x,y,w)=m.destructured;for(k in 0 until w.toInt())matrix.set(x.toInt()+k,y.toInt())};assertEquals(generated.matrix,matrix);val scale=12;val w=matrix.width*scale;val h=matrix.height*scale;val pixels=IntArray(w*h){j->if(matrix[j%w/scale,j/w/scale])0xff000000.toInt()else 0xffffffff.toInt()};assertEquals(payload,MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w,h,pixels)))).text)}
    @Test fun allWritableFormats() {
        val samples=mapOf(BarcodeFormat.QR_CODE to "Torus QR",BarcodeFormat.DATA_MATRIX to "Torus Data Matrix",BarcodeFormat.AZTEC to "Torus Aztec",BarcodeFormat.PDF_417 to "Torus PDF417",BarcodeFormat.EAN_13 to "4006381333931",BarcodeFormat.EAN_8 to "96385074",BarcodeFormat.UPC_A to "036000291452",BarcodeFormat.UPC_E to "04252614",BarcodeFormat.CODE_39 to "TORUS-39",BarcodeFormat.CODE_93 to "TORUS93",BarcodeFormat.CODE_128 to "Torus128",BarcodeFormat.CODABAR to "A1234B",BarcodeFormat.ITF to "123456789012")
        samples.forEach{(format,text)->val code=Generator.create(text,format,"M",0xff000000.toInt(),0xffffffff.toInt());val matrix=code.matrix;val scale=(1100/maxOf(matrix.width,matrix.height)).coerceAtLeast(1);val w=matrix.width*scale;val h=matrix.height*scale;val pixels=IntArray(w*h){j->if(matrix[j%w/scale,j/w/scale])0xff000000.toInt()else 0xffffffff.toInt()};val result=try{MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w,h,pixels))),mapOf(DecodeHintType.TRY_HARDER to true))}catch(e:Exception){throw AssertionError("Round-trip failed for $format",e)};assertTrue("Unexpected $format result: ${result.barcodeFormat} ${result.text}",Generated.equivalent(text,result.text,format,result.barcodeFormat))}
    }
}
