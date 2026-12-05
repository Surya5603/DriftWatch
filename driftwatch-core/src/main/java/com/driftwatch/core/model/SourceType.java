package com.driftwatch.core.model;

/** Where a target's configuration is read from. */
public enum SourceType {
    /** Spring Boot Actuator {@code /actuator/env} endpoint of a running service. */
    ACTUATOR,
    /** AWS Systems Manager Parameter Store path (LocalStack in local dev). */
    SSM
}
