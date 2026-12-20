// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import java.net.IDN
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

enum class Risk(val title: String, val subtitle: String) {
    CLEAR("No warning detected", "No known warning signs found. This is not a guarantee of safety."),
    CAUTION("Caution", "Review these potentially suspicious characteristics before taking action."),
    HIGH("High risk", "A significant warning or local threat-list match was found."),
    UNKNOWN("Unknown", "This content cannot be assessed as a web destination offline.")
}
data class Finding(val title: String, val explanation: String, val high: Boolean = false)
data class Scan(val text: String, val format: String = "TEXT", val hex: String = "", val ecc: String = "", val timestamp: Long = System.currentTimeMillis(), val id: String = java.util.UUID.randomUUID().toString(), val favourite: Boolean = false, val category: String = "", val corners:List<Float> = emptyList(),val binary:Boolean=false) {
    val identity get() = format + "\u0000" + contentIdentity
    val contentIdentity by lazy(LazyThreadSafetyMode.PUBLICATION) {if(hex.isNotEmpty())hex.lowercase(Locale.ROOT) else {val bytes=text.toByteArray(Charsets.UTF_8);val digits="0123456789abcdef";String(CharArray(bytes.size*2){i->val b=bytes[i/2].toInt() and 255;digits[if(i%2==0)b ushr 4 else b and 15]})}}
}
data class Report(val type: String, val risk: Risk, val findings: List<Finding> = emptyList(), val fields: List<Pair<String,String>> = emptyList(), val url: String? = null, val host: String? = null, val domain: String? = null, val cleaned: String? = null, val sensitive: Boolean = false, val actionAllowed: Boolean = false)

class PublicSuffix(lines: Sequence<String>) {
    private val regular = HashSet<String>()
    private val wild = HashSet<String>()
    private val exceptions = HashSet<String>()
    private var regularHashes:HashThreats?=null
    private var wildcardHashes:HashThreats?=null
    private var exceptionHashes:HashThreats?=null
    init { lines.forEach { raw ->
        val line = raw.trim()
        if (line.isNotEmpty() && !line.startsWith("//")) runCatching {
            when {
                line.startsWith("!") -> exceptions.add(ascii(line.substring(1)))
                line.startsWith("*.") -> wild.add(ascii(line.substring(2)))
                else -> regular.add(ascii(line))
            }
        }
    } }
    constructor(bytes:ByteArray):this(emptySequence()) {
        val input=java.io.DataInputStream(java.io.ByteArrayInputStream(bytes));require(input.readUTF()=="TQPS1")
        fun group():HashThreats{val n=input.readInt();require(n in 0..30000&&n*16<=input.available());return HashThreats(ByteArray(n*16).also{input.readFully(it)})}
        regularHashes=group();wildcardHashes=group();exceptionHashes=group();require(input.available()==0)
    }
    fun registrable(host: String): String {
        val labels = host.split('.')
        if (labels.size < 2) return host
        var suffixLength = 1
        for (i in labels.indices) {
            val part = labels.drop(i).joinToString(".")
            val count = labels.size - i
            if (part in exceptions || exceptionHashes?.contains(part)==true) { suffixLength = count - 1; break }
            if (part in regular || regularHashes?.contains(part)==true) suffixLength = maxOf(suffixLength, count)
            if (i > 0 && (part in wild || wildcardHashes?.contains(part)==true)) suffixLength = maxOf(suffixLength, count + 1)
        }
        return labels.takeLast(minOf(labels.size, suffixLength + 1)).joinToString(".")
    }
    companion object { fun ascii(value: String): String {
        val name=value.trimEnd('.')
        val out=runCatching{val idna=android.icu.text.IDNA.getUTS46Instance(android.icu.text.IDNA.USE_STD3_RULES or android.icu.text.IDNA.NONTRANSITIONAL_TO_ASCII or android.icu.text.IDNA.CHECK_BIDI or android.icu.text.IDNA.CHECK_CONTEXTJ);val info=android.icu.text.IDNA.Info();val dest=StringBuilder();idna.nameToASCII(name,dest,info);require(!info.hasErrors()){ "Invalid domain" };dest.toString()}.getOrElse { e->if(e is IllegalArgumentException)throw e;IDN.toASCII(name, IDN.USE_STD3_ASCII_RULES or IDN.ALLOW_UNASSIGNED) }
        return out.lowercase(Locale.ROOT)
    } }
}

