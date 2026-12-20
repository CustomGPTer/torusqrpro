// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest

class InspectorTest {
    private val suffix=PublicSuffix(sequenceOf("com","uk","co.uk","test","*.kawasaki.jp","!city.kawasaki.jp","jp","github.io"))
    private val i=Inspector(suffix){it=="listed.example.test"}
    private fun report(s:String)=i.inspect(Scan(s))
    @Test fun clearMeansNoIndicators(){assertEquals(Risk.CLEAR,report("https://example.com/").risk);assertTrue(Risk.CLEAR.subtitle.contains("not a guarantee"))}
    @Test fun publicSuffix(){assertEquals("example.co.uk",suffix.registrable("www.example.co.uk"));assertEquals("city.kawasaki.jp",suffix.registrable("a.city.kawasaki.jp"));assertEquals("b.a.kawasaki.jp",suffix.registrable("b.a.kawasaki.jp"));assertEquals("person.github.io",suffix.registrable("www.person.github.io"))}
    @Test fun actualDomain(){val r=report("https://paypal.example.test/");assertEquals("example.test",r.domain);assertEquals("paypal.example.test",r.host);assertEquals(Risk.CAUTION,r.risk)}
    @Test fun embeddedCredentials(){val r=report("https://example.com@other.example.test/");assertEquals("example.test",r.domain);assertEquals(Risk.HIGH,r.risk);assertFalse(r.actionAllowed);assertTrue(r.sensitive)}
    @Test fun malformedPorts(){val r=report("https://example.test:abc/path");assertEquals(Risk.HIGH,r.risk);assertFalse(r.actionAllowed)}
    @Test fun insecure(){assertEquals(Risk.CAUTION,report("http://example.test/").risk)}
    @Test fun unusualFormatting(){val r=report(" https://example.test/");assertEquals(Risk.HIGH,r.risk);assertFalse(r.actionAllowed)}
    @Test fun shortener(){assertTrue(report("https://bit.ly/sample").findings.any{it.title.contains("Shortened")})}
    @Test fun encodedDomain(){assertTrue(report("https://xn--bcher-kva.example.test/").findings.any{it.title.contains("Internationalised")})}
    @Test fun unicodeDomain(){val r=report("https://bücher.example.test/");assertEquals("xn--bcher-kva.example.test",r.host)}
    @Test fun knownLocalMatch(){assertEquals(Risk.HIGH,report("https://listed.example.test/").risk)}
    @Test fun customBlocked(){val r=i.inspect(Scan("https://a.example.test/"),setOf("example.test"));assertEquals(Risk.HIGH,r.risk)}
    @Test fun trustDoesNotOverride(){val r=i.inspect(Scan("http://example.test/application.apk"),trusted=setOf("example.test"));assertEquals(Risk.HIGH,r.risk)}
    @Test fun cleanParameters(){val r=report("https://example.test/p?utm_source=x&item=12&gclid=y#frag");assertEquals("https://example.test/p?item=12#frag",r.cleaned)}
    @Test fun preserveEncoding(){assertEquals("https://example.test/p?a=%2F%26#fragment",report("https://example.test/p?a=%2F%26&utm_medium=x#fragment").cleaned)}
    @Test fun explicitPermissions(){assertFalse(report("custom:sample").actionAllowed);assertFalse(report("WIFI:T:WPA;S:Example;P:pass;;").actionAllowed)}
    @Test fun wifiEscapes(){val r=report("WIFI:T:WPA;S:Example\\; Network;P:a\\:b\\;c;;");assertEquals("Example; Network",r.fields.first{it.first=="Network"}.second);assertEquals("a:b;c",r.fields.first{it.first=="Password"}.second);assertTrue(r.sensitive)}
    @Test fun otpSensitive(){val r=report("otpauth://totp/Example?secret=JBSWY3DPEHPK3PXP");assertEquals("Authentication setup",r.type);assertTrue(r.sensitive);assertFalse(r.actionAllowed)}
    @Test fun querySecret(){assertTrue(report("https://example.test/?access_token=example").sensitive)}
    @Test fun vcardsAndCalendar(){assertEquals("Contact",report("BEGIN:VCARD\r\nFN:Sample\r\nEND:VCARD").type);assertEquals("Calendar event",report("BEGIN:VCALENDAR\nSUMMARY:Meeting\nEND:VCALENDAR").type)}
    @Test fun cryptoWarning(){assertEquals(Risk.CAUTION,report("bitcoin:example?amount=0.01").risk)}
    @Test fun isbn10(){assertEquals("ISBN-10",report("0-306-40615-2").type)}
    @Test fun smsAndMatmsg(){assertEquals("Example message",report("SMSTO:0123456789:Example message").fields.last().second);assertEquals("person@example.test",report("MATMSG:TO:person@example.test;SUB:Example;BODY:Message;;").fields.first().second)}
    @Test fun bareUrlWithQuery(){assertEquals("example.test",report("example.test?item=1").domain)}
    @Test fun gtin(){assertTrue(Inspector.gtinCheck("9780306406157"));assertFalse(Inspector.gtinCheck("9780306406158"));assertTrue(Inspector.gtinCheck("4006381333931"));assertEquals("ISBN-13",i.inspect(Scan("9780306406157","EAN_13")).type)}
    @Test fun localIp(){assertTrue(report("https://192.168.1.1/").findings.any{it.title.contains("Local network")})}
    @Test fun missingThreatDatasetIsNotClear(){val r=Inspector(suffix,threatAvailable={false}).inspect(Scan("https://example.test/"));assertEquals(Risk.CAUTION,r.risk);assertTrue(r.findings.any{it.title=="Threat database unavailable"})}
    @Test fun plusAddressIsPreserved(){val r=report("mailto:person+label@example.test?subject=Hello");assertEquals("person+label@example.test",r.fields.first().second)}
    @Test fun escapedContactName(){val r=report("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Jackson\\, Jonathan\r\nEND:VCARD");assertEquals("Jackson, Jonathan",r.fields.first{it.first=="FN"}.second)}
    @Test fun exactTrustedHostMatches(){val r=i.inspect(Scan("https://portal.example.test/"),trusted=setOf("portal.example.test"));assertTrue(r.findings.any{it.title=="Trusted list match"})}
    @Test fun unclassifiedTextNotAutomaticallyRetained(){assertTrue(report("Ordinary note").sensitive)}
    @Test fun locationIsPrivateAndValidated(){val valid=report("geo:51.5,-0.1");assertTrue(valid.sensitive);assertEquals("Valid",valid.fields.first{it.first=="Coordinate validation"}.second);assertEquals(Risk.CAUTION,report("geo:100,0").risk)}
    @Test fun rawIdentityDistinguishesBytes(){assertNotEquals(Scan("same","QR_CODE","01").identity,Scan("same","QR_CODE","02").identity)}
    @Test fun hashSearch(){val domains=listOf("one.test","two.test","three.test");val bytes=domains.map{MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).copyOf(16)}.sortedWith{a,b->java.util.Arrays.compareUnsigned(a,b)}.fold(byteArrayOf()){acc,arr->acc+arr};val h=HashThreats(bytes);domains.forEach{assertTrue(h.contains(it))};assertFalse(h.contains("no.test"));assertTrue(h.matches("a.one.test","one.test"));assertFalse(h.matches("a.one.test","a.one.test"))}
}
