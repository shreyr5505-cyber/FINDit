package com.shreyansh.hostelfinderbackend.config;

import com.shreyansh.hostelfinderbackend.entity.Role;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first ADMIN account from environment variables (ADMIN_EMAIL,
 * ADMIN_PASSWORD, optional ADMIN_FULL_NAME). Does nothing when they are unset
 * or when the account already exists. The password is never logged.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminSeeder implements ApplicationRunner {

    static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Value("${app.admin.full-name:Platform Admin}")
    private String adminFullName;

    @Override
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank()
                || adminPassword == null || adminPassword.isBlank()) {
            log.info("Admin bootstrap skipped: ADMIN_EMAIL / ADMIN_PASSWORD not set.");
            return;
        }

        if (adminPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "ADMIN_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }

        String email = adminEmail.trim();
        var existing = userRepository.findByEmail(email);
        if (existing.isPresent()) {
            if (existing.get().getRole() != Role.ADMIN) {
                log.warn("Admin bootstrap skipped: {} already exists with a non-ADMIN role.", email);
            } else {
                log.info("Admin bootstrap skipped: admin account already exists.");
            }
            return;
        }

        User admin = new User();
        admin.setFullName(adminFullName);
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);

        log.info("Admin bootstrap: created admin account for {}.", email);
    }
}
