package com.driftwatch.core.guard;

import com.driftwatch.core.model.ConfigEntry;
import com.driftwatch.core.model.KeyPattern;
import com.driftwatch.core.model.RawValue;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Guardrail #1 (Phase 1): raw secrets never leave this class.
 * <p>
 * A value counts as sensitive if ANY of these is true:
 * <ol>
 *   <li>the source declared it secret (SSM SecureString),</li>
 *   <li>its key matches a sensitive pattern ({@code *password*}, {@code *token*} ...),</li>
 *   <li>it looks like a random credential: long and high Shannon entropy
 *       (catches API keys stored under innocent keys like {@code gateway.header}).</li>
 * </ol>
 * Sensitive values are stored only as {@code ******} plus a salted HMAC fingerprint. The
 * fingerprint is enough to answer "did the secret change?" and "is it the same in SIT and
 * UAT?" without ever storing it. Later phases reuse this before anything is sent to an LLM.
 */
public class SecretMasker {

    public static final String MASK = "******";
    private static final int MAX_DISPLAY_LENGTH = 500;

    private final List<KeyPattern> sensitiveKeys;
    private final byte[] salt;
    private final double entropyThreshold;
    private final int entropyMinLength;

    public SecretMasker(List<String> sensitiveKeyPatterns, String fingerprintSalt,
                        double entropyThreshold, int entropyMinLength) {
        if (fingerprintSalt == null || fingerprintSalt.isBlank()) {
            throw new IllegalArgumentException("fingerprint salt must be configured");
        }
        this.sensitiveKeys = KeyPattern.all(sensitiveKeyPatterns);
        this.salt = fingerprintSalt.getBytes(StandardCharsets.UTF_8);
        this.entropyThreshold = entropyThreshold;
        this.entropyMinLength = entropyMinLength;
    }

    public ConfigEntry mask(String key, RawValue raw) {
        String value = raw.value() == null ? "" : raw.value();
        String fingerprint = fingerprint(value);
        boolean sensitive = raw.declaredSecret()
                || KeyPattern.anyMatch(sensitiveKeys, key)
                || looksLikeCredential(value);
        String display = sensitive ? MASK : truncate(value);
        return new ConfigEntry(key, display, fingerprint, sensitive);
    }

    boolean looksLikeCredential(String value) {
        return value.length() >= entropyMinLength
                && !value.contains(" ")          // prose and sentences are not keys
                && !value.contains("://")        // URLs are long but not secret by themselves
                && shannonEntropy(value) >= entropyThreshold;
    }

    /** Bits of entropy per character. Random base64 is about 5.5-6; English words about 3-4. */
    public static double shannonEntropy(String s) {
        if (s.isEmpty()) {
            return 0;
        }
        Map<Character, Integer> counts = new HashMap<>();
        for (char c : s.toCharArray()) {
            counts.merge(c, 1, Integer::sum);
        }
        double entropy = 0;
        for (int count : counts.values()) {
            double p = (double) count / s.length();
            entropy -= p * (Math.log(p) / Math.log(2));
        }
        return entropy;
    }

    String fingerprint(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(salt, "HmacSHA256"));
            byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private static String truncate(String value) {
        return value.length() <= MAX_DISPLAY_LENGTH ? value : value.substring(0, MAX_DISPLAY_LENGTH) + "…";
    }
}
