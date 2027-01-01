package com.samratvsn.sankalpa.core.crypto

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

class VaultCryptoManagerTest {

    private class FakeVaultMetaStore : VaultMetaStore {
        var stored: VaultMeta? = null
        override suspend fun read(): VaultMeta? = stored
        override suspend fun write(meta: VaultMeta) {
            stored = meta
        }
    }

    private val passphrase = "correct horse battery".toCharArray()
    private val metaStore = FakeVaultMetaStore()

    private fun manager() = VaultCryptoManager(metaStore, Dispatchers.Default, SecureRandom())

    @Test
    fun `create unlock round trip and encrypt decrypt`() = runBlocking {
        val manager = manager()
        assertFalse(manager.isUnlocked())
        assertTrue(manager.encrypt("a", "local", byteArrayOf(1)) is CryptoResult.Failure)

        val created = manager.create(passphrase.copyOf())
        assertTrue(created is CryptoResult.Success)
        assertTrue(manager.isUnlocked())
        assertTrue(manager.isInitialized())

        val plaintext = "private note".toByteArray()
        val blob = (manager.encrypt("item-1", "local", plaintext) as CryptoResult.Success).value
        assertNotEquals(0, blob.iv.size)
        assertEquals(VaultCryptoManager.IV_BYTES, blob.iv.size)
        val decrypted = (manager.decrypt("item-1", "local", blob) as CryptoResult.Success).value
        assertArrayEquals(plaintext, decrypted)

        manager.lock()
        assertFalse(manager.isUnlocked())
        assertEquals(
            CryptoFailure.LOCKED,
            (manager.decrypt("item-1", "local", blob) as CryptoResult.Failure).reason,
        )

        val unlocked = manager.unlock("correct horse battery".toCharArray())
        assertTrue(unlocked is CryptoResult.Success)
        val decryptedAgain = (manager.decrypt("item-1", "local", blob) as CryptoResult.Success).value
        assertArrayEquals(plaintext, decryptedAgain)
    }

    @Test
    fun `create derives with at least minimum iterations and fresh salt`() = runBlocking {
        val manager = manager()
        manager.create(passphrase.copyOf())
        val meta = metaStore.stored!!
        assertTrue(meta.iterations >= VaultCryptoManager.MIN_ITERATIONS)
        assertEquals(16, meta.salt.size)
        assertEquals(VaultCryptoManager.DEFAULT_ENVELOPE_VERSION, meta.envelopeVersion)

        val secondStore = FakeVaultMetaStore()
        VaultCryptoManager(secondStore, Dispatchers.Default).create("correct horse battery".toCharArray())
        assertFalse(meta.salt.contentEquals(secondStore.stored!!.salt))
    }

    @Test
    fun `wrong passphrase fails with INVALID_PASSPHRASE and retains no key`() = runBlocking {
        val manager = manager()
        manager.create(passphrase.copyOf())
        manager.lock()
        val result = manager.unlock("wrong passphrase!!".toCharArray())
        assertEquals(CryptoFailure.INVALID_PASSPHRASE, (result as CryptoResult.Failure).reason)
        assertFalse(manager.isUnlocked())
        assertNull(manager.keyBytesForTest())
    }

    @Test
    fun `unlock before create returns NOT_INITIALIZED and second create is rejected`() = runBlocking {
        val manager = manager()
        assertEquals(
            CryptoFailure.NOT_INITIALIZED,
            (manager.unlock("whatever123".toCharArray()) as CryptoResult.Failure).reason,
        )
        manager.create(passphrase.copyOf())
        assertEquals(
            CryptoFailure.ALREADY_INITIALIZED,
            (manager.create("another pass".toCharArray()) as CryptoResult.Failure).reason,
        )
    }

    @Test
    fun `same plaintext yields unique IVs and ciphertexts`() = runBlocking {
        val manager = manager()
        manager.create(passphrase.copyOf())
        val plaintext = "same text".toByteArray()
        val first = (manager.encrypt("item-1", "local", plaintext) as CryptoResult.Success).value
        val second = (manager.encrypt("item-1", "local", plaintext) as CryptoResult.Success).value
        assertFalse(first.iv.contentEquals(second.iv))
        assertFalse(first.ciphertext.contentEquals(second.ciphertext))
    }

