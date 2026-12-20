// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.*
import org.junit.Test

class ContentRulesTest {
    private val inspector=Inspector(PublicSuffix(sequenceOf("test","com","co.uk")))
    @Test fun geographicCoordinates(){assertTrue(ContentRules.geo("geo:51.5,-0.1,42;u=5").valid);assertFalse(ContentRules.geo("geo:51.5,-0.1,unknown").valid);assertFalse(ContentRules.geo("geo:51.5,-0.1,42,99").valid);assertFalse(ContentRules.geo("geo:51.5,-0.1;crs=unknown").valid);assertFalse(ContentRules.geo("geo:51.5,-0.1;u=-1").valid)}
    @Test fun tinyCoordinatesAndLabelRoundtrip(){val text=ContentRules.location(0.0000001,-0.000001,"Park, café");assertTrue(ContentRules.geo(text).valid);assertTrue(inspector.inspect(Scan(text)).fields.any{it.second.contains("Park, café")})}
    @Test fun unicodeBareDomain(){val r=inspector.inspect(Scan("bücher.example.test"));assertEquals("Website URL",r.type);assertEquals("xn--bcher-kva.example.test",r.host);assertEquals(Risk.CAUTION,r.risk)}
    @Test fun emailEncodedRecipient(){val generated=ContentRules.email("person+label@example.test","A & B","Café");val r=inspector.inspect(Scan(generated));assertEquals("person+label@example.test",r.fields.first().second);assertEquals("A & B",r.fields.first{it.first=="subject"}.second)}
    @Test fun genericItfIsNotProduct(){assertEquals("Barcode data",inspector.inspect(Scan("123456789012","ITF")).type);assertEquals("Product code",inspector.inspect(Scan("00012345600012","ITF")).type)}
    @Test fun binaryIsNeverAction(){val r=inspector.inspect(Scan("Binary data (2 bytes)","QR_CODE","ff00",binary=true));assertTrue(r.sensitive);assertFalse(r.actionAllowed);assertEquals("Binary barcode data",r.type)}
    @Test fun canonicalEanUpc(){assertTrue(Generated.equivalent("003600029145","036000291452",BarcodeFormat.EAN_13,BarcodeFormat.UPC_A));assertFalse(Generated.equivalent("003600029145","036000291453",BarcodeFormat.EAN_13,BarcodeFormat.UPC_A))}
    private fun roundtrip(format:BarcodeFormat,text:String,extended:Boolean=false):String{val code=Generator.create(text,format,"M",0xff000000.toInt(),0xffffffff.toInt());val m=code.matrix;val factor=(1100/maxOf(m.width,m.height)).coerceAtLeast(1);val w=m.width*factor;val h=m.height*factor;val pixels=IntArray(w*h){i->if(m[i%w/factor,i/w/factor])0xff000000.toInt() else 0xffffffff.toInt()};val hints=mutableMapOf<DecodeHintType,Any>(DecodeHintType.TRY_HARDER to true);val reader:Reader=if(extended)com.google.zxing.oned.Code39Reader(false,true)else MultiFormatReader();return reader.decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w,h,pixels))),hints).text}
    @Test fun fullAscii39(){val text="Torus 39";assertTrue(Generator.extendedCode39(text));assertEquals(text,roundtrip(BarcodeFormat.CODE_39,text,true));assertFalse(Generator.extendedCode39("TORUS-39"))}
    @Test fun supplementaryPdf417(){val text="Torus 😀 café";assertEquals(text,roundtrip(BarcodeFormat.PDF_417,text))}
    @Test fun dataMatrixExplainsSupplementaryLimit(){val e=runCatching{Generator.create("😀",BarcodeFormat.DATA_MATRIX,"M",0xff000000.toInt(),0xffffffff.toInt())}.exceptionOrNull();assertTrue(e?.message?.contains("supplementary Unicode")==true)}
    @Test fun retentionAndCapacityAreSeparate(){val now=1_800_000_000_000L;val data=(1..5001).map{Scan("row $it",timestamp=now+it,id="$it")};val expired=Scan("old",timestamp=now-86_400_000L*60,id="old");val result=HistoryPolicy.merge(emptyList(),data+expired,5002,30,now);assertEquals(5000,result.added);assertEquals(1,result.expired);assertEquals(1,result.capacity)}
}
