package com.driftwatch.core.deploy;

import com.driftwatch.core.config.DriftwatchProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Checks the shared secret sent by GitLab ({@code X-Gitlab-Token}) or a CI job.
 * Uses a constant-time comparison so response timing doesn't leak how many characters matched.
 */
@Component
public class WebhookTokenVerifier {

    private final byte[] expected;

    public WebhookTokenVerifier(DriftwatchProperties props) {
        String token = props.webhook().token();
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("driftwatch.webhook.token must be set");
        }
        this.expected = token.getBytes(StandardCharsets.UTF_8);
    }

    public void verify(String provided) {
        byte[] actual = provided == null ? new byte[0] : provided.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid webhook token");
        }
    }
}
