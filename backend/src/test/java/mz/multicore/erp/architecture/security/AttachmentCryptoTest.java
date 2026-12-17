package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CL-08 of the compliance harness: the exam proof is no longer in clear in the database
 * and in backups.
 */
class AttachmentCryptoTest {

    private static final String KEY = Base64.getEncoder()
            .encodeToString("chave-de-32-bytes-para-aes256!!!".getBytes(StandardCharsets.UTF_8));
    private static final String OTHER_KEY = Base64.getEncoder()
            .encodeToString("outra-chave-de-32-bytes-aes256!!".getBytes(StandardCharsets.UTF_8));

    private final byte[] scan = "PDF do exame de aptidão".getBytes(StandardCharsets.UTF_8);

    @Test
    void protectThenRevealReturnsTheSameFile() {
        AttachmentCrypto crypto = new AttachmentCrypto(KEY);
        byte[] stored = crypto.protect(scan);

        assertNotEquals(-1, indexOf(stored, "MCE1".getBytes(StandardCharsets.UTF_8)),
                "o que fica gravado tem de se identificar como cifrado");
        assertEquals(-1, indexOf(stored, scan), "o conteúdo não pode ser legível no que fica gravado");
        assertArrayEquals(scan, crypto.reveal(stored));
    }

    /** Two identical attachments must not produce the same blob — that is the per-attachment IV doing its job. */
    @Test
    void sameFileEncryptedTwiceProducesDifferentBytes() {
        AttachmentCrypto crypto = new AttachmentCrypto(KEY);
        assertFalse(java.util.Arrays.equals(crypto.protect(scan), crypto.protect(scan)));
    }

    /**
     * The property that makes this installable in a store that is running: what was stored in clear
     * before this change still opens, with no migration.
     */
    @Test
    void legacyPlainAttachmentsStillOpen() {
        assertArrayEquals(scan, new AttachmentCrypto(KEY).reveal(scan));
        assertArrayEquals(scan, new AttachmentCrypto("").reveal(scan));
    }

    /** With no key configured nothing changes — an existing installation does not stop because of this. */
    @Test
    void withoutKeyNothingIsEncrypted() {
        AttachmentCrypto crypto = new AttachmentCrypto("");
        assertFalse(crypto.isEnabled());
        assertArrayEquals(scan, crypto.protect(scan));
    }

    /** But it never fails silently: encrypted data without a key is refused, not returned as garbage. */
    @Test
    void encryptedWithoutKeyIsRefusedLoudly() {
        byte[] stored = new AttachmentCrypto(KEY).protect(scan);
        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> new AttachmentCrypto("").reveal(stored));
        assertTrue(error.getMessage().contains("chave"));
    }

    @Test
    void wrongKeyIsRefusedInsteadOfReturningGarbage() {
        byte[] stored = new AttachmentCrypto(KEY).protect(scan);
        assertThrows(BusinessRuleException.class, () -> new AttachmentCrypto(OTHER_KEY).reveal(stored));
    }

    /** GCM authenticates: an attachment altered in the database is detected, not decoded. */
    @Test
    void tamperedAttachmentIsDetected() {
        AttachmentCrypto crypto = new AttachmentCrypto(KEY);
        byte[] stored = crypto.protect(scan);
        stored[stored.length - 1] ^= 0x7F;
        assertThrows(BusinessRuleException.class, () -> crypto.reveal(stored));
    }

    @Test
    void keyOfWrongSizeIsRejectedAtStartupWithInstructions() {
        String short16 = Base64.getEncoder().encodeToString("chave-curta-1234".getBytes(StandardCharsets.UTF_8));
        IllegalStateException error =
                assertThrows(IllegalStateException.class, () -> new AttachmentCrypto(short16));
        assertTrue(error.getMessage().contains("32 bytes"));
        assertTrue(error.getMessage().contains("openssl"));
    }

    private static int indexOf(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) continue outer;
            }
            return i;
        }
        return -1;
    }
}
