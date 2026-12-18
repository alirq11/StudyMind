package ma.emsi.studymind.service;

import ma.emsi.studymind.exception.StudyException;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.*;
import java.util.Arrays;
import java.util.Base64;

/** Empreinte PBKDF2 avec un sel aléatoire propre à chaque compte. */
public final class PasswordHasher {
    private static final int ITERATIONS = 600_000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private PasswordHasher() {}

    public static String hash(char[] password) throws StudyException {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] derived = derive(password, salt, ITERATIONS);
        try {
            return "pbkdf2-sha256$" + ITERATIONS + "$" + Base64.getEncoder().encodeToString(salt)
                    + "$" + Base64.getEncoder().encodeToString(derived);
        } finally { Arrays.fill(derived, (byte) 0); }
    }

    public static boolean verify(char[] password, String encoded) throws StudyException {
        try {
            String[] parts = encoded.split("\\$", -1);
            if (parts.length != 4 || !parts[0].equals("pbkdf2-sha256")) return false;
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            if (iterations < 100_000 || iterations > 2_000_000 || salt.length != 16 || expected.length != 32) return false;
            byte[] actual = derive(password, salt, iterations);
            try { return MessageDigest.isEqual(expected, actual); }
            finally { Arrays.fill(actual, (byte)0); Arrays.fill(expected, (byte)0); }
        } catch (IllegalArgumentException ex) { return false; }
    }

    private static byte[] derive(char[] password, byte[] salt, int iterations) throws StudyException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (GeneralSecurityException ex) { throw new StudyException("Impossible de protéger le mot de passe.", ex); }
        finally { spec.clearPassword(); }
    }
}
