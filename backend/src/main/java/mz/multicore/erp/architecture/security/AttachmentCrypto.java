package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Encryption at rest for attachments stored in the database — currently the proofs of
 * occupational health exams. See docs/CONFORMIDADE_LEGAL_MZ_SPEC.md §5.
 *
 * <p><b>Why this exists.</b> A medical exam proof is a clinical document about an identified
 * person. Stored in clear, it is readable by anyone who has the database <i>or a
 * backup</i> — and backups leave the machine. The database protects access through the application; it does not
 * protect a file that someone copies.
 *
 * <p><b>Three decisions that make this safe to install in a store that is already running:</b>
 *
 * <ol>
 *   <li><b>The data says what it is.</b> Encrypted data carries the {@code MCE1} prefix. Reading a blob
 *       without that prefix returns it as is: attachments saved before this change still
 *       open, with no migration and no window in which nobody can read anything.
 *   <li><b>No key, no encryption — except in production.</b> With
 *       {@code security.attachment-key.required=true}, the server refuses to start without a key, so a
 *       clinical document is never left in clear by oversight.
 *   <li><b>But it never fails silently.</b> If the blob is encrypted and the key is missing or wrong, the
 *       read is <b>refused with the reason</b>. Returning unreadable bytes as if they were the file
 *       is how an attachment gets lost without anyone noticing.
 * </ol>
 *
 * <p>AES-256-GCM: encrypts and authenticates in the same operation, so an attachment tampered with in the
 * database is detected instead of decoded. The IV is random per attachment and travels with it — reusing
 * an IV in GCM is the only way to break this scheme, and this way there is nowhere to reuse it.
 */
@Component
public class AttachmentCrypto {

    /** Format marker. Four bytes saying "this is encrypted, version 1". */
    static final byte[] MAGIC = {'M', 'C', 'E', '1'};
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    public AttachmentCrypto(String base64Key) {
        this(base64Key, false);
    }

    @Autowired
    public AttachmentCrypto(@Value("${security.attachment-key:}") String base64Key,
                            @Value("${security.attachment-key.required:false}") boolean required) {
        this.key = parseKey(base64Key);
        if (required && key == null) {
            throw new IllegalStateException("Falta a chave de cifra dos anexos (ATTACHMENT_KEY). "
                    + "Gere-a com: openssl rand -base64 32");
        }
    }

    public boolean isEnabled() {
        return key != null;
    }

    /** Encrypts for storage. With no key configured, returns the content unchanged. */
    public byte[] protect(byte[] plain) {
        if (plain == null || plain.length == 0 || key == null) {
            return plain;
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] sealed = cipher.doFinal(plain);

            byte[] out = new byte[MAGIC.length + IV_BYTES + sealed.length];
            System.arraycopy(MAGIC, 0, out, 0, MAGIC.length);
            System.arraycopy(iv, 0, out, MAGIC.length, IV_BYTES);
            System.arraycopy(sealed, 0, out, MAGIC.length + IV_BYTES, sealed.length);
            return out;
        } catch (Exception ex) {
            throw new BusinessRuleException("Não foi possível cifrar o anexo: " + ex.getMessage());
        }
    }

    /** Decrypts whatever is encrypted. Data stored in clear before this change passes through unchanged. */
    public byte[] reveal(byte[] stored) {
        if (!isEncrypted(stored)) {
            return stored;
        }
        if (key == null) {
            throw new BusinessRuleException(
                    "Este anexo está cifrado e o servidor não tem chave configurada "
                            + "(security.attachment-key). Reponha a chave para o poder abrir.");
        }
        try {
            byte[] iv = Arrays.copyOfRange(stored, MAGIC.length, MAGIC.length + IV_BYTES);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(stored, MAGIC.length + IV_BYTES, stored.length - MAGIC.length - IV_BYTES);
        } catch (Exception ex) {
            throw new BusinessRuleException(
                    "Não foi possível decifrar o anexo: a chave não corresponde ou o conteúdo foi "
                            + "alterado na base de dados.");
        }
    }

    public static boolean isEncrypted(byte[] stored) {
        if (stored == null || stored.length < MAGIC.length + IV_BYTES) {
            return false;
        }
        for (int i = 0; i < MAGIC.length; i++) {
            if (stored[i] != MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    private static SecretKey parseKey(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            return null;
        }
        byte[] raw;
        try {
            raw = Base64.getDecoder().decode(base64Key.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "security.attachment-key não é Base64 válido. Gere uma chave de 32 bytes: "
                            + "openssl rand -base64 32");
        }
        if (raw.length != 32) {
            throw new IllegalStateException(String.format(
                    "security.attachment-key tem de ter 32 bytes (AES-256); tem %d. "
                            + "Gere-a com: openssl rand -base64 32", raw.length));
        }
        return new SecretKeySpec(raw, "AES");
    }
}
