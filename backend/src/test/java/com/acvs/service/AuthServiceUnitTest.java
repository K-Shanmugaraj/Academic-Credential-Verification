package com.acvs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.acvs.dto.AuthResponse;
import com.acvs.dto.LoginRequest;
import com.acvs.dto.RegisterRequest;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.exception.AccountNotActiveException;
import com.acvs.exception.DuplicateEmailException;
import com.acvs.exception.InvalidCredentialsException;
import com.acvs.exception.UnauthorizedRoleAssignmentException;
import com.acvs.repository.UserRepository;
import com.acvs.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceUnitTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtService jwtService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(10);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void registerHashesPasswordWithBcryptAndNormalizesEmail() {
        RegisterRequest request = new RegisterRequest(
                "Alice Student",
                "Alice@University.EDU",
                "StrongPass#2026",
                Role.STUDENT,
                null
        );

        when(userRepository.existsByEmailIgnoreCase("alice@university.edu")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any(User.class))).thenReturn("signed-jwt-token");
        when(jwtService.getExpirationMs()).thenReturn(3600000L);

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        org.mockito.Mockito.verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertThat(saved.getEmail()).isEqualTo("alice@university.edu");
        assertThat(saved.getPasswordHash()).isNotEqualTo("StrongPass#2026");
        assertThat(saved.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches("StrongPass#2026", saved.getPasswordHash())).isTrue();
        assertThat(saved.getRole()).isEqualTo(Role.STUDENT);
        assertThat(saved.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(response.accessToken()).isEqualTo("signed-jwt-token");
    }

    @Test
    void registerRejectsInstitutionSelfAssignment() {
        RegisterRequest request = new RegisterRequest(
                "Fake Registrar",
                "registrar@fake.edu",
                "StrongPass#2026",
                Role.INSTITUTION,
                "Fake University"
        );

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(UnauthorizedRoleAssignmentException.class);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest(
                "Bob Verifier",
                "bob@verifier.com",
                "StrongPass#2026",
                Role.VERIFIER,
                "Verifier Inc"
        );
        when(userRepository.existsByEmailIgnoreCase("bob@verifier.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void loginRejectsInvalidPassword() {
        User user = new User();
        user.setEmail("alice@university.edu");
        user.setPasswordHash(passwordEncoder.encode("CorrectPassword123"));
        user.setRole(Role.STUDENT);
        user.setStatus(AccountStatus.ACTIVE);

        when(userRepository.findByEmailIgnoreCase("alice@university.edu")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@university.edu", "WrongPassword")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginRejectsPendingInstitutionAccount() {
        User pendingInstitution = new User();
        pendingInstitution.setEmail("registrar@state.edu");
        pendingInstitution.setPasswordHash(passwordEncoder.encode("StrongPass#2026"));
        pendingInstitution.setRole(Role.INSTITUTION);
        pendingInstitution.setStatus(AccountStatus.PENDING_APPROVAL);

        when(userRepository.findByEmailIgnoreCase("registrar@state.edu"))
                .thenReturn(Optional.of(pendingInstitution));

        assertThatThrownBy(() -> authService.login(
                new LoginRequest("registrar@state.edu", "StrongPass#2026")
        )).isInstanceOf(AccountNotActiveException.class);
    }
}
