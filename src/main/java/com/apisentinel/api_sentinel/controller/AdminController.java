package com.apisentinel.api_sentinel.controller;

import com.apisentinel.api_sentinel.dto.AuditEventResponse;
import com.apisentinel.api_sentinel.dto.CreateUserRequest;
import com.apisentinel.api_sentinel.dto.PageResponse;
import com.apisentinel.api_sentinel.dto.UserResponse;
import com.apisentinel.api_sentinel.entity.User;
import com.apisentinel.api_sentinel.exception.ConflictException;
import com.apisentinel.api_sentinel.mapper.ApiMapper;
import com.apisentinel.api_sentinel.repository.AuditEventRepository;
import com.apisentinel.api_sentinel.repository.UserRepository;
import com.apisentinel.api_sentinel.security.AuditService;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserRepository userRepository;
    private final AuditEventRepository auditEventRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public AdminController(UserRepository userRepository,
                           AuditEventRepository auditEventRepository,
                           PasswordEncoder passwordEncoder,
                           AuditService auditService) {
        this.userRepository = userRepository;
        this.auditEventRepository = auditEventRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @PostMapping("/users")
    public ResponseEntity<UserResponse> createUser(@AuthenticationPrincipal SentinelUserDetails actor,
                                                   @Valid @RequestBody CreateUserRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("User with this email already exists");
        }
        User user = new User(normalizedEmail, passwordEncoder.encode(request.password()), request.roles());
        User saved = userRepository.save(user);
        auditService.record(actor, "USER_CREATED", "USER", saved.getId(), "roles=" + saved.getRoles());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiMapper.toUserResponse(saved));
    }

    @GetMapping("/audit-events")
    public PageResponse<AuditEventResponse> auditEvents(@RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "50") int size) {
        int clampedSize = size <= 0 ? 50 : Math.min(size, 100);
        return PageResponse.from(
                auditEventRepository.findAllByOrderByOccurredAtDesc(PageRequest.of(Math.max(0, page), clampedSize))
                        .map(ApiMapper::toAuditEventResponse)
        );
    }
}
