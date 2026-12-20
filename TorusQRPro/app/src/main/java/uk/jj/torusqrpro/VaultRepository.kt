// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.atomic.AtomicLong

/** One durable history owner per application storage directory, even across Activity recreation. */
internal class VaultRepository(context:Context){
    val mutex=Mutex()
    val revision=AtomicLong()
    val vault by lazy{Vault(context.applicationContext)}
    companion object {
        private val repositories=mutableMapOf<String,VaultRepository>()
        @Synchronized fun get(context:Context)=repositories.getOrPut(context.filesDir.absolutePath){VaultRepository(context.applicationContext)}
    }
}

internal enum class VaultProblem(val detail:String,val replaceable:Boolean=false){
    NONE(""), AUTHENTICATION("Device authentication is required. Unlock again; records remain encrypted."),
    STORAGE("History storage could not be read. Retry before replacing the vault."),
    KEY_LOST("Android's history key is unavailable. The encrypted file is preserved; restore a verified backup or explicitly erase it.",true),
    DAMAGED("The encrypted history could not be validated. Restore a verified backup or explicitly erase it.",true),
    UNKNOWN("History is temporarily unavailable. Retry opening the vault; existing data is preserved.");
    companion object {fun classify(error:Throwable):VaultProblem{val causes=generateSequence(error){it.cause}.take(12).toList();return when{
        causes.any{it is VaultMaintenanceException}->STORAGE
        causes.any{it is android.security.keystore.UserNotAuthenticatedException}->AUTHENTICATION
        causes.any{it is android.security.keystore.KeyPermanentlyInvalidatedException||it is MissingVaultKey}->KEY_LOST
        causes.any{it is javax.crypto.AEADBadTagException||it is org.json.JSONException||it is java.nio.charset.CharacterCodingException||it is IllegalArgumentException}->DAMAGED
        causes.any{it is java.io.IOException}->STORAGE
        else->UNKNOWN
    }}}
}
internal class MissingVaultKey:IllegalStateException("Vault encryption key unavailable")
internal class VaultMaintenanceException(cause:Throwable):java.io.IOException("Vault maintenance failed; existing file retained",cause)
