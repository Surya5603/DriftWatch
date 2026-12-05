package com.driftwatch.core.deploy;

import com.driftwatch.core.deploy.GitLabEventParser.Deployment;
import com.driftwatch.core.timeline.EventType;
import com.driftwatch.core.timeline.TimelineEvent;
import com.driftwatch.core.timeline.TimelineService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Deployments land on the timeline so "what changed before the incident?" includes deploys.
 * <ul>
 *   <li>{@code POST /api/webhooks/gitlab}: GitLab Deployment Hook (Settings → Webhooks).</li>
 *   <li>{@code POST /api/deployments}: generic, for any CI tool (GitHub Actions, Jenkins) via curl.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api")
public class DeploymentController {

    public record DeployRequest(@NotBlank String service, @NotBlank String environment,
                                String version, String actor, String url) {}

    private final WebhookTokenVerifier verifier;
    private final TimelineService timeline;

    public DeploymentController(WebhookTokenVerifier verifier, TimelineService timeline) {
        this.verifier = verifier;
        this.timeline = timeline;
    }

    @PostMapping("/webhooks/gitlab")
    public ResponseEntity<Map<String, Object>> gitlab(
            @RequestHeader(value = "X-Gitlab-Token", required = false) String token,
            @RequestBody Map<String, Object> payload) {
        verifier.verify(token);
        return GitLabEventParser.parse(payload)
                .filter(d -> "success".equalsIgnoreCase(d.status()))
                .map(d -> ResponseEntity.status(HttpStatus.CREATED).body(Map.<String, Object>of("eventId", record(d).id())))
                .orElseGet(() -> ResponseEntity.accepted().body(Map.of("ignored", true)));
    }

    @PostMapping("/deployments")
    public ResponseEntity<Map<String, Object>> manual(
            @RequestHeader(value = "X-Gitlab-Token", required = false) String token,
            @Valid @RequestBody DeployRequest req) {
        verifier.verify(token);
        var d = new Deployment(req.service(), req.environment(), "success", req.version(), req.actor(), req.url());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("eventId", record(d).id()));
    }

    private TimelineEvent record(Deployment d) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("version", d.version());
        details.put("actor", d.actor());
        details.put("url", d.url());
        details.values().removeIf(java.util.Objects::isNull);
        String summary = "Deployed " + (d.version() == null ? "" : d.version() + " ")
                + (d.actor() == null ? "" : "by " + d.actor());
        return timeline.record(EventType.DEPLOYED, d.service(), d.environment(), summary.strip(), details);
    }
}