    @Test
    fun `tampered ciphertext IV version and AAD all fail authentication`() = runBlocking {
        val manager = manager()
        manager.create(passphrase.copyOf())
        val plaintext = "bound to one row".toByteArray()
        val blob = (manager.encrypt("item-1", "local", plaintext) as CryptoResult.Success).value

        val tamperedCipher = blob.ciphertext.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        assertEquals(
            CryptoFailure.AUTH_FAILED,
            (manager.decrypt("item-1", "local", blob.copy(ciphertext = tamperedCipher)) as CryptoResult.Failure).reason,
        )

        val tamperedIv = blob.iv.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        assertEquals(
            CryptoFailure.AUTH_FAILED,
            (manager.decrypt("item-1", "local", blob.copy(iv = tamperedIv)) as CryptoResult.Failure).reason,
        )

        assertEquals(
            CryptoFailure.AUTH_FAILED,
            (manager.decrypt("item-1", "local", blob.copy(version = blob.version + 1)) as CryptoResult.Failure).reason,
        )

        // Same ciphertext moved to a different row id must fail.
        assertEquals(
            CryptoFailure.AUTH_FAILED,
            (manager.decrypt("item-2", "local", blob) as CryptoResult.Failure).reason,
        )

        // Same ciphertext under a different owner must fail.
        assertEquals(
            CryptoFailure.AUTH_FAILED,
            (manager.decrypt("item-1", "other-user", blob) as CryptoResult.Failure).reason,
        )
    }

    @Test
    fun `short ciphertext or wrong IV size is rejected`() = runBlocking {
        val manager = manager()
        manager.create(passphrase.copyOf())
        assertEquals(
            CryptoFailure.AUTH_FAILED,
            (manager.decrypt("item-1", "local", EncryptedBlob(1, ByteArray(11), ByteArray(32))) as CryptoResult.Failure).reason,
        )
        assertEquals(
            CryptoFailure.AUTH_FAILED,
            (manager.decrypt("item-1", "local", EncryptedBlob(1, ByteArray(12), ByteArray(16))) as CryptoResult.Failure).reason,
        )
    }

    @Test
    fun `lock zeroes key bytes in place and is idempotent`() = runBlocking {
        val manager = manager()
        manager.create(passphrase.copyOf())
        val keyRef = manager.keyBytesForTest()!!
        assertTrue(keyRef.any { it != 0.toByte() })
        manager.lock()
        assertTrue(keyRef.all { it == 0.toByte() })
        assertNull(manager.keyBytesForTest())
        manager.lock()
        assertFalse(manager.isUnlocked())
    }

    @Test
    fun `passphrase char arrays are zeroed after use`() = runBlocking {
        val manager = manager()
        val createPass = "correct horse battery".toCharArray()
        manager.create(createPass)
        assertTrue(createPass.all { it == '\u0000' })
        manager.lock()
        val unlockPass = "correct horse battery".toCharArray()
        manager.unlock(unlockPass)
        assertTrue(unlockPass.all { it == '\u0000' })
    }

    @Test
    fun `envelope unlocks on empty vault via verifier`() = runBlocking {
        val manager = manager()
        manager.create(passphrase.copyOf())
        manager.lock()
        assertTrue(manager.unlock("correct horse battery".toCharArray()) is CryptoResult.Success)
        val blob = (manager.encrypt("x", "local", ByteArray(0)) as CryptoResult.Success).value
        assertEquals(12, blob.iv.size)
    }

    @Test
    fun `aead with empty plaintext still authenticates and decrypts`() = runBlocking {
        val manager = manager()
        manager.create(passphrase.copyOf())
        val blob = (manager.encrypt("empty", "local", ByteArray(0)) as CryptoResult.Success).value
        val decrypted = (manager.decrypt("empty", "local", blob) as CryptoResult.Success).value
        assertArrayEquals(ByteArray(0), decrypted)
    }
}
