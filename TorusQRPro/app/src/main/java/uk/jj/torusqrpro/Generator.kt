// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream
import java.net.URLEncoder

data class Generated(val payload:String,val format:BarcodeFormat,val matrix:BitMatrix,val foreground:Int,val background:Int) {
    fun bitmap(size:Int = 1024):Bitmap {
        val width=if(matrix.width>=matrix.height) size else (size.toDouble()*matrix.width/matrix.height).toInt().coerceAtLeast(matrix.width)
        val height=if(matrix.height>=matrix.width) size else (size.toDouble()*matrix.height/matrix.width).toInt().coerceAtLeast(matrix.height)
        val factor=minOf(width/matrix.width,height/matrix.height).coerceAtLeast(1);val w=matrix.width*factor;val h=matrix.height*factor
        val pixels=IntArray(w*h){i->if(matrix[i%w/factor,i/w/factor])foreground else background};return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888)
    }
    fun svg():ByteArray {fun colour(c:Int):String {return "#%06X".format(c and 0xffffff)};val s=StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ${matrix.width} ${matrix.height}\" shape-rendering=\"crispEdges\"><rect width=\"100%\" height=\"100%\" fill=\"${colour(background)}\"/><path fill=\"${colour(foreground)}\" d=\"");for(y in 0 until matrix.height){var x=0;while(x<matrix.width){if(!matrix[x,y]){x++;continue};val start=x;while(x<matrix.width&&matrix[x,y])x++;val n=x-start;s.append("M$start $y h$n v1 h-$n z")}};s.append("\"/></svg>");return s.toString().toByteArray()}
    fun png(size:Int=2048):ByteArray {val bytes=ByteArrayOutputStream().use{out->val b=bitmap(size);try{require(b.compress(Bitmap.CompressFormat.PNG,100,out))}finally{b.recycle()};out.toByteArray()};val exported=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:error("PNG could not be decoded");try{require(verifyBitmap(exported)){"Exported PNG failed verification"}}finally{exported.recycle()};return bytes}
    fun verifyBitmap(bmp:Bitmap):Boolean = runCatching{val p=IntArray(bmp.width*bmp.height);bmp.getPixels(p,0,bmp.width,0,0,bmp.width,bmp.height);val reader:com.google.zxing.Reader=if(format==BarcodeFormat.CODE_39&&Generator.extendedCode39(payload))com.google.zxing.oned.Code39Reader(false,true)else MultiFormatReader();val hints=mapOf(com.google.zxing.DecodeHintType.TRY_HARDER to true);val javaVerified=runCatching{val result=reader.decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bmp.width,bmp.height,p))),hints);equivalent(payload,result.text,format,result.barcodeFormat)}.getOrDefault(false);javaVerified||Decoder.reader(false,true).read(bmp).any{r->r.error==null&&r.text!=null&&runCatching{equivalent(payload,r.text!!,format,BarcodeFormat.valueOf(r.format.name))}.getOrDefault(false)}}.getOrDefault(false)
    fun verified():Boolean=runCatching{val bmp=bitmap(1024);try{verifyBitmap(bmp)}finally{bmp.recycle()}}.getOrDefault(false)
    companion object {internal fun equivalent(expected:String,actual:String,format:BarcodeFormat,decoded:BarcodeFormat):Boolean {
        if(expected==actual&&format==decoded)return true
        if(format in setOf(BarcodeFormat.UPC_A,BarcodeFormat.EAN_13)&&decoded in setOf(BarcodeFormat.UPC_A,BarcodeFormat.EAN_13)){fun canonical(value:String,f:BarcodeFormat):String?{val len=if(f==BarcodeFormat.UPC_A)12 else 13;if(!value.all{it in '0'..'9'}||value.length !in len-1..len)return null;val full=if(value.length==len)value else (0..9).map{value+it}.firstOrNull{Inspector.gtinCheck(it)}?:return null;if(!Inspector.gtinCheck(full))return null;return if(f==BarcodeFormat.UPC_A)"0$full"else full};val a=canonical(expected,format);return a!=null&&a==canonical(actual,decoded)}
        if(format==BarcodeFormat.UPC_A&&decoded==BarcodeFormat.EAN_13&&actual=="0$expected")return true
        if(format==BarcodeFormat.EAN_13&&decoded==BarcodeFormat.UPC_A&&expected=="0$actual")return true
        if(format==BarcodeFormat.CODABAR&&decoded==BarcodeFormat.CODABAR){fun strip(s:String):String{return if(s.length>2&&s.first().uppercaseChar() in "ABCDTN*E"&&s.last().uppercaseChar() in "ABCDTN*E")s.substring(1,s.length-1)else s};return strip(expected)==strip(actual)}
        if(format==decoded&&format in setOf(BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,BarcodeFormat.UPC_A,BarcodeFormat.UPC_E)&&actual.startsWith(expected)&&actual.length==expected.length+1&&(if(format==BarcodeFormat.UPC_E)Inspector.upceValid(actual)else Inspector.gtinCheck(actual)))return true
        return false
    }}
}
object Generator {
    val formats=listOf(BarcodeFormat.QR_CODE,BarcodeFormat.DATA_MATRIX,BarcodeFormat.AZTEC,BarcodeFormat.PDF_417,BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,BarcodeFormat.UPC_A,BarcodeFormat.UPC_E,BarcodeFormat.CODE_39,BarcodeFormat.CODE_93,BarcodeFormat.CODE_128,BarcodeFormat.CODABAR,BarcodeFormat.ITF)
    fun create(text:String,format:BarcodeFormat,ecc:String,foreground:Int,background:Int):Generated {
        require(text.isNotBlank() && text.length<=8192){"Enter content (up to 8,192 characters)."};require(contrast(foreground,background)>=4.5){"Choose higher contrast colours."};require(luminance(foreground)<luminance(background)){"Use a darker foreground than background."}
        if(format==BarcodeFormat.QR_CODE){val limit=qrCapacity(text,ecc);require(limit.first<=limit.second){"Content exceeds the selected QR error-correction capacity (${limit.second} ${limit.third}). Shorten the payload or select lower correction."}}
        val linear=format in setOf(BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,BarcodeFormat.UPC_A,BarcodeFormat.UPC_E,BarcodeFormat.CODE_39,BarcodeFormat.CODE_93,BarcodeFormat.CODE_128,BarcodeFormat.CODABAR,BarcodeFormat.ITF)
        val hints=mutableMapOf<EncodeHintType,Any>(EncodeHintType.MARGIN to if(linear)24 else 4,EncodeHintType.CHARACTER_SET to "UTF-8")
        if(format==BarcodeFormat.QR_CODE) hints[EncodeHintType.ERROR_CORRECTION]=ErrorCorrectionLevel.valueOf(ecc)
        if(format==BarcodeFormat.DATA_MATRIX) hints[EncodeHintType.DATA_MATRIX_COMPACT]=true
        if(format==BarcodeFormat.DATA_MATRIX)require(text.none{it.isSurrogate()}){"Data Matrix encoder does not support supplementary Unicode (such as emoji). Use QR or Aztec for this content."}
        if(format==BarcodeFormat.PDF_417&&text.any{it.isSurrogate()})hints[EncodeHintType.PDF417_COMPACTION]=com.google.zxing.pdf417.encoder.Compaction.BYTE
        val raw=try{MultiFormatWriter().encode(text,format,if(format==BarcodeFormat.QR_CODE||format==BarcodeFormat.DATA_MATRIX||format==BarcodeFormat.AZTEC)1 else 600,if(format in listOf(BarcodeFormat.QR_CODE,BarcodeFormat.DATA_MATRIX,BarcodeFormat.AZTEC,BarcodeFormat.PDF_417))1 else 180,hints)}catch(e:Exception){throw IllegalArgumentException("Content is invalid or too large for ${format.name.replace('_',' ')}: ${e.message.orEmpty()}",e)}
        val margin=if(format in listOf(BarcodeFormat.DATA_MATRIX,BarcodeFormat.AZTEC))4 else 0
        val matrix=if(margin==0)raw else BitMatrix(raw.width+margin*2,raw.height+margin*2).also{p->for(y in 0 until raw.height)for(x in 0 until raw.width)if(raw[x,y])p.set(x+margin,y+margin)}
        return Generated(text,format,matrix,foreground,background)
    }
    private fun luminance(c:Int):Double {fun c1(v:Int):Double{val x=v/255.0;return if(x<=0.04045)x/12.92 else Math.pow((x+0.055)/1.055,2.4)};return 0.2126*c1((c ushr 16)and 255)+0.7152*c1((c ushr 8)and 255)+0.0722*c1(c and 255)}
    fun contrast(a:Int,b:Int):Double{val x=luminance(a);val y=luminance(b);return (maxOf(x,y)+0.05)/(minOf(x,y)+0.05)}
    fun escapeWifi(s:String)=s.replace("\\","\\\\").replace(";","\\;").replace(":","\\:").replace(",","\\,").replace("\"","\\\"")
    fun escapeCard(s:String)=s.replace("\\","\\\\").replace("\r\n","\n").replace('\r','\n').replace("\n","\\n").replace(";","\\;").replace(",","\\,")
    fun vCard(full:String,phone:String,email:String,organisation:String,given:String,family:String):String {
        require(full.isNotBlank()){ "Enter a contact name" };require(phone.isBlank()||phone.matches(Regex("[+]?\\d[0-9 .()/-]{3,30}"))){"Enter a valid telephone number"};require(email.isBlank()||email.matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))){"Enter a valid email address"}
        val g=if(given.isBlank()&&family.isBlank())full else given;val fields=listOf("BEGIN:VCARD","VERSION:3.0","N:${escapeCard(family)};${escapeCard(g)};;;","FN:${escapeCard(full)}","TEL:${escapeCard(phone)}","EMAIL:${escapeCard(email)}","ORG:${escapeCard(organisation)}","END:VCARD")
        return fields.joinToString("\r\n"){line->val out=StringBuilder();var width=0;line.codePoints().forEach{cp->val part=String(Character.toChars(cp));val n=part.toByteArray(Charsets.UTF_8).size;if(width+n>75){out.append("\r\n ");width=1};out.append(part);width+=n};out.toString()}
    }
    fun wifiPayload(ssid:String,password:String,security:String,hidden:Boolean):String {
        require(ssid.toByteArray(Charsets.UTF_8).size in 1..32){"Network name must contain 1–32 UTF-8 bytes"};require(security in setOf("WPA","WEP","nopass"))
        val ascii=password.all{it in ' '..'~'}
        if(security=="WPA")require((ascii&&password.length in 8..63)||password.matches(Regex("[0-9A-Fa-f]{64}"))){"WPA password must be 8–63 printable ASCII characters or a 64-digit hexadecimal key"}
        if(security=="WEP")require((ascii&&password.length in listOf(5,13))||password.matches(Regex("(?i)([0-9a-f]{10}|[0-9a-f]{26})"))){"Use 5 or 13 printable ASCII characters, or a hexadecimal WEP key"}
        return "WIFI:T:$security;S:${escapeWifi(ssid)};P:${if(security=="nopass")""else escapeWifi(password)};H:$hidden;;"
    }
    fun qrCapacity(text:String,ecc:String):Triple<Int,Int,String> {val i=listOf("L","M","Q","H").indexOf(ecc).coerceAtLeast(0);return when{ text.all{it in '0'..'9'}->Triple(text.length,intArrayOf(7089,5596,3993,3057)[i],"digits");text.all{it in "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"}->Triple(text.length,intArrayOf(4296,3391,2420,1852)[i],"characters");else->Triple(text.toByteArray(Charsets.UTF_8).size,intArrayOf(2953,2331,1663,1273)[i]-3,"UTF-8 bytes")}}
    fun uriPart(s:String)=URLEncoder.encode(s,"UTF-8").replace("+","%20")
    fun extendedCode39(s:String)=s.any{it !in "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-. $/+%"}
    fun batchZip(codes:List<Generated>,check:()->Unit={}):ByteArray {require(codes.size in 1..100);return BoundedOutput().use{out->java.util.zip.ZipOutputStream(out).use{zip->codes.forEachIndexed{i,g->check();val bytes=g.png(1024);try{zip.putNextEntry(java.util.zip.ZipEntry("code-%03d.png".format(i+1)));zip.write(bytes);zip.closeEntry()}finally{bytes.fill(0)}}};out.toByteArray()}}
    private class BoundedOutput:ByteArrayOutputStream(){override fun write(b:Int){require(size()<32_000_000){"Export exceeds the 32 MB limit"};super.write(b)};override fun write(b:ByteArray,off:Int,len:Int){require(size().toLong()+len<=32_000_000){"Export exceeds the 32 MB limit"};super.write(b,off,len)}}
    fun verifiedPdf(codes:List<Generated>,cacheDir:File,check:()->Unit={}):ByteArray {
        val bytes=pdf(codes,check);require(bytes.size<=32_000_000){"PDF exceeds the 32 MB export limit"};val file=File.createTempFile("torus-render-",".pdf",cacheDir)
        try{ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_WRITE).use{descriptor->require(file.delete()){ "Unable to unlink verification file" };ParcelFileDescriptor.AutoCloseOutputStream(descriptor.dup()).use{it.write(bytes);it.flush()};android.system.Os.lseek(descriptor.fileDescriptor,0,android.system.OsConstants.SEEK_SET);PdfRenderer(descriptor.dup()).use{reader->val dense=codes.any{it.matrix.width>100&&it.matrix.height>100};val columns=if(dense)2 else 3;val rows=if(dense)3 else 4;val perPage=columns*rows;val scale=3;val cw=(595f-48f)/columns;val ch=(842f-52f)/rows
            require(reader.pageCount==(codes.size+perPage-1)/perPage);codes.chunked(perPage).forEachIndexed{pi,pageCodes->check();reader.openPage(pi).use{page->val bmp=Bitmap.createBitmap(page.width*scale,page.height*scale,Bitmap.Config.ARGB_8888);try{bmp.eraseColor(android.graphics.Color.WHITE);page.render(bmp,null,null,PdfRenderer.Page.RENDER_MODE_FOR_PRINT);pageCodes.forEachIndexed{i,g->check();val x=((24f+(i%columns)*cw)*scale).toInt();val y=((46f+(i/columns)*ch)*scale).toInt();val w=((cw-12f)*scale).toInt().coerceAtMost(bmp.width-x);val h=((ch-24f)*scale).toInt().coerceAtMost(bmp.height-y);val cell=Bitmap.createBitmap(bmp,x,y,w,h);try{require(g.verifyBitmap(cell)){"Printed code ${pi*perPage+i+1} failed rendered-page verification; use a larger individual export"}}finally{cell.recycle()}}}finally{bmp.recycle()}}}}};return bytes}catch(e:Exception){bytes.fill(0);throw e}finally{file.delete()}
    }
    fun pdf(codes:List<Generated>,check:()->Unit={}):ByteArray {
        require(codes.isNotEmpty()&&codes.size<=100);val dense=codes.any{it.matrix.width>100&&it.matrix.height>100};val columns=if(dense)2 else 3;val rows=if(dense)3 else 4;val perPage=columns*rows;val cellWidth=(595f-48f)/columns;val cellHeight=(842f-52f)/rows
        val pdf=PdfDocument();val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=android.graphics.Color.BLACK;textSize=10f};try {codes.chunked(perPage).forEachIndexed{pi,pageCodes->check();val page=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,pi+1).create());val c=page.canvas;c.drawColor(android.graphics.Color.WHITE);paint.textSize=13f;c.drawText("Torus QR Pro · Verified code sheet",25f,26f,paint);paint.textSize=9f;pageCodes.forEachIndexed{i,code->check();val x=24f+(i%columns)*cellWidth;val y=46f+(i/columns)*cellHeight;val b=code.bitmap(if(dense)1024 else 768);try{require(code.verifyBitmap(b)){"Code ${pi*perPage+i+1} failed printable image verification"};val w=cellWidth-16f;val h=cellHeight-30f;val scale=minOf(w/b.width,h/b.height);c.drawBitmap(b,null,android.graphics.RectF(x+(w-b.width*scale)/2,y,x+(w+b.width*scale)/2,y+b.height*scale),null)}finally{b.recycle()};c.drawText("${pi*perPage+i+1}. ${code.format.name.replace('_',' ')}",x,y+cellHeight-12f,paint)};pdf.finishPage(page)};return BoundedOutput().use{pdf.writeTo(it);it.toByteArray()}}finally{pdf.close()}
    }
    fun plainRows(input:String)=input.lineSequence().filter{it.isNotBlank()}.take(101).toList().also{require(it.size<=100){"Maximum 100 codes per batch"}}
    fun csvRows(input:String):List<String> {
        val values=mutableListOf<String>();val field=StringBuilder();var state=0;var i=0
        fun finish(){if(field.isNotBlank())values+=field.toString();require(values.size<=100){"Maximum 100 codes per batch"};field.setLength(0);state=0}
        val value=input.removePrefix("\uFEFF")
        while(i<value.length){val c=value[i];when{state==1->{if(c=='"'){if(i+1<value.length&&value[i+1]=='"'){field.append('"');i++}else state=2}else field.append(c)};c=='\r'||c=='\n'->{if(c=='\r'&&i+1<value.length&&value[i+1]=='\n')i++;finish()};c==','->error("Import requires exactly one CSV column");state==2->error("Unexpected content after quoted CSV field");c=='"'->{require(state==0&&field.isEmpty()){ "Quotes must enclose the entire CSV field" };state=1};else->{field.append(c);state=3}};i++}
        require(state!=1){"Unclosed quoted CSV field"};finish();return values
    }
}
