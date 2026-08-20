package com.cipherdrop.transfer.crypto;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Server-side envelope encryption for blobs at rest, using AES-256 in CTR mode.
 *
 * <p>Both directions are fully streaming, so files of any size are processed
 * with constant memory. CTR provides confidentiality only &mdash; integrity is
 * already guaranteed by the client-side authenticated encryption (the E2E
 * layer), so the envelope's sole job is to make the stored bytes unreadable
 * once its key is crypto-shredded.
 *
 * <p>Wire format of a stored blob: {@code [16-byte IV] || ciphertext}.
 */
@Component
public class EnvelopeCipher {

    private static final String TRANSFORMATION = "AES/CTR/NoPadding";
    private static final int IV_BYTES = 16;

    private final SecureRandom random = new SecureRandom();

    /**
     * Wraps a plaintext stream so that reading it yields {@code IV || ciphertext}.
     * A fresh random IV is generated per call.
     */
    public InputStream encryptingStream(InputStream plaintext, String base64Key) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        Cipher cipher = newCipher(Cipher.ENCRYPT_MODE, base64Key, iv);
        InputStream ciphertext = new CipherInputStream(plaintext, cipher);
        // Prepend the IV so decryption is self-contained.
        return new SequenceInputStream(new ByteArrayInputStream(iv), ciphertext);
    }

    /**
     * Reads the leading IV from a stored stream and returns a stream that yields
     * the decrypted plaintext.
     */
    public InputStream decryptingStream(InputStream stored, String base64Key) throws IOException {
        byte[] iv = stored.readNBytes(IV_BYTES);
        if (iv.length < IV_BYTES) {
            throw new IOException("Stored blob is too short to contain an IV");
        }
        Cipher cipher = newCipher(Cipher.DECRYPT_MODE, base64Key, iv);
        return new CipherInputStream(stored, cipher);
    }

    private Cipher newCipher(int mode, String base64Key, byte[] iv) {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(base64Key);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(mode, new SecretKeySpec(keyBytes, "AES"), new IvParameterSpec(iv));
            return cipher;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to initialise envelope cipher", e);
        }
    }
}