class HashThreats(private val hashes: ByteArray) {
    val count get() = hashes.size / 16
    fun contains(domain: String): Boolean {
        if (hashes.size % 16 != 0) return false
        val digest = MessageDigest.getInstance("SHA-256").digest(domain.toByteArray(StandardCharsets.UTF_8))
        var left = 0; var right = count - 1
        while (left <= right) {
            val mid = (left + right) ushr 1
            var cmp = 0
            for (i in 0 until 16) { cmp = (hashes[mid * 16 + i].toInt() and 255) - (digest[i].toInt() and 255); if (cmp != 0) break }
            if (cmp == 0) return true
            if (cmp < 0) left = mid + 1 else right = mid - 1
        }
        return false
    }
    fun matches(host: String, minimumDomain: String=host): Boolean = host.split('.').let { labels -> (0..(labels.size-minimumDomain.split('.').size).coerceAtLeast(0)).any { contains(labels.drop(it).joinToString(".")) } }
}

class Inspector(private val suffix: PublicSuffix, private val threatAvailable: () -> Boolean = { true }, private val threatMatch: (String) -> Boolean = { false }) {
    private val shorteners = setOf("bit.ly", "t.co", "tinyurl.com", "ow.ly", "is.gd", "cutt.ly", "goo.gl", "rebrand.ly", "shorturl.at", "buff.ly", "rb.gy", "lnkd.in", "amzn.to", "tiny.cc", "s.id", "linktr.ee")
    private val tracking = setOf("fbclid", "gclid", "dclid", "msclkid", "igshid", "mc_cid", "mc_eid", "yclid", "ttclid", "gbraid", "wbraid", "_hsenc", "_hsmi", "mkt_tok", "vero_id", "ref_src")
    private val brands = mapOf("paypal" to setOf("paypal.com"), "royalmail" to setOf("royalmail.com"), "dhl" to setOf("dhl.com", "dhl.co.uk"), "evri" to setOf("evri.com"), "amazon" to setOf("amazon.com", "amazon.co.uk"), "microsoft" to setOf("microsoft.com", "live.com", "office.com", "microsoftonline.com"), "apple" to setOf("apple.com", "icloud.com"), "barclays" to setOf("barclays.co.uk", "barclays.com"), "natwest" to setOf("natwest.com"), "lloydsbank" to setOf("lloydsbank.com"), "hsbc" to setOf("hsbc.co.uk", "hsbc.com"), "govuk" to setOf("gov.uk"), "google" to setOf("google.com", "google.co.uk"), "whatsapp" to setOf("whatsapp.com"))
    private val lookalikeDigits = mapOf('0' to 'o', '3' to 'e', '4' to 'a', '5' to 's', '6' to 'b', '7' to 't', '8' to 'b', '9' to 'g', '@' to 'a', '$' to 's')
    internal fun lookalikeSkeletons(value: String): Set<String> {
        if (value.none { it.isDigit() || it == '@' || it == '$' } && !value.contains("rn") && !value.contains("vv")) return emptySet()
        val base = buildString { value.forEach { append(lookalikeDigits[it] ?: it) } }.replace("rn", "m").replace("vv", "w")
        return setOf(base.replace('1', 'l'), base.replace('1', 'i')).filter { it != value }.toSet()
    }
    private val secretKeys = setOf("password", "passwd", "secret", "token", "access_token", "refresh_token", "api_key", "apikey", "session", "auth", "otp", "code", "key")
    private fun decode(s: String) = runCatching { URLDecoder.decode(s.replace("+","%2B"), "UTF-8") }.getOrDefault(s)
    private fun query(s: String?): List<Pair<String,String>> = s.orEmpty().split('&').filter { it.isNotEmpty() }.map { decode(it.substringBefore('=')) to decode(it.substringAfter('=', "")) }
    private fun maskFields(fields: List<Pair<String,String>>) = fields.any { it.first.lowercase(Locale.ROOT) in secretKeys }
    fun inspect(scan: Scan, blocked: Set<String> = emptySet(), trusted: Set<String> = emptySet()): Report {
        if(scan.binary)return Report("Binary barcode data",Risk.UNKNOWN,listOf(Finding("Non-text payload","This symbol contains binary or mixed data. Inspect the exact hexadecimal bytes; no embedded action is available.")),fields=listOf("Raw byte count" to (scan.hex.length/2).toString()),sensitive=true)
        val raw = scan.text
        val s = raw.trim()
        val lower = s.lowercase(Locale.ROOT)
        if (lower.startsWith("wifi:")) {
            val fields = escapedFields(s.substring(5)).map { (key, value) -> (when(key.uppercase(Locale.ROOT)) {"S" -> "Network"; "T" -> "Security"; "P" -> "Password"; "H" -> "Hidden network"; else -> key }) to value }
            return Report("Wi-Fi credentials", Risk.UNKNOWN, fields = fields, sensitive = true)
        }
        if (lower.startsWith("otpauth:") || lower.startsWith("otpauth-migration:")) {
            val u = runCatching { URI(s) }.getOrNull()
            return Report("Authentication setup", Risk.CAUTION, listOf(Finding("Authentication secret", "Anyone with this code may be able to generate your verification codes. Keep it private.")), listOf("Account" to decode(u?.rawPath.orEmpty().trimStart('/')), "Method" to (u?.host ?: "Migration")) + query(u?.rawQuery), sensitive = true)
        }
        if (lower.startsWith("begin:vcard") || lower.startsWith("mecard:")) return Report("Contact", Risk.UNKNOWN, fields = if (lower.startsWith("mecard:")) escapedFields(s.substringAfter(':')) else cardFields(s), sensitive = true)
        if (lower.startsWith("begin:vevent") || lower.startsWith("begin:vcalendar")) return Report("Calendar event", Risk.UNKNOWN, fields = cardFields(s), sensitive = true)
        if (lower.startsWith("matmsg:")) return Report("Email", Risk.UNKNOWN, fields=escapedFields(s.substringAfter(':')).map{(k,v)->(when(k.uppercase(Locale.ROOT)){"TO"->"Recipient";"SUB"->"Subject";"BODY"->"Message";else->k}) to v},sensitive=true)
        if (lower.startsWith("mailto:")) return Report("Email", Risk.UNKNOWN, fields = listOf("Recipient" to decode(s.substringAfter(':').substringBefore('?'))) + query(s.substringAfter('?', "")), sensitive = true)
        if (lower.startsWith("tel:")) return Report("Telephone",Risk.UNKNOWN,fields=listOf("Number" to decode(s.substringAfter(':'))),sensitive=true)
        if (lower.startsWith("smsto:")) {val body=s.substringAfter(':');return Report("SMS",Risk.UNKNOWN,fields=listOf("Number" to body.substringBefore(':'),"Message" to body.substringAfter(':',"")),sensitive=true)}
        if (lower.startsWith("sms:")) return Report("SMS",Risk.UNKNOWN,fields=listOf("Number" to decode(s.substringAfter(':').substringBefore('?')))+query(s.substringAfter('?',"")),sensitive=true)
        if (lower.startsWith("geo:")) {val coordinate=ContentRules.geo(s);return Report("Location",if(coordinate.valid)Risk.UNKNOWN else Risk.CAUTION,if(coordinate.valid)emptyList()else listOf(Finding("Invalid coordinates",coordinate.reason)),fields=listOf("Coordinates" to coordinate.coordinates,"Coordinate validation" to if(coordinate.valid)"Valid"else "Invalid") + query(s.substringAfter('?', "")),sensitive=true)}
        val crypto = listOf("bitcoin", "ethereum", "litecoin", "monero", "solana", "bitcoincash", "lightning", "dogecoin")
        if (crypto.any { lower.startsWith("$it:") } || s.matches(Regex("(?i)(bc1[ac-hj-np-z02-9]{11,90}|0x[0-9a-f]{40})")) || base58Address(s)) {
            return Report("Cryptocurrency payment", Risk.CAUTION, listOf(Finding("Payment request", "Verify the recipient, blockchain network and amount independently. Transfers may be irreversible.")), listOf("Network" to (s.substringBefore(':').takeIf { ':' in s } ?: "Unspecified"), "Address" to s.substringAfter(':').substringBefore('?')) + query(s.substringAfter('?', "")), sensitive = true)
        }
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("www.") || ContentRules.bareDomain(s)) return urlReport(raw, blocked, trusted)
        if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(s)) return Report("Application link", Risk.CAUTION, listOf(Finding("Unrecognised or non-web action", "Torus QR Pro will not execute application links or other embedded actions.")), fields = listOf("Scheme" to s.substringBefore(':')),sensitive=true)
        if(scan.format=="ITF"&&s.length!=14)return Report("Barcode data",Risk.UNKNOWN,fields=listOf("Format" to "ITF","Data" to s),sensitive=true)
        if (scan.format in setOf("EAN_13", "EAN_8", "UPC_A", "UPC_E", "ITF") && s.all(Char::isDigit)) {
            val isbn = s.length == 13 && (s.startsWith("978") || (s.startsWith("979")&&!s.startsWith("9790")))
            val valid = if(scan.format == "UPC_E" && s.length == 8) upceValid(s) else gtinCheck(s)
            return Report(if(isbn) "ISBN-13" else "Product code", Risk.UNKNOWN, fields = listOf("Number" to s, "Check digit" to if(valid) "Valid" else "Invalid or not applicable", "Format" to scan.format))
        }
        val isbn=s.replace("-","").replace(" ","").uppercase(Locale.ROOT)
        if(isbn.length==10&&isbn.take(9).all(Char::isDigit)&&isbn.last() in "0123456789X"&&(isbn.take(9).mapIndexed{n,ch->ch.digitToInt()*(10-n)}.sum()+(if(isbn.last()=='X')10 else isbn.last().digitToInt()))%11==0)return Report("ISBN-10",Risk.UNKNOWN,fields=listOf("ISBN" to isbn,"Check digit" to "Valid"))
        if(isbn.length==13&&(isbn.startsWith("978")||(isbn.startsWith("979")&&!isbn.startsWith("9790")))&&gtinCheck(isbn))return Report("ISBN-13",Risk.UNKNOWN,fields=listOf("ISBN" to isbn,"Check digit" to "Valid"))
        if (s.contains('@') && s.matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))) return Report("Email address", Risk.UNKNOWN, sensitive = true, fields = listOf("Address" to s))
        if (s.matches(Regex("[+]?\\d[0-9() .-]{6,20}"))) return Report("Telephone / numeric text", Risk.UNKNOWN, sensitive = true)
        return Report(if(scan.format == "TEXT" || scan.format.contains("QR")) "Plain text" else "Barcode data", Risk.UNKNOWN, findings=listOf(Finding("Unclassified content","Arbitrary text may contain private information. It is not retained automatically.")),sensitive=true)
    }
    private fun urlReport(raw: String, blocked: Set<String>, trusted: Set<String>): Report {
        val findings = mutableListOf<Finding>()
        val text = raw.trim()
        val explicit = text.startsWith("http://", true) || text.startsWith("https://", true)
        val value = if (explicit) text else "https://$text"
        if (!explicit) findings += Finding("No explicit protocol", "HTTPS is suggested, but the original text does not specify a protocol.")
        if (text != raw || raw.any { Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt() } || '\\' in text) findings += Finding("Unusual formatting", "The value contains whitespace, control characters or ambiguous separators.", true)
        val uri = runCatching { URI(value) }.getOrNull()
        if (uri == null || uri.isOpaque || uri.rawAuthority.isNullOrBlank()) return Report("Website URL", Risk.HIGH, findings + Finding("Invalid URL", "The destination cannot be interpreted unambiguously.", true), sensitive = true)
        val authority = uri.rawAuthority!!
        val authHost = authority.substringAfterLast('@')
        val isIpv6 = authHost.startsWith('[')
        val rawHost = if(isIpv6) authHost.substringBefore(']') + "]" else authHost.substringBefore(':')
        val portPart=authHost.removePrefix(rawHost)
        val invalidPort=portPart.isNotEmpty()&&(!portPart.startsWith(':')||portPart.substring(1).toIntOrNull()?.let{it in 1..65535}!=true)
        val host = runCatching { if(isIpv6) rawHost.lowercase(Locale.ROOT) else PublicSuffix.ascii(rawHost) }.getOrNull()
        if (host.isNullOrBlank() || '%' in rawHost || invalidPort || (!isIpv6 && authHost.count { it == ':' } > 1)) return Report("Website URL", Risk.HIGH, findings + Finding("Ambiguous host", "The actual website host cannot be safely determined.", true), sensitive = true)
        val ip = isIpv6 || host.matches(Regex("[0-9.]+")) || host.matches(Regex("(?i)0x[0-9a-f]+"))
        val address=if(ip)numericAddress(host)else null
        if(ip&&address==null)return Report("Website URL",Risk.HIGH,findings+Finding("Invalid numeric destination","The address cannot be validated as an ordinary IP address.",true),sensitive=true)
        val domain = if(ip) host else suffix.registrable(host)
        val unicode = if(isIpv6) host else IDN.toUnicode(host)
        val scheme = uri.scheme.lowercase(Locale.ROOT)
        val parameters = query(uri.rawQuery)
        val sensitive = '@' in authority || maskFields(parameters) || !uri.rawFragment.isNullOrEmpty() || Regex("(?i)(password|passphrase|secret|token|key|session|auth|otp)").containsMatchIn(uri.rawPath.orEmpty())
        if (scheme == "http") findings += Finding("Unencrypted HTTP", "Information may travel without transport encryption.")
        if ('@' in authority) findings += Finding("Embedded credentials", "The destination is after the credential separator. Review the highlighted host.", true)
        if (ip) findings += Finding("Numeric host", "The destination uses a numeric address, not a recognisable website name.")
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".lan") || (address!=null&&specialAddress(address))) findings += Finding("Local network destination", "This address belongs to a local, reserved or special-use network. Do not assume it is a public website.")
        if (rawHost.any { it.code > 127 } || host.split('.').any { it.startsWith("xn--") }) findings += Finding("Internationalised domain", "The domain contains non-ASCII characters. Check the displayed ASCII and Unicode representations.")
        if (host.split('.').size >= 5) findings += Finding("Numerous subdomains", "The address includes several subdomains. Check which organisation controls the main domain.")
        if (domain in shorteners) findings += Finding("Shortened or redirecting link", "The final destination cannot be determined without contacting the service.")
        if (host in blocked || host.split('.').indices.any { i -> host.split('.').drop(i).joinToString(".") in blocked }) findings += Finding("Blocked domain", "Matched your local blocked-domain list.", true)
        if (!threatAvailable()) findings += Finding("Threat database unavailable", "The local reputation check could not be completed. Treat this assessment as incomplete.")
        else if (threatMatch(host)) findings += Finding("Threat database match", "This host or a parent domain is flagged in the local phishing dataset. Entries may be stale or erroneous.", true)
        if (trusted.any{host==it||host.endsWith(".$it")}) findings += Finding("Trusted list match", "Listed in your trusted domains. This does not override warnings.")
        val readable=IDN.toUnicode(domain.substringBefore('.'));val normalized = java.text.Normalizer.normalize(readable,java.text.Normalizer.Form.NFKD).replace(Regex("\\p{M}+"),"").replace("-", "").lowercase(Locale.ROOT)
        val compactHost = host.replace("-", "")
        val hostSkeletons = lookalikeSkeletons(compactHost)
        val labelSkeletons = lookalikeSkeletons(normalized)
        for ((brand, official) in brands) {
            if (official.none { host == it || host.endsWith(".$it") }) {
                if (compactHost.contains(brand) || (normalized.length >= 5 && distance(normalized, brand) <= 1)) {
                    findings += Finding("Possible brand lookalike", "This host resembles a commonly impersonated organisation but is not one of its listed domains.")
                    break
                }
                if (hostSkeletons.any { it.contains(brand) } || (normalized.length >= 5 && labelSkeletons.any { distance(it, brand) <= 1 })) {
                    findings += Finding("Possible brand lookalike", "This host spells a commonly impersonated name with look-alike characters, such as 1 for l or 0 for o, and is not one of its listed domains.")
                    break
                }
            }
        }
        val path = decode(uri.rawPath.orEmpty()).lowercase(Locale.ROOT)
        val extension = path.substringAfterLast('/').substringAfterLast('.', "")
        if (extension in setOf("apk", "apks", "xapk", "exe", "msi", "bat", "cmd", "sh", "scr", "jar", "ps1", "dmg", "pkg", "vbs")) findings += Finding("Executable download", "The path suggests an application or executable file. Do not install untrusted files.", true)
        else if (extension in setOf("zip", "rar", "7z", "iso", "pdf", "docm", "xlsm", "js", "docx", "xlsx")) findings += Finding("Potential file download", "The path suggests a document or archive. Its actual content cannot be verified offline.")
        if (sensitive) findings += Finding("Sensitive parameters", "This URL may contain credentials, tokens or other private information. Avoid sharing it.")
        if (value.length > 2048) findings += Finding("Unusually long URL", "The address is lengthy and may be difficult to review.")
        if (uri.port != -1 && uri.port != 80 && uri.port != 443) findings += Finding("Non-standard port", "The website specifies an uncommon network port.")
        val kept = uri.rawQuery?.split('&')?.filterNot { part -> val key = decode(part.substringBefore('=')).lowercase(Locale.ROOT); key.startsWith("utm_") || key in tracking }
        val cleaned = if (uri.rawQuery != null && kept != null && kept.size != uri.rawQuery.split('&').size) {
            findings += Finding("Tracking parameters", "Common campaign or tracking parameters can be removed. The cleaned address may behave differently.")
            value.substringBefore('#').substringBefore('?') + (if(kept.isEmpty()) "" else "?${kept.joinToString("&")}") + (uri.rawFragment?.let { "#$it" } ?: "")
        } else null
        val risk = if (findings.any { it.high }) Risk.HIGH else if (findings.any { it.title != "Trusted list match" }) Risk.CAUTION else Risk.CLEAR
        val permitted=(scheme == "https" || scheme == "http")&&'@' !in authority&&findings.none{it.title=="Unusual formatting"}
        return Report("Website URL", risk, findings, listOf("Protocol" to scheme.uppercase(Locale.ROOT), "Actual domain" to domain, "Full host" to host, "Unicode host" to unicode, "Path" to uri.rawPath.orEmpty(), "Fragment" to uri.rawFragment.orEmpty()) + parameters, value, host, domain, cleaned, sensitive, permitted)
    }
    companion object {
        fun escapedFields(raw: String): List<Pair<String,String>> {
            val out = mutableListOf<Pair<String,String>>(); val field = StringBuilder(); var escaped = false
            fun add() { val key = field.toString().substringBefore(':'); if (':' in field) out += key to field.toString().substringAfter(':'); field.setLength(0) }
            raw.forEach { c -> if(escaped) { field.append(c); escaped = false } else if(c == '\\') escaped = true else if(c == ';') add() else field.append(c) }
            if(escaped) field.append('\\'); add(); return out
        }
        fun cardFields(s: String) = s.replace(Regex("\\r?\\n[ \\t]"), "").lines().filter { ':' in it && !it.startsWith("BEGIN:",true) && !it.startsWith("END:",true) }.map { it.substringBefore(':').substringBefore(';') to it.substringAfter(':').replace(Regex("\\\\([nN,;\\\\])")){m->if(m.groupValues[1].equals("n",true))"\n"else m.groupValues[1]} }
        private fun numericAddress(host:String):java.net.InetAddress? = runCatching {
            val s=host.removePrefix("[").removeSuffix("]")
            if(':' in s){require(s.matches(Regex("[0-9A-Fa-f:.]+")));java.net.InetAddress.getByName(s)}else{val parts=s.split('.');require(parts.size==4&&parts.all{it.isNotEmpty()&&it.length<=3&&it.all(Char::isDigit)&&it.toIntOrNull()?.let{n->n in 0..255}==true});java.net.InetAddress.getByAddress(parts.map{it.toInt().toByte()}.toByteArray())}
        }.getOrNull()
        private fun specialAddress(a:java.net.InetAddress):Boolean {if(a.isAnyLocalAddress||a.isLoopbackAddress||a.isLinkLocalAddress||a.isSiteLocalAddress||a.isMulticastAddress)return true;val b=a.address.map{it.toInt()and 255};return if(b.size==4)b[0]==0||b[0]>=224||(b[0]==100&&b[1] in 64..127)||(b[0]==198&&b[1] in 18..19)||(b[0]==192&&b[1]==0)||(b[0]==198&&b[1]==51&&b[2]==100)||(b[0]==203&&b[1]==0&&b[2]==113) else b[0] in 252..253 }
        fun gtinCheck(s: String): Boolean { if(s.length !in setOf(8,12,13,14) || !s.all(Char::isDigit)) return false; return (s.dropLast(1).reversed().mapIndexed { i,c -> c.digitToInt() * if(i % 2 == 0) 3 else 1 }.sum() + s.last().digitToInt()) % 10 == 0 }
        fun upceValid(s: String): Boolean {
            if(s.length != 8 || s[0] !in "01" || !s.all(Char::isDigit)) return false
            val a=s[1];val b=s[2];val c=s[3];val d=s[4];val e=s[5];val f=s[6]
            val body = when(f) { '0','1','2' -> "$a$b${f}0000$c$d$e"; '3' -> "$a$b${c}00000$d$e"; '4' -> "$a$b$c${d}00000$e"; else -> "$a$b$c$d${e}0000$f" }
            return gtinCheck("${s[0]}$body${s[7]}")
        }
        private fun base58Address(value:String):Boolean {
            if(value.length !in 26..35 || value.first() !in "13LMDA9")return false
            val alphabet="123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
            if(value.any{it !in alphabet})return false
            var n=java.math.BigInteger.ZERO;val base=java.math.BigInteger.valueOf(58)
            value.forEach{n=n.multiply(base).add(java.math.BigInteger.valueOf(alphabet.indexOf(it).toLong()))}
            val raw=n.toByteArray().let{if(it.size>1&&it[0]==0.toByte())it.copyOfRange(1,it.size)else it};val bytes=ByteArray(value.takeWhile{it=='1'}.length)+raw
            if(bytes.size!=25||((bytes[0].toInt() and 255) !in setOf(0,5,30,22,48,50)))return false
            val md=MessageDigest.getInstance("SHA-256");val check=md.digest(md.digest(bytes.copyOfRange(0,21))).copyOf(4)
            return check.contentEquals(bytes.copyOfRange(21,25))
        }
        private fun distance(a: String, b: String): Int { if(kotlin.math.abs(a.length-b.length)>1) return 2; var prev = IntArray(b.length+1){it}; for(i in a.indices) { val curr = IntArray(b.length+1); curr[0]=i+1; for(j in b.indices) curr[j+1]=minOf(curr[j]+1,prev[j+1]+1,prev[j]+if(a[i]==b[j]) 0 else 1); prev=curr }; return prev.last() }
    }
}
