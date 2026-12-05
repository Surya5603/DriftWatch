package com.driftwatch.core.source;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the JSON of Spring Boot's {@code /actuator/env} (already parsed into maps) into a flat
 * {@code key -> value} map.
 * <p>
 * {@code /env} returns every property source: system properties, OS environment variables
 * (PATH, HOSTNAME...) and the application's own config files. Only the config-file sources
 * are what teams change and what drifts, so the others are skipped. Property sources are listed
 * highest precedence first, so the first occurrence of a key wins, matching what the
 * application actually sees.
 */
public final class ActuatorEnvParser {

    /** Spring Boot 3/4 names config-file sources "Config resource '...'"; Boot 2 used "applicationConfig: [...]". */
    private static final List<String> CONFIG_SOURCE_MARKERS = List.of("Config resource", "applicationConfig");

    private ActuatorEnvParser() {}

    @SuppressWarnings("unchecked")
    public static Map<String, String> parse(Map<String, Object> envJson) {
        Map<String, String> result = new LinkedHashMap<>();
        Object sources = envJson == null ? null : envJson.get("propertySources");
        if (!(sources instanceof List<?> list)) {
            return result;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> source)) {
                continue;
            }
            String name = String.valueOf(source.get("name"));
            if (CONFIG_SOURCE_MARKERS.stream().noneMatch(name::contains)) {
                continue;
            }
            Object props = source.get("properties");
            if (!(props instanceof Map<?, ?> properties)) {
                continue;
            }
            for (var prop : ((Map<String, Object>) properties).entrySet()) {
                if (result.containsKey(prop.getKey())) {
                    continue; // a higher-precedence source already set it
                }
                Object holder = prop.getValue();
                Object value = holder instanceof Map<?, ?> m ? m.get("value") : holder;
                result.put(prop.getKey(), value == null ? "" : String.valueOf(value));
            }
        }
        return result;
    }
}
