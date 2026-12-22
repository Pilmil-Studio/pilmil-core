package fr.pilmil.core.platform.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class IosBackupVaultTest {

    private fun buildSyntheticContainer(
        rawPayload: ByteArray,
        iterations: Int = 2_000,
        passphrase: String = "phrase-secrete-test",
    ): ByteArray {
        val salt = ByteArray(IosBackupVault.SALT_LENGTH) { it.toByte() }
        val iv = ByteArray(IosBackupVault.IV_LENGTH) { (it + 100).toByte() }
        val aad = byteArrayOf(*IosBackupVault.MAGIC, IosBackupVault.VERSION)
        val key = Aes256Gcm.pbkdf2HmacSha256(passphrase.encodeToByteArray(), salt, iterations)
        val ciphertext = Aes256Gcm.encrypt(key, iv, rawPayload, aad)

        val out = ByteArray(IosBackupVault.HEADER_LENGTH + ciphertext.size)
        var pos = 0
        IosBackupVault.MAGIC.copyInto(out, pos); pos += IosBackupVault.MAGIC.size
        out[pos++] = IosBackupVault.VERSION
        salt.copyInto(out, pos); pos += IosBackupVault.SALT_LENGTH
        out[pos++] = (iterations ushr 24).toByte()
        out[pos++] = (iterations ushr 16).toByte()
        out[pos++] = (iterations ushr 8).toByte()
        out[pos++] = iterations.toByte()
        iv.copyInto(out, pos); pos += IosBackupVault.IV_LENGTH
        ciphertext.copyInto(out, pos)
        return out
    }

    @Test
    fun encryptAndDecryptRoundTrip() {
        val vault = IosBackupVault(iterations = 2_000)
        val payload = """{"version":8,"notes":"accentuées éàü"}"""
        val passphrase = "phrase-secrete-test".toCharArray()

        val encrypted = vault.encrypt(payload, passphrase)
        val decrypted = vault.decrypt(encrypted, passphrase)

        assertEquals(payload, decrypted)
    }

    @Test
    fun opensTheFixedContainerProducedByAndroid() {
        val vault = IosBackupVault(iterations = 2_000)

        assertEquals(
            PilmilV1Vector.PLAINTEXT,
            vault.decrypt(PilmilV1Vector.container(), PilmilV1Vector.PASSPHRASE.toCharArray()),
        )
    }

    @Test
    fun wrongPassphraseThrowsInvalidPassphraseException() {
        val vault = IosBackupVault(iterations = 2_000)
        val encrypted = vault.encrypt("secret", "bonne-phrase".toCharArray())

        assertFailsWith<InvalidPassphraseException> {
            vault.decrypt(encrypted, "mauvaise-phrase".toCharArray())
        }
    }

    @Test
    fun tamperedPayloadThrowsBackupException() {
        val vault = IosBackupVault(iterations = 2_000)
        val passphrase = "bonne-phrase".toCharArray()
        val encrypted = vault.encrypt("secret", passphrase)
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 0x01).toByte()

        assertFailsWith<BackupException> {
            vault.decrypt(encrypted, passphrase)
        }
    }

    @Test
    fun emptyPayloadRoundTrip() {
        val vault = IosBackupVault(iterations = 2_000)
        val passphrase = "phrase-secrete-test".toCharArray()
        assertEquals("", vault.decrypt(vault.encrypt("", passphrase), passphrase))
    }

    @Test
    fun fixedVectorDecryptsWhateverTheConfiguredIterations() {
        assertEquals(
            PilmilV1Vector.PLAINTEXT,
            IosBackupVault(iterations = 600_000).decrypt(
                PilmilV1Vector.container(),
                PilmilV1Vector.PASSPHRASE.toCharArray(),
            ),
        )
    }

    @Test
    fun everyPrefixOfFixedVectorFailsWithTypedError() {
        val vault = IosBackupVault()
        val container = PilmilV1Vector.container()
        val passphrase = PilmilV1Vector.PASSPHRASE.toCharArray()
        val minSize = PilmilV1Vector.HEADER_LENGTH + PilmilV1Vector.TAG_LENGTH

        for (cut in 0 until container.size) {
            val error = assertFailsWith<BackupException>("coupé à $cut") {
                vault.decrypt(container.copyOf(cut), passphrase)
            }
            if (cut < minSize) {
                assertTrue(
                    error is CorruptedBackupException,
                    "coupé à $cut : attendu CorruptedBackupException, reçu ${error::class.simpleName}",
                )
            } else {
                assertTrue(
                    error is InvalidPassphraseException,
                    "coupé à $cut : attendu InvalidPassphraseException, reçu ${error::class.simpleName}",
                )
            }
        }
    }

    @Test
    fun iterationsOutOfBoundsInHeaderThrowsCorruptedBackupException() {
        val vault = IosBackupVault()
        val passphrase = PilmilV1Vector.PASSPHRASE.toCharArray()
        val base = PilmilV1Vector.container()

        for (bad in listOf(0, 999, 2_000_001, -1)) {
            val mutated = base.copyOf()
            val offset = PilmilV1Vector.ITERATIONS_OFFSET
            mutated[offset] = (bad ushr 24).toByte()
            mutated[offset + 1] = (bad ushr 16).toByte()
            mutated[offset + 2] = (bad ushr 8).toByte()
            mutated[offset + 3] = bad.toByte()
            assertFailsWith<CorruptedBackupException>("itérations = $bad") {
                vault.decrypt(mutated, passphrase)
            }
        }
    }

    @Test
    fun modifiedHeaderFieldsFailWithTypedError() {
        val vault = IosBackupVault()
        val passphrase = PilmilV1Vector.PASSPHRASE.toCharArray()
        val base = PilmilV1Vector.container()
        fun modified(index: Int): ByteArray =
            base.copyOf().also { it[index] = (it[index].toInt() xor 0x01).toByte() }

        assertFailsWith<CorruptedBackupException> { vault.decrypt(modified(0), passphrase) }
        assertFailsWith<CorruptedBackupException> {
            vault.decrypt(modified(PilmilV1Vector.VERSION_OFFSET), passphrase)
        }
        assertFailsWith<CorruptedBackupException> {
            vault.decrypt(modified(PilmilV1Vector.ITERATIONS_OFFSET), passphrase)
        }
        assertFailsWith<InvalidPassphraseException> {
            vault.decrypt(modified(PilmilV1Vector.SALT_OFFSET), passphrase)
        }
        assertFailsWith<InvalidPassphraseException> {
            vault.decrypt(modified(PilmilV1Vector.IV_OFFSET), passphrase)
        }
        assertFailsWith<InvalidPassphraseException> {
            vault.decrypt(modified(PilmilV1Vector.IV_OFFSET - 1), passphrase)
        }
    }

    @Test
    fun invalidGzipPayloadThrowsCorruptedBackupException() {
        val vault = IosBackupVault(iterations = 2_000)
        val container = buildSyntheticContainer("pas du gzip".encodeToByteArray())
        assertFailsWith<CorruptedBackupException> {
            vault.decrypt(container, "phrase-secrete-test".toCharArray())
        }
    }

    @Test
    fun emptyGzipPayloadThrowsCorruptedBackupException() {
        val vault = IosBackupVault(iterations = 2_000)
        val container = buildSyntheticContainer(ByteArray(0))
        assertFailsWith<CorruptedBackupException> {
            vault.decrypt(container, "phrase-secrete-test".toCharArray())
        }
    }

    @Test
    fun truncatedGzipPayloadThrowsCorruptedBackupException() {
        val vault = IosBackupVault(iterations = 2_000)
        // En-tête GZIP v1 valide (10 octets) + début de flux deflate tronqué sans fin de flux ni CRC32/ISIZE.
        val truncatedGzip = byteArrayOf(
            0x1f, 0x8b.toByte(), 0x08, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x03,
            0x2b, 0x49, 0x2d, 0x2e,
        )
        val container = buildSyntheticContainer(truncatedGzip)
        assertFailsWith<CorruptedBackupException> {
            vault.decrypt(container, "phrase-secrete-test".toCharArray())
        }
    }

    @Test
    fun oversizedDecompressedPayloadThrowsCorruptedBackupException() {
        val vault = IosBackupVault(iterations = 2_000)
        val limited = IosBackupVault(iterations = 2_000, maxDecompressedSize = 10)
        val passphrase = "phrase-secrete-test".toCharArray()
        val container = vault.encrypt("0123456789ABCDEF", passphrase)
        assertFailsWith<CorruptedBackupException> {
            limited.decrypt(container, passphrase)
        }
    }
}
