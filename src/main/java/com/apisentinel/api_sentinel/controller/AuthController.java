package com.apisentinel.api_sentinel.controller;

import com.apisentinel.api_sentinel.dto.LoginRequest;
import com.apisentinel.api_sentinel.dto.UserResponse;
import com.apisentinel.api_sentinel.exception.RateLimitExceededException;
import com.apisentinel.api_sentinel.security.AuditService;
import com.apisentinel.api_sentinel.security.RateLimiterService;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final RateLimiterService rateLimiterService;
    private final AuditService auditService;

    public AuthController(AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          RateLimiterService rateLimiterService,
                          AuditService auditService) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.rateLimiterService = rateLimiterService;
        this.auditService = auditService;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request,
                                   HttpServletRequest httpRequest,
                                   HttpServletResponse httpResponse) {
        String normalizedEmail = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        String rateKey = httpRequest.getRemoteAddr() + "|" + normalizedEmail;
        if (!rateLimiterService.allowLoginAttempt(rateKey)) {
            auditService.recordAnonymous(normalizedEmail, "LOGIN_RATE_LIMITED", "ip=" + httpRequest.getRemoteAddr());
            throw new RateLimitExceededException("Too many login attempts; please try again later");
        }

        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
            );
            rateLimiterService.resetLoginAttempts(rateKey);

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, httpRequest, httpResponse);

            SentinelUserDetails user = (SentinelUserDetails) auth.getPrincipal();
            auditService.record(user, "LOGIN_SUCCESS", "AUTH", user.getId(), null);

            return ResponseEntity.ok(new UserResponse(user.getId(), user.getEmail(), user.isEnabled(), user.getRoles()));
        } catch (AuthenticationException ex) {
            auditService.recordAnonymous(normalizedEmail, "LOGIN_FAILED", null);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("status", 401, "error", "Unauthorized", "message", "Invalid credentials"));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal SentinelUserDetails user,
                                       HttpServletRequest request) {
        if (user != null) {
            auditService.record(user, "LOGOUT", "AUTH", user.getId(), null);
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal SentinelUserDetails user) {
        return new UserResponse(user.getId(), user.getEmail(), user.isEnabled(), user.getRoles());
    }
}
