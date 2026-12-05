package com.driftwatch.core.source;

/** A config source could not be reached or returned something unusable. */
public class SourceUnavailableException extends RuntimeException {

    public SourceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
