package com.apisentinel.api_sentinel.dto;

import com.apisentinel.api_sentinel.entity.RoleName;
import java.util.Set;

public record UserResponse(
        Long id,
        String email,
        boolean enabled,
        Set<RoleName> roles
) {
}
