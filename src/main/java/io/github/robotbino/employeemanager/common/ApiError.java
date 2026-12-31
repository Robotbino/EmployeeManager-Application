package io.github.robotbino.employeemanager.common;

import java.time.Instant;

/** The body of every error response the API writes itself. */
public record ApiError(Instant timestamp, int status, String message, String path) {
}
