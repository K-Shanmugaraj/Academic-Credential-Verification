package com.acvs.service;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acvs.dto.AuthResponse;
import com.acvs.dto.InstitutionApplicationRequest;
import com.acvs.dto.InstitutionApplicationResponse;
import com.acvs.dto.LoginRequest;
import com.acvs.dto.RegisterRequest;
import com.acvs.dto.UserResponse;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.exception.AccountNotActiveException;
import com.acvs.exception.DuplicateEmailException;
import com.acvs.exception.InvalidCredentialsException;
import com.acvs.exception.ResourceNotFoundException;
import com.acvs.exception.UnauthorizedRoleAssignmentException;
import com.acvs.repository.UserRepository;
import com.acvs.security.CustomUserDetails;
import com.acvs.security.JwtService;

/**
 * Handles user registration, controlled institution onboarding requests, login, and profile retrieval.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() == Role.INSTITUTION || request.role() == Role.ADMIN) {
            throw new UnauthorizedRoleAssignmentException(
                    "Self-registration as " + request.role().name()
                            + " is not permitted. Restricted roles require controlled provisioning."
            );
        }

        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email is already registered");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setStatus(AccountStatus.ACTIVE);
        user.setTrustedIssuer(false);
        user.setOrganizationName(trimToNull(request.organizationName()));

        User saved = userRepository.save(user);
        return buildAuthResponse(saved);
    }

    @Transactional
    public InstitutionApplicationResponse submitInstitutionApplication(InstitutionApplicationRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email is already registered");
        }

        User applicant = new User();
        applicant.setFullName(request.fullName().trim());
        applicant.setEmail(normalizedEmail);
        applicant.setPasswordHash(passwordEncoder.encode(request.password()));
        applicant.setRole(Role.INSTITUTION);
        applicant.setStatus(AccountStatus.PENDING_APPROVAL);
        applicant.setTrustedIssuer(false);
        applicant.setOrganizationName(request.organizationName().trim());

        User saved = userRepository.save(applicant);
        return new InstitutionApplicationResponse(
                "Institution onboarding request submitted and pending administrative approval",
                UserResponse.from(saved)
        );
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (user.getStatus() == AccountStatus.PENDING_APPROVAL) {
            throw new AccountNotActiveException("Your institution account is pending verification approval");
        }
        if (user.getStatus() == AccountStatus.REJECTED) {
            throw new AccountNotActiveException("Your institution onboarding request was rejected");
        }
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException("This account is not active");
        }

        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(CustomUserDetails principal) {
        User user = userRepository.findById(principal.getUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        return UserResponse.from(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        String token = jwtService.generateToken(user);
        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                UserResponse.from(user)
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
