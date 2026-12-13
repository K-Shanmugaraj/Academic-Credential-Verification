package com.acvs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.acvs.dto.UserResponse;
import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;
import com.acvs.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminServiceUnitTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogService auditLogService;

    private AdminService adminService;

    @BeforeEach
    void setUp() {
        adminService = new AdminService(userRepository, auditLogService);
    }

    @Test
    void approveInstitutionActivatesTrustedIssuerAndLogsAudit() {
        User institution = buildUser(10L, "registrar@uni.edu", Role.INSTITUTION, AccountStatus.PENDING_APPROVAL);
        institution.setOrganizationName("State University");

        when(userRepository.findById(10L)).thenReturn(Optional.of(institution));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse result = adminService.approveInstitution(10L, "admin@acvs.edu");

        assertThat(result.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(result.trustedIssuer()).isTrue();
        assertThat(result.reviewedBy()).isEqualTo("admin@acvs.edu");
        assertThat(result.reviewedAt()).isNotNull();
        verify(auditLogService).recordAction(
                eq("INSTITUTION_APPROVED"),
                eq("admin@acvs.edu"),
                eq(institution),
                any(String.class)
        );
    }

    @Test
    void rejectInstitutionStoresReasonAndLogsAudit() {
        User institution = buildUser(11L, "contact@unknown.org", Role.INSTITUTION, AccountStatus.PENDING_APPROVAL);
        institution.setOrganizationName("Unknown Institute");

        when(userRepository.findById(11L)).thenReturn(Optional.of(institution));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse result = adminService.rejectInstitution(11L, "Missing accreditation proof", "admin@acvs.edu");

        assertThat(result.status()).isEqualTo(AccountStatus.REJECTED);
        assertThat(result.trustedIssuer()).isFalse();
        assertThat(result.rejectionReason()).isEqualTo("Missing accreditation proof");
        assertThat(result.reviewedBy()).isEqualTo("admin@acvs.edu");
        verify(auditLogService).recordAction(
                eq("INSTITUTION_REJECTED"),
                eq("admin@acvs.edu"),
                eq(institution),
                any(String.class)
        );
    }

    @Test
    void updateUserStatusBlocksSelfDeactivationAndUnapprovedInstitutions() {
        User admin = buildUser(1L, "admin@acvs.edu", Role.ADMIN, AccountStatus.ACTIVE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> adminService.updateUserStatus(1L, AccountStatus.SUSPENDED, "admin@acvs.edu"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cannot deactivate their own account");

        User pendingInst = buildUser(2L, "pending@uni.edu", Role.INSTITUTION, AccountStatus.PENDING_APPROVAL);
        when(userRepository.findById(2L)).thenReturn(Optional.of(pendingInst));

        assertThatThrownBy(() -> adminService.updateUserStatus(2L, AccountStatus.ACTIVE, "admin@acvs.edu"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("institution approval");
    }

    @Test
    void updateUserStatusSuspendsAndReactivatesStudentWithAuditLogs() {
        User student = buildUser(5L, "student@uni.edu", Role.STUDENT, AccountStatus.ACTIVE);
        when(userRepository.findById(5L)).thenReturn(Optional.of(student));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse suspended = adminService.updateUserStatus(5L, AccountStatus.SUSPENDED, "admin@acvs.edu");
        assertThat(suspended.status()).isEqualTo(AccountStatus.SUSPENDED);
        verify(auditLogService).recordAction(eq("USER_DEACTIVATED"), eq("admin@acvs.edu"), eq(student), any(String.class));

        UserResponse activated = adminService.updateUserStatus(5L, AccountStatus.ACTIVE, "admin@acvs.edu");
        assertThat(activated.status()).isEqualTo(AccountStatus.ACTIVE);
        verify(auditLogService).recordAction(eq("USER_ACTIVATED"), eq("admin@acvs.edu"), eq(student), any(String.class));
    }

    private User buildUser(Long id, String email, Role role, AccountStatus status) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPasswordHash("$2a$12$dummyhash0000000000000000000000000000000000000000");
        user.setRole(role);
        user.setStatus(status);
        return user;
    }
}
