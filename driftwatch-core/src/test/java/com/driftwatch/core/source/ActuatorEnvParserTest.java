package com.driftwatch.core.source;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ActuatorEnvParserTest {

    @Test
    void keepsOnlyConfigFileSourcesAndRespectsPrecedence() {
        Map<String, Object> env = Map.of(
                "activeProfiles", List.of("uat"),
                "propertySources", List.of(
                        Map.of("name", "systemEnvironment",
                                "properties", Map.of("PATH", Map.of("value", "/usr/bin"))),
                        Map.of("name", "Config resource 'class path resource [application-uat.yml]' via location 'optional:classpath:/'",
                                "properties", Map.of("payments.timeout-ms", Map.of("value", 1500, "origin", "line 3"))),
                        Map.of("name", "Config resource 'class path resource [application.yml]' via location 'optional:classpath:/'",
                                "properties", Map.of(
                                        "payments.timeout-ms", Map.of("value", 3000),
                                        "checkin.window-hours", Map.of("value", 48)))));

        Map<String, String> result = ActuatorEnvParser.parse(env);

        assertThat(result)
                .containsEntry("payments.timeout-ms", "1500")   // profile file overrides base file
                .containsEntry("checkin.window-hours", "48")
                .doesNotContainKey("PATH");                     // OS env vars are noise
    }

    @Test
    void handlesMissingOrMalformedBody() {
        assertThat(ActuatorEnvParser.parse(null)).isEmpty();
        assertThat(ActuatorEnvParser.parse(Map.of("propertySources", "oops"))).isEmpty();
    }
}
