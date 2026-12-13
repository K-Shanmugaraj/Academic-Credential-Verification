package com.acvs.config;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.repository.UserRepository;
import com.acvs.service.AuditLogService;

/**
 * Provisions an initial ROLE_ADMIN account from environment variables on startup
 * when configured and no administrator exists yet. Never hardcodes credentials.
 */
@Component
public class AdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final String bootstrapEmail;
    private final String bootstrapPassword;
    private final String bootstrapFullName;

    public AdminBootstrapInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService,
            @Value("${app.admin.bootstrap.email:}") String bootstrapEmail,
            @Value("${app.admin.bootstrap.password:}") String bootstrapPassword,
            @Value("${app.admin.bootstrap.full-name:System Administrator}") String bootstrapFullName
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
        this.bootstrapEmail = bootstrapEmail;
        this.bootstrapPassword = bootstrapPassword;
        this.bootstrapFullName = bootstrapFullName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (bootstrapEmail == null || bootstrapEmail.isBlank()
                || bootstrapPassword == null || bootstrapPassword.isBlank()) {
            return;
        }

        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }

        if (bootstrapPassword.length() < 8) {
            throw new IllegalStateException("ADMIN_BOOTSTRAP_PASSWORD must be at least 8 characters");
        }

        String normalizedEmail = bootstrapEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.warn("Skipping admin bootstrap because email {} is already registered", normalizedEmail);
            return;
        }

        User admin = new User();
        admin.setFullName(bootstrapFullName == null || bootstrapFullName.isBlank()
                ? "System Administrator"
                : bootstrapFullName.trim());
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(bootstrapPassword));
        admin.setRole(Role.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        admin.setTrustedIssuer(false);

        User saved = userRepository.save(admin);
        auditLogService.recordAction(
                "ADMIN_BOOTSTRAP",
                "SYSTEM",
                saved,
                "Initial administrator account provisioned from environment configuration"
        );
        log.info("Provisioned initial ROLE_ADMIN account for {}", normalizedEmail);
    }
}
