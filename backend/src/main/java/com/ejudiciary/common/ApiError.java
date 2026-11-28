package com.ejudiciary.common;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Standard error body for every failed request (ARCHITECTURE.md section 4):
 * { "timestamp", "status", "error", "message", "details": [..] }.
 * The timestamp is an ISO-8601 string in the application timezone (Asia/Karachi).
 */
public record ApiError(String timestamp, int status, String error, String message, List<String> details) {

    public static ApiError of(Clock clock, int status, String error, String message, List<String> details) {
        String now = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(OffsetDateTime.now(clock));
        return new ApiError(now, status, error, message, details == null ? List.of() : List.copyOf(details));
    }
}
