package com.driftwatch.core.source;

import com.driftwatch.core.config.DriftwatchProperties.Target;
import com.driftwatch.core.model.RawValue;
import com.driftwatch.core.model.SourceType;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reads a running Spring Boot service's effective config from {@code GET {url}/actuator/env}.
 * <p>
 * The target must expose the env endpoint with values visible (see demo-checkin-service). In real
 * deployments that endpoint sits behind the management port or network policy, never public.
 */
@Component
public class ActuatorConfigSource implements ConfigSource {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public ActuatorConfigSource() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public SourceType type() {
        return SourceType.ACTUATOR;
    }

    @Override
    public Map<String, RawValue> fetch(Target target) {
        String url = target.url().replaceAll("/+$", "") + "/actuator/env";
        try {
            Map<String, Object> body = restClient.get().uri(url).retrieve().body(JSON_MAP);
            Map<String, RawValue> result = new LinkedHashMap<>();
            ActuatorEnvParser.parse(body).forEach((k, v) -> result.put(k, RawValue.plain(v)));
            return result;
        } catch (RestClientException e) {
            throw new SourceUnavailableException("Actuator unreachable at " + url, e);
        }
    }
}
