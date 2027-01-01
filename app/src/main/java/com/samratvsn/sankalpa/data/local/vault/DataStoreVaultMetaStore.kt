package com.samratvsn.sankalpa.data.local.vault

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.samratvsn.sankalpa.core.crypto.EncryptedBlob
import com.samratvsn.sankalpa.core.crypto.VaultMeta
import com.samratvsn.sankalpa.core.crypto.VaultMetaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.vaultMetaDataStore: DataStore<Preferences> by preferencesDataStore(name = "vault_meta")

/**
 * Persists non-secret KDF metadata (salt, iterations, versions, verifier blob) in DataStore `vault_meta`.
 * Never stores the derived key or passphrase.
 */
@Singleton
class DataStoreVaultMetaStore @Inject constructor(
    @ApplicationContext context: Context,
) : VaultMetaStore {

    private val context: Context = context

    override suspend fun read(): VaultMeta? {
        val prefs = context.vaultMetaDataStore.data.first()
        val salt = prefs[KEY_SALT]?.let(::decode) ?: return null
        val iv = prefs[KEY_VERIFIER_IV]?.let(::decode) ?: return null
        val ciphertext = prefs[KEY_VERIFIER_CT]?.let(::decode) ?: return null
        return VaultMeta(
            salt = salt,
            iterations = prefs[KEY_ITERATIONS] ?: return null,
            kdfVersion = prefs[KEY_KDF_VERSION] ?: return null,
            envelopeVersion = prefs[KEY_ENVELOPE_VERSION] ?: return null,
            verifier = EncryptedBlob(
                version = prefs[KEY_ENVELOPE_VERSION] ?: return null,
                iv = iv,
                ciphertext = ciphertext,
            ),
        )
    }

    override suspend fun write(meta: VaultMeta) {
        context.vaultMetaDataStore.edit { prefs ->
            prefs[KEY_SALT] = encode(meta.salt)
            prefs[KEY_ITERATIONS] = meta.iterations
            prefs[KEY_KDF_VERSION] = meta.kdfVersion
            prefs[KEY_ENVELOPE_VERSION] = meta.envelopeVersion
            prefs[KEY_VERIFIER_IV] = encode(meta.verifier.iv)
            prefs[KEY_VERIFIER_CT] = encode(meta.verifier.ciphertext)
        }
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)

    private companion object {
        val KEY_SALT = stringPreferencesKey("salt")
        val KEY_ITERATIONS = intPreferencesKey("iterations")
        val KEY_KDF_VERSION = intPreferencesKey("kdf_version")
        val KEY_ENVELOPE_VERSION = intPreferencesKey("envelope_version")
        val KEY_VERIFIER_IV = stringPreferencesKey("verifier_iv")
        val KEY_VERIFIER_CT = stringPreferencesKey("verifier_ct")
    }
}
