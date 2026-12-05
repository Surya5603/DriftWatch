package com.driftwatch.core.guard;

import com.driftwatch.core.model.ConfigEntry;
import com.driftwatch.core.model.RawValue;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretMaskerTest {

    private final SecretMasker masker =
            new SecretMasker(List.of("*password*", "*secret*", "*token*", "*api-key*"), "test-salt", 4.0, 20);

    @Test
    void masksValuesWithSensitiveKeyNames() {
        ConfigEntry e = masker.mask("db.password", RawValue.plain("hunter2"));
        assertThat(e.sensitive()).isTrue();
        assertThat(e.display()).isEqualTo(SecretMasker.MASK);
        assertThat(e.display()).doesNotContain("hunter2");
    }

    @Test
    void masksHighEntropyValuesEvenUnderInnocentKeys() {
        ConfigEntry e = masker.mask("gateway.header", RawValue.plain("A7b9K2m5P8x3Q6v1"));
        assertThat(e.sensitive()).isTrue();
    }

    @Test
    void masksSourceDeclaredSecrets() {
        assertThat(masker.mask("anything", RawValue.secret("x")).sensitive()).isTrue();
    }

    @Test
    void keepsOrdinaryValuesAndUrlsVisible() {
        assertThat(masker.mask("feature.flags.mobile-boarding-pass", RawValue.plain("true")).display()).isEqualTo("true");
        ConfigEntry url = masker.mask("db.url", RawValue.plain("jdbc:postgresql://uat-db.internal:5432/checkin"));
        assertThat(url.sensitive()).isFalse();
    }

    @Test
    void fingerprintIsDeterministicAndHidesValue() {
        String a = masker.mask("k1", RawValue.plain("same")).fingerprint();
        String b = masker.mask("k2", RawValue.plain("same")).fingerprint();
        String c = masker.mask("k1", RawValue.plain("different")).fingerprint();
        assertThat(a).isEqualTo(b).hasSize(16).isNotEqualTo(c);
    }

    @Test
    void differentSaltGivesDifferentFingerprint() {
        var other = new SecretMasker(List.of(), "other-salt", 4.0, 20);
        assertThat(other.mask("k", RawValue.plain("v")).fingerprint())
                .isNotEqualTo(masker.mask("k", RawValue.plain("v")).fingerprint());
    }

    @Test
    void rawValueNeverPrintsItsContent() {
        assertThat(RawValue.plain("hunter2").toString()).doesNotContain("hunter2");
    }

    @Test
    void requiresSalt() {
        assertThatThrownBy(() -> new SecretMasker(List.of(), " ", 4.0, 20))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void entropyOfRepeatedCharIsZero() {
        assertThat(SecretMasker.shannonEntropy("aaaaaaaa")).isZero();
    }
}
