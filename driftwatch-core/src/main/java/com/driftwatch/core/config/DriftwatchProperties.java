package com.driftwatch.core.config;

import com.driftwatch.core.model.SourceType;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Objects;

/**
 * Everything under {@code driftwatch.*} in application.yml, bound to type-safe records.
 */
@ConfigurationProperties(prefix = "driftwatch")
public record DriftwatchProperties(
        List<Target> targets,
        String eventsTopic,
        Masking masking,
        Drift drift,
        Webhook webhook,
        Aws aws) {

    public DriftwatchProperties {
        targets = targets == null ? List.of() : List.copyOf(targets);
        eventsTopic = eventsTopic == null ? "driftwatch.events" : eventsTopic;
        masking = Objects.requireNonNullElseGet(masking, () -> new Masking(null, null, 0, 0));
        drift = Objects.requireNonNullElseGet(drift, () -> new Drift(null, null));
        webhook = Objects.requireNonNullElseGet(webhook, () -> new Webhook(null));
        aws = Objects.requireNonNullElseGet(aws, () -> new Aws(null, null));
    }

    /** One service in one environment that DriftWatch polls. */
    public record Target(String service, String environment, SourceType source, String url, String ssmPath) {
        public String id() {
            return service + "@" + environment;
        }
    }

    public record Masking(List<String> sensitiveKeyPatterns, String fingerprintSalt,
                          double entropyThreshold, int entropyMinLength) {
        public Masking {
            sensitiveKeyPatterns = sensitiveKeyPatterns == null
                    ? List.of("*password*", "*secret*", "*token*", "*api-key*", "*apikey*", "*credential*", "*private-key*")
                    : List.copyOf(sensitiveKeyPatterns);
            entropyThreshold = entropyThreshold <= 0 ? 4.0 : entropyThreshold;
            entropyMinLength = entropyMinLength <= 0 ? 20 : entropyMinLength;
        }
    }

    public record Drift(List<String> expectedToDiffer, List<String> ignoredKeys) {
        public Drift {
            expectedToDiffer = expectedToDiffer == null ? List.of() : List.copyOf(expectedToDiffer);
            ignoredKeys = ignoredKeys == null ? List.of() : List.copyOf(ignoredKeys);
        }
    }

    /** Shared secret that GitLab (or a CI job) must send in {@code X-Gitlab-Token}. */
    public record Webhook(String token) {}

    /** {@code endpoint} is set only for LocalStack; leave empty for real AWS. */
    public record Aws(String region, String endpoint) {
        public Aws {
            region = region == null || region.isBlank() ? "ap-south-1" : region;
        }
    }
}
