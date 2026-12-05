package com.hostelfinder.config;

import com.hostelfinder.model.User;
import com.hostelfinder.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

/**
 * Seeds accounts on startup.
 *
 *  - Demo accounts (admin/user/owner @nestiq.in with well-known passwords) are created ONLY when
 *    app.seed.demo-users=true. That is on for local dev and tests, and OFF in the prod profile.
 *  - In production, set APP_ADMIN_EMAIL + APP_ADMIN_PASSWORD (min 12 chars) to create your first
 *    real admin. Nothing is created if they are not set.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class DataInitializer {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.demo-users:false}")
    private boolean seedDemoUsers;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Bean
    CommandLineRunner seedUsers() {
        return args -> {
            if (seedDemoUsers) {
                log.warn("Seeding DEMO users (admin123/user123/owner123). Never enable app.seed.demo-users in production.");
                createIfMissing("Admin User", "admin@nestiq.in", "admin123", User.Role.ADMIN, "+91-9000000001");
                createIfMissing("Test User", "user@nestiq.in", "user123", User.Role.USER, "+91-9000000002");
                createIfMissing("Hostel Owner", "owner@nestiq.in", "owner123", User.Role.OWNER, "+91-9000000003");
            }

            if (!adminEmail.isBlank() || !adminPassword.isBlank()) {
                if (adminEmail.isBlank() || adminPassword.length() < 12) {
                    log.error("APP_ADMIN_EMAIL / APP_ADMIN_PASSWORD ignored: email is required and the password must be at least 12 characters.");
                } else {
                    createIfMissing("Administrator", adminEmail.trim().toLowerCase(Locale.ROOT),
                            adminPassword, User.Role.ADMIN, null);
                }
            }
        };
    }

    private void createIfMissing(String name, String email, String rawPassword, User.Role role, String phone) {
        if (userRepository.existsByEmail(email)) {
            return;
        }
        userRepository.save(User.builder()
                .fullName(name)
                .email(email)
                .password(passwordEncoder.encode(rawPassword))
                .phoneNumber(phone)
                .role(role)
                .isActive(true)
                .build());
        log.info("Created {} account: {}", role, email);
    }
}
