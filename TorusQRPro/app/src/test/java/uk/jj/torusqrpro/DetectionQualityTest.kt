// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import org.junit.Assert.*
import org.junit.Test

class DetectionQualityTest {
    @Test fun controlledBenignAndListMatchCorpus(){
        val suffix=PublicSuffix(sequenceOf("test","com","org","net","co.uk"))
        val marked=(1..20).map{"listed-$it.example.test"}.toSet()
        val inspector=Inspector(suffix,threatAvailable={true}){it in marked}
        val ordinary=(1..20).map{"https://docs-$it.example.test/guide?page=2"}
        val warning=marked.map{"https://$it/"}
        val falseWarnings=ordinary.count{inspector.inspect(Scan(it)).risk!=Risk.CLEAR}
        val missed=warning.count{inspector.inspect(Scan(it)).risk!=Risk.HIGH}
        assertEquals("Unexpected warning on controlled ordinary web corpus",0,falseWarnings)
        assertEquals("Missed synthetic local-list entries",0,missed)
    }
    @Test fun lookAlikeCharacterBrandsAreFlagged(){
        val inspector=Inspector(PublicSuffix(sequenceOf("com","co.uk","uk","net")),threatAvailable={true}){false}
        fun lookalike(u:String)=inspector.inspect(Scan(u)).findings.any{it.title=="Possible brand lookalike"}
        listOf("https://paypa1-secure-login.com/","https://www.g00gle-account.com/","https://amaz0n-orders.co.uk/","https://r0yalmail-redelivery.com/","https://rnicrosoft-support.com/","https://app1e-id.net/","https://h5bc-alerts.co.uk/").forEach{ assertTrue(it,lookalike(it)) }
        listOf("https://www.paypal.com/","https://accounts.google.com/","https://www.royalmail.com/track","https://shop123.example.com/","https://web2.learnmore.co.uk/","https://room101.co.uk/","https://site-4u.net/").forEach{ assertFalse(it,lookalike(it)) }
    }
}
