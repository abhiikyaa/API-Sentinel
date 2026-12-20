package com.apisentinel.api_sentinel.exception;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String requestId,
        Map<String, String> fieldErrors
) {
}
