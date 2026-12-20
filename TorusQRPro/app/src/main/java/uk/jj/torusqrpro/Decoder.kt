// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Canvas
import android.graphics.Matrix
import android.net.Uri
import androidx.camera.core.ImageProxy
import zxingcpp.BarcodeReader

object Decoder {
    data class ImageScan(val scans:List<Scan>,val preview:Bitmap)
    fun reader(invert:Boolean,precision:Boolean,max:Int=24)=BarcodeReader(BarcodeReader.Options(tryHarder=precision,tryRotate=true,tryInvert=invert,tryDownscale=true,maxNumberOfSymbols=max,textMode=BarcodeReader.TextMode.PLAIN))
    fun convert(result:BarcodeReader.Result,width:Int=0,height:Int=0):Scan? {
        if(result.error!=null)return null
        val raw=result.bytes
        if(raw!=null&&raw.size>65536)return null
        val nativeText=result.text?.takeIf{it.isNotEmpty()};val binary=result.contentType in setOf(BarcodeReader.ContentType.BINARY,BarcodeReader.ContentType.MIXED,BarcodeReader.ContentType.UNKNOWN_ECI)||nativeText==null
        val text=if(binary){if((raw==null||raw.isEmpty()))return null;"Binary data (${raw.size} bytes)"}else nativeText!!
        if(text.length>65536)return null
        val points=if(width>0&&height>0)listOf(result.position.topLeft,result.position.topRight,result.position.bottomRight,result.position.bottomLeft).flatMap{p->listOf((p.x.toFloat()/width).coerceIn(0f,1f),(p.y.toFloat()/height).coerceIn(0f,1f))}else emptyList()
        return Scan(text,result.format.name,raw?.joinToString(""){"%02x".format(it.toInt()and 255)}.orEmpty(),result.ecLevel.orEmpty(),corners=points,binary=binary)
    }
    fun fromImage(reader:BarcodeReader,image:ImageProxy):List<Scan> = reader.read(image).mapNotNull{convert(it)}
    fun fromUri(context:Context,uri:Uri,invert:Boolean,precision:Boolean,rotation:Int=0,contrast:Float=1f):ImageScan{
        require(uri.scheme=="content")
        val source=ImageDecoder.createSource(context.contentResolver,uri)
        val owned=java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Bitmap,Boolean>())
        fun own(bitmap:Bitmap)=bitmap.also{owned.add(it)}
        return try{val bitmap=own(ImageDecoder.decodeBitmap(source){decoder,info,_->decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE;val w=info.size.width;val h=info.size.height;val scale=minOf(1.0,3600.0/maxOf(w,h),kotlin.math.sqrt(6_000_000.0/(w.toDouble()*h)));if(scale<1)decoder.setTargetSize((w*scale).toInt().coerceAtLeast(1),(h*scale).toInt().coerceAtLeast(1))})
            val render=if(bitmap.config==Bitmap.Config.ARGB_8888)bitmap else own(bitmap.copy(Bitmap.Config.ARGB_8888,false))
            val rotated=if(rotation%360==0)render else own(Bitmap.createBitmap(render,0,0,render.width,render.height,Matrix().apply{postRotate(rotation.toFloat())},true))
            fun enhanced(input:Bitmap,c:Float):Bitmap{val out=own(Bitmap.createBitmap(input.width,input.height,Bitmap.Config.ARGB_8888));val shift=(1f-c)*128f;val paint=Paint().apply{colorFilter=ColorMatrixColorFilter(ColorMatrix(floatArrayOf(c,0f,0f,0f,shift,0f,c,0f,0f,shift,0f,0f,c,0f,shift,0f,0f,0f,1f,0f)))};Canvas(out).drawBitmap(input,0f,0f,paint);return out}
            val adjusted=if(contrast==1f)rotated else enhanced(rotated,contrast);val r=reader(invert,precision,128);val first=r.read(adjusted).mapNotNull{convert(it,adjusted.width,adjusted.height)};val scans=if(first.isNotEmpty()||!precision)first else{val more=enhanced(adjusted,1.5f);r.read(more).mapNotNull{convert(it,more.width,more.height)}}
            val factor=minOf(1.0,720.0/maxOf(adjusted.width,adjusted.height));val scaled=own(Bitmap.createScaledBitmap(adjusted,(adjusted.width*factor).toInt().coerceAtLeast(1),(adjusted.height*factor).toInt().coerceAtLeast(1),true));val preview=if(scaled===adjusted)own(adjusted.copy(Bitmap.Config.ARGB_8888,false)) else scaled;owned.remove(preview);ImageScan(scans.distinctBy{it.identity to it.corners},preview)
        }finally{owned.forEach{if(!it.isRecycled)it.recycle()}}
    }
}
