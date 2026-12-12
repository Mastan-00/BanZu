package banzu.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Turns a PIN into a hash and checks typed PINs against it.
 *
 * <p>We only ever save the hash, never the PIN itself, so even someone who
 * opens the database can't read anyone's PIN (US8 AC3, NFR4).</p>
 */
public final class PinHasher {

    private static final String ALGORITHM = "SHA-256";
    private static final int SALT_BYTES = 16;
    private static final String SEPARATOR = ":";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PinHasher() { }

    /**
     * Hashes a PIN. We mix in a random "salt" first, so two people who
     * pick the same PIN still end up with different hashes.
     *
     * @param pin the PIN to hash
     * @return "salt:hash" as text, ready to save in the pin_hash column
     * @throws IllegalArgumentException if the PIN is empty
     */
    public static String hash(String pin) {
        if (pin == null || pin.isEmpty()) {
            throw new IllegalArgumentException("Please enter a PIN");
        }
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        Base64.Encoder encoder = Base64.getEncoder();
        return encoder.encodeToString(salt) + SEPARATOR + encoder.encodeToString(scramble(pin, salt));
    }

    /**
     * Checks whether a typed PIN matches the saved hash.
     *
     * @param pin the PIN the person just typed
     * @param storedHash the "salt:hash" text from the database
     * @return true only if the PIN is correct
     */
    public static boolean matches(String pin, String storedHash) {
        if (pin == null || storedHash == null || !storedHash.contains(SEPARATOR)) {
            return false;
        }
        String[] parts = storedHash.split(SEPARATOR, 2);
        try {
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[0]);
            byte[] expected = decoder.decode(parts[1]);
            // isEqual takes the same time whether the PIN is close or not, so timing can't help someone guess.
            return MessageDigest.isEqual(expected, scramble(pin, salt));
        } catch (IllegalArgumentException notBase64) {
            return false;   // a placeholder like 'PENDING' should never let anyone in
        }
    }

    /** Feeds the salt and then the PIN through SHA-256, which comes built into Java. */
    private static byte[] scramble(String pin, byte[] salt) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance(ALGORITHM);
            sha256.update(salt);
            return sha256.digest(pin.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            // Every Java install has SHA-256, so we'd only get here if Java itself is broken.
            throw new IllegalStateException("PIN hashing is not available", e);
        }
    }
}
