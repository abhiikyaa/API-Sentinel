package com.apisentinel.api_sentinel.security;

import com.apisentinel.api_sentinel.entity.RoleName;
import com.apisentinel.api_sentinel.entity.User;
import com.apisentinel.api_sentinel.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.EnumSet;

/**
 * Optionally seeds an initial administrator ONLY when both environment variables
 * SENTINEL_BOOTSTRAP_ADMIN_EMAIL and SENTINEL_BOOTSTRAP_ADMIN_PASSWORD are provided.
 * No hardcoded or default passwords exist in source control.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final Environment environment;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapRunner(Environment environment,
                                UserRepository userRepository,
                                PasswordEncoder passwordEncoder) {
        this.environment = environment;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = environment.getProperty("SENTINEL_BOOTSTRAP_ADMIN_EMAIL");
        String password = environment.getProperty("SENTINEL_BOOTSTRAP_ADMIN_PASSWORD");
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }
        if (password.length() < 12) {
            log.warn("SENTINEL_BOOTSTRAP_ADMIN_PASSWORD ignored because it is shorter than 12 characters");
            return;
        }
        String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }
        User admin = new User(normalizedEmail, passwordEncoder.encode(password), EnumSet.of(RoleName.ADMIN, RoleName.USER));
        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN account from environment configuration");
    }
}
