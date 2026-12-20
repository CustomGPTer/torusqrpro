// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

internal object ContentRules {
    data class Geo(val coordinates:String,val valid:Boolean,val reason:String)
    fun geo(value:String):Geo {
        val base=value.substringAfter(':').substringBefore('?');val coordinate=base.substringBefore(';');val parts=coordinate.split(',')
        fun decimal(v:String):Double?=v.takeIf{it.matches(Regex("-?\\d+(?:\\.\\d+)?"))}?.toDoubleOrNull()?.takeIf{it.isFinite()}
        val numbers=parts.map{decimal(it)};val valid=parts.size in 2..3&&numbers.all{it!=null}&&numbers[0]!! in -90.0..90.0&&numbers[1]!! in -180.0..180.0
        if(!valid)return Geo(coordinate,false,"Use two decimal coordinates with an optional numeric altitude; latitude/longitude must be in range.")
        val params=base.substringAfter(';',"").split(';').filter{it.isNotEmpty()};val crs=params.firstOrNull{it.substringBefore('=').equals("crs",true)}?.substringAfter('=',"")
        if(crs!=null&&!crs.equals("wgs84",true))return Geo(coordinate,false,"This coordinate reference system is not supported for validation.")
        val uncertainty=params.firstOrNull{it.substringBefore('=').equals("u",true)}?.substringAfter('=',"")
        if(uncertainty!=null&&(decimal(uncertainty)?.let{it>=0}!=true))return Geo(coordinate,false,"Uncertainty must be a finite non-negative decimal.")
        return Geo(coordinate,true,"Valid")
    }
    fun bareDomain(value:String):Boolean {
        if(value.any{it.isWhitespace()}||value.contains('@'))return false
        val host=value.substringBefore('/').substringBefore('?').substringBefore('#')
        if(!host.contains('.')||host.contains(':'))return false
        val ascii=runCatching{PublicSuffix.ascii(host)}.getOrNull()?:return false
        return ascii.matches(Regex("(?i)[a-z0-9][a-z0-9.-]*\\.[a-z][a-z0-9-]{1,62}"))
    }
    fun email(recipient:String,subject:String,body:String):String {
        val address=recipient.trim();require(address.count{it=='@'}==1){"Enter one valid recipient address"};val local=address.substringBefore('@');val domain=PublicSuffix.ascii(address.substringAfter('@'))
        require(local.length in 1..64&&local.matches(Regex("[A-Za-z0-9!#$%&'*+\\-/=?^_`{|}~.]+"))&&!local.startsWith('.')&&!local.endsWith('.')&&!local.contains("..")&&domain.contains('.')){"Enter a valid ASCII email local part and domain"}
        return "mailto:${Generator.uriPart(local)}@$domain?subject=${Generator.uriPart(subject)}&body=${Generator.uriPart(body)}"
    }
    fun location(lat:Double,lon:Double,label:String):String{require(lat.isFinite()&&lon.isFinite()&&lat in -90.0..90.0&&lon in -180.0..180.0){"Coordinates are outside the valid range"};val coordinate="${java.math.BigDecimal.valueOf(lat).stripTrailingZeros().toPlainString()},${java.math.BigDecimal.valueOf(lon).stripTrailingZeros().toPlainString()}";return "geo:$coordinate"+if(label.isBlank())"" else "?q=${Generator.uriPart("$coordinate($label)")}"}
}
