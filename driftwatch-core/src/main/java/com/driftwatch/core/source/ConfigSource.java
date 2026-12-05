package com.driftwatch.core.source;

import com.driftwatch.core.config.DriftwatchProperties.Target;
import com.driftwatch.core.model.RawValue;
import com.driftwatch.core.model.SourceType;

import java.util.Map;

/**
 * Strategy interface: one implementation per place config can live.
 * Adding a new source (Kubernetes ConfigMaps, Vault, Consul...) means adding one class.
 */
public interface ConfigSource {

    SourceType type();

    /**
     * Fetches the target's current configuration.
     *
     * @throws SourceUnavailableException when the source cannot be reached
     */
    Map<String, RawValue> fetch(Target target);
}
