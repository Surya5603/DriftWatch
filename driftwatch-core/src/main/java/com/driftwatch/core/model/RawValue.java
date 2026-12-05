package com.driftwatch.core.model;

/**
 * A config value exactly as fetched from a source, before masking.
 * <p>
 * Never persisted and never logged. {@link com.driftwatch.core.guard.SecretMasker}
 * turns it into a {@link ConfigEntry}, which is safe to store.
 *
 * @param value          the raw value (may be a secret)
 * @param declaredSecret true when the source itself marks it secret (e.g. SSM SecureString)
 */
public record RawValue(String value, boolean declaredSecret) {

    public static RawValue plain(String value) {
        return new RawValue(value, false);
    }

    public static RawValue secret(String value) {
        return new RawValue(value, true);
    }

    @Override
    public String toString() {
        return "RawValue[redacted]"; // stops secrets leaking through accidental logging
    }
}
