package com.driftwatch.core.source;

import com.driftwatch.core.config.DriftwatchProperties.Target;
import com.driftwatch.core.model.RawValue;
import com.driftwatch.core.model.SourceType;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParametersByPathRequest;
import software.amazon.awssdk.services.ssm.model.Parameter;
import software.amazon.awssdk.services.ssm.model.ParameterType;

import java.util.Map;
import java.util.TreeMap;

/**
 * Reads every parameter under a Parameter Store path, e.g. {@code /driftwatch/payments-service/uat}.
 * <p>
 * {@code /driftwatch/payments-service/uat/gateway/timeout-ms} becomes key {@code gateway.timeout-ms}.
 * SecureString parameters are decrypted only so they can be fingerprinted; they're flagged
 * {@code declaredSecret} and masked right after.
 */
@Component
public class SsmConfigSource implements ConfigSource {

    private final SsmClient ssm;

    public SsmConfigSource(SsmClient ssm) {
        this.ssm = ssm;
    }

    @Override
    public SourceType type() {
        return SourceType.SSM;
    }

    @Override
    public Map<String, RawValue> fetch(Target target) {
        String path = target.ssmPath().replaceAll("/+$", "");
        var request = GetParametersByPathRequest.builder()
                .path(path)
                .recursive(true)
                .withDecryption(true)
                .build();
        try {
            Map<String, RawValue> result = new TreeMap<>();
            // The paginator transparently follows NextToken (max 10 params per AWS page).
            for (Parameter p : ssm.getParametersByPathPaginator(request).parameters()) {
                String key = p.name().substring(path.length()).replaceAll("^/+", "").replace('/', '.');
                boolean secret = p.type() == ParameterType.SECURE_STRING;
                result.put(key, new RawValue(p.value(), secret));
            }
            return result;
        } catch (SdkException e) {
            throw new SourceUnavailableException("Parameter Store unreachable for " + path, e);
        }
    }
}
