package com.driftwatch.core.deploy;

import java.util.Map;
import java.util.Optional;

/**
 * Extracts a deployment from a GitLab "Deployment Hook" webhook payload.
 * Other GitLab event kinds (push, pipeline, merge_request) are ignored in Phase 1.
 */
public final class GitLabEventParser {

    /** A deployment that reached an environment. */
    public record Deployment(String service, String environment, String status, String version,
                             String actor, String url) {}

    private GitLabEventParser() {}

    public static Optional<Deployment> parse(Map<String, Object> payload) {
        if (payload == null || !"deployment".equals(payload.get("object_kind"))) {
            return Optional.empty();
        }
        String service = str(nested(payload, "project"), "name");
        String environment = str(payload, "environment");
        if (service == null || environment == null) {
            return Optional.empty();
        }
        String version = firstNonNull(str(payload, "short_sha"), str(payload, "ref"));
        return Optional.of(new Deployment(
                service,
                environment,
                firstNonNull(str(payload, "status"), "unknown"),
                version,
                str(nested(payload, "user"), "username"),
                str(payload, "deployable_url")));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> nested(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    private static String str(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v == null ? null : String.valueOf(v);
    }

    private static String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }
}
