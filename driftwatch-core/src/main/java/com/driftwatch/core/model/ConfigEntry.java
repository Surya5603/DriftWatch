package com.driftwatch.core.model;

/**
 * One masked configuration entry, safe to persist and show in the UI.
 *
 * @param key         property key, e.g. {@code payments.timeout-ms}
 * @param display     value to show; {@code ******} for sensitive entries
 * @param fingerprint salted HMAC-SHA256 of the raw value (16 hex chars). Lets us detect
 *                    that a secret changed or differs between environments without storing it.
 * @param sensitive   whether the value was treated as a secret
 */
public record ConfigEntry(String key, String display, String fingerprint, boolean sensitive) {

    /** Short label used in drift reports, e.g. {@code ****** (fp:3fa9c1)}. */
    public String label() {
        return sensitive ? display + " (fp:" + fingerprint.substring(0, 6) + ")" : display;
    }
}
