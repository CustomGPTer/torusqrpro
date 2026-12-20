// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.security.Signature
import java.security.cert.CertificateFactory

class AssetTest {
    private val dir=File("src/main/assets")
    @Test fun suffixSnapshot(){val s=PublicSuffix(File(dir,"public_suffix.tqps").readBytes());assertEquals("example.co.uk",s.registrable("sub.example.co.uk"));assertEquals("person.github.io",s.registrable("blog.person.github.io"));assertEquals("city.kawasaki.jp",s.registrable("a.city.kawasaki.jp"))}
    @Test fun signedThreatDatabase(){val bytes=File(dir,"threat.tqdb").readBytes();val stream=DataInputStream(ByteArrayInputStream(bytes));val size=stream.readInt();val payload=ByteArray(size).also{stream.readFully(it)};val length=stream.readInt();val signature=ByteArray(length).also{stream.readFully(it)};assertEquals(0,stream.available());val cert=File(dir,"threat-cert.der").inputStream().use{CertificateFactory.getInstance("X.509").generateCertificate(it)};val verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(cert);verifier.update(payload);assertTrue(verifier.verify(signature));val d=DataInputStream(ByteArrayInputStream(payload));assertEquals("TQDB2",d.readUTF());assertEquals("2026-12-07",d.readUTF());assertTrue(d.readUTF().contains("Phishing.Database"));assertEquals(1L,d.readLong());val n=d.readInt();assertEquals(392360,n);assertEquals(n*16,d.available())}
}
