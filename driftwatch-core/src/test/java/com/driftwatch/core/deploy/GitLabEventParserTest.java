package com.driftwatch.core.deploy;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GitLabEventParserTest {

    @Test
    void parsesDeploymentHook() {
        Map<String, Object> payload = Map.of(
                "object_kind", "deployment",
                "status", "success",
                "environment", "uat",
                "short_sha", "a1b2c3d",
                "deployable_url", "https://gitlab.example.com/jobs/42",
                "project", Map.of("name", "checkin-service"),
                "user", Map.of("username", "surya"));

        var d = GitLabEventParser.parse(payload).orElseThrow();

        assertThat(d.service()).isEqualTo("checkin-service");
        assertThat(d.environment()).isEqualTo("uat");
        assertThat(d.version()).isEqualTo("a1b2c3d");
        assertThat(d.actor()).isEqualTo("surya");
    }

    @Test
    void ignoresOtherEventKindsAndIncompletePayloads() {
        assertThat(GitLabEventParser.parse(Map.of("object_kind", "push"))).isEmpty();
        assertThat(GitLabEventParser.parse(Map.of("object_kind", "deployment"))).isEmpty();
        assertThat(GitLabEventParser.parse(null)).isEmpty();
    }
}
