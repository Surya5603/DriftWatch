package com.driftwatch.core.model;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Case-insensitive glob matcher for property keys. {@code *} matches any run of characters.
 * <pre>
 *   "*.url"       matches "db.url", "payments.gateway.url"
 *   "*password*"  matches "db.password", "smtp.password-file"
 * </pre>
 */
public final class KeyPattern {

    private final String glob;
    private final Pattern regex;

    private KeyPattern(String glob) {
        this.glob = glob;
        StringBuilder sb = new StringBuilder();
        for (String part : glob.toLowerCase(Locale.ROOT).split("\\*", -1)) {
            if (!sb.isEmpty()) {
                sb.append(".*");
            }
            sb.append(Pattern.quote(part));
        }
        this.regex = Pattern.compile(sb.toString());
    }

    public static KeyPattern of(String glob) {
        return new KeyPattern(glob);
    }

    public static List<KeyPattern> all(List<String> globs) {
        return globs == null ? List.of() : globs.stream().map(KeyPattern::of).toList();
    }

    public static boolean anyMatch(List<KeyPattern> patterns, String key) {
        return patterns.stream().anyMatch(p -> p.matches(key));
    }

    public boolean matches(String key) {
        return key != null && regex.matcher(key.toLowerCase(Locale.ROOT)).matches();
    }

    @Override
    public String toString() {
        return glob;
    }
}
