package com.apisentinel.api_sentinel.dto;

import jakarta.validation.constraints.NotNull;

public record ToggleEnabledRequest(@NotNull Boolean enabled) {
}
