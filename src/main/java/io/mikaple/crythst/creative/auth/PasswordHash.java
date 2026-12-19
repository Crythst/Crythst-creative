package io.mikaple.crythst.creative.auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

/** Salted PBKDF2 password hashing for offline accounts. */
public final class PasswordHash {
    private static final int ITERATIONS = 65_536;
    private static final int KEY_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHash() {
    }

    public static String newSalt() {
        final byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    public static String hash(String password, String salt) {
        try {
            final byte[] saltBytes = Base64.getDecoder().decode(salt);
            final PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), saltBytes,
                    ITERATIONS, KEY_BITS);
            final byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | IllegalArgumentException error) {
            throw new IllegalStateException("Password hashing is unavailable", error);
        }
    }

    public static boolean verify(String password, String salt, String hash) {
        if (password == null || salt == null || hash == null) {
            return false;
        }
        try {
            final byte[] expected = Base64.getDecoder().decode(hash);
            final byte[] actual = Base64.getDecoder().decode(hash(password, salt));
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException | IllegalStateException error) {
            return false;
        }
    }
}
