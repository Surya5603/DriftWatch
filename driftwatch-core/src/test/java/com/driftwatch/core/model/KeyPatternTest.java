package com.driftwatch.core.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KeyPatternTest {

    @Test
    void globMatchesCaseInsensitively() {
        assertThat(KeyPattern.of("*.url").matches("Payments.Gateway.URL")).isTrue();
        assertThat(KeyPattern.of("*password*").matches("smtp.password-file")).isTrue();
        assertThat(KeyPattern.of("server.port").matches("server.port")).isTrue();
    }

    @Test
    void doesNotOverMatch() {
        assertThat(KeyPattern.of("*.url").matches("urls")).isFalse();
        assertThat(KeyPattern.of("server.port").matches("server.ports")).isFalse();
        assertThat(KeyPattern.of("a.b").matches("aXb")).isFalse(); // dot is literal, not regex "any char"
    }
}
