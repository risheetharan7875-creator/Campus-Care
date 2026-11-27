package campuscare;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Password hashing, salt generation, token generation and safe comparison.
 *
 * <p>No password is ever stored in plain text. PBKDF2WithHmacSHA256 is used with
 * a per-user random salt, as approved in D-11.</p>
 */
public final class SecurityUtil {

    /** PBKDF2 iteration count. */
    public static final int HASH_ITERATIONS = 120000;

    /** Random salt size in bytes. */
    public static final int SALT_BYTES = 16;

    /** Derived hash size in bytes. */
    public static final int HASH_BYTES = 32;

    /** Session token size in bytes, producing 32 hex characters. */
    public static final int TOKEN_BYTES = 16;

    private static final SecureRandom RANDOM = new SecureRandom();

    private SecurityUtil() {
    }

    /**
     * Generates a new random salt as lowercase hex.
     *
     * @return 32-character hex salt
     */
    public static String generateSalt() {
        byte[] bytes = new byte[SALT_BYTES];
        RANDOM.nextBytes(bytes);
        return toHex(bytes);
    }

    /**
     * Generates a random session token as lowercase hex.
     *
     * @return 32-character hex token
     */
    public static String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return toHex(bytes);
    }

    /**
     * Derives a PBKDF2 hash for a password and salt.
     *
     * @param password plain-text password
     * @param saltHex hex salt from {@link #generateSalt()}
     * @return lowercase hex hash
     * @throws GeneralSecurityException when the algorithm is unavailable
     */
    public static String hashPassword(String password, String saltHex)
            throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(
                password.toCharArray(), fromHex(saltHex), HASH_ITERATIONS, HASH_BYTES * 8);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return toHex(factory.generateSecret(spec).getEncoded());
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * Verifies a password against a stored hash using constant-time comparison.
     *
     * @param password plain-text password attempt
     * @param saltHex stored hex salt
     * @param expectedHash stored hex hash
     * @return true when the password matches
     * @throws GeneralSecurityException when the algorithm is unavailable
     */
    public static boolean verifyPassword(String password, String saltHex, String expectedHash)
            throws GeneralSecurityException {
        String actualHash = hashPassword(password, saltHex);
        return MessageDigest.isEqual(
                fromHex(actualHash), fromHex(expectedHash));
    }

    /**
     * Converts bytes to lowercase hex.
     *
     * @param bytes raw bytes
     * @return hex text
     */
    private static String toHex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            if (value < 16) {
                result.append('0');
            }
            result.append(Integer.toHexString(value));
        }
        return result.toString();
    }

    /**
     * Converts hex text to bytes.
     *
     * @param hex hex text
     * @return raw bytes
     * @throws IllegalArgumentException when the text is not valid hex
     */
    private static byte[] fromHex(String hex) {
        if (hex == null || hex.length() % 2 != 0) {
            throw new IllegalArgumentException("Invalid hex value.");
        }
        byte[] result = new byte[hex.length() / 2];
        for (int i = 0; i < result.length; i++) {
            int high = Character.digit(hex.charAt(i * 2), 16);
            int low = Character.digit(hex.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) {
                throw new IllegalArgumentException("Invalid hex value.");
            }
            result[i] = (byte) ((high << 4) + low);
        }
        return result;
    }
}
