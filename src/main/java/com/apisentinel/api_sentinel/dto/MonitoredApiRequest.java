package com.apisentinel.api_sentinel.dto;

import jakarta.validation.constraints.*;

public record MonitoredApiRequest(
        @NotBlank @Size(min = 1, max = 120) String name,
        @NotBlank @Size(max = 2048) String url,
        @NotBlank @Pattern(regexp = "GET|HEAD", message = "httpMethod must be GET or HEAD") String httpMethod,
        @NotNull @Min(30) @Max(86400) Integer intervalSeconds,
        @NotNull @Min(500) @Max(15000) Integer timeoutMs,
        @Size(max = 100) String expectedStatusCodes,
        @Size(max = 255) String expectedBodySubstring,
        Boolean enabled
) {
}
