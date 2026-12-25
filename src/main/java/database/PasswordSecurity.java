package com.bookingmanager.bookingmanager.database;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Arrays;

/** Salted, adaptive password storage. Plaintext comparison is for legacy rows only. */
public final class PasswordSecurity {
    private static final int ITERATIONS = 600_000;
    private static final String PREFIX = "pbkdf2-sha256$";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordSecurity() {}

    public static boolean isEncoded(String stored) {
        return stored != null && stored.startsWith(PREFIX);
    }

    public static String encode(String password) {
        if (password == null) throw new IllegalArgumentException("Password required");
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] derived = derive(password, salt, ITERATIONS);
        try {
            return PREFIX + ITERATIONS + "$" + Base64.getEncoder().encodeToString(salt)
                    + "$" + Base64.getEncoder().encodeToString(derived);
        } finally {
            Arrays.fill(derived, (byte)0);
        }
    }

    public static boolean matches(String password, String stored) {
        if (password == null || stored == null) return false;
        if (!isEncoded(stored)) {
            return MessageDigest.isEqual(password.getBytes(StandardCharsets.UTF_8),
                    stored.getBytes(StandardCharsets.UTF_8));
        }
        try {
            String[] pieces = stored.split("\\$", -1);
            if (pieces.length != 4) return false;
            int iterations = Integer.parseInt(pieces[1]);
            if (iterations < 1 || iterations > 2_000_000) return false;
            byte[] salt = Base64.getDecoder().decode(pieces[2]);
            byte[] expected = Base64.getDecoder().decode(pieces[3]);
            if (salt.length != 16 || expected.length != 32) return false;
            byte[] derived = derive(password, salt, iterations);
            try {
                return MessageDigest.isEqual(expected, derived);
            } finally {
                Arrays.fill(derived, (byte)0);
                Arrays.fill(expected, (byte)0);
            }
        } catch (IllegalArgumentException ex) {
            // Never treat a malformed encoded password as a valid legacy password.
            return false;
        }
    }

    private static byte[] derive(String password, byte[] salt, int iterations) {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, iterations, 256);
        Arrays.fill(chars, '\0');
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Password hashing is unavailable", ex);
        } finally {
            spec.clearPassword();
        }
    }
}
