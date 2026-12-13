package com.acvs.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.acvs.entity.AccountStatus;
import com.acvs.entity.Role;
import com.acvs.entity.User;

/**
 * Repository for managing persistent user accounts and administrative queries.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(Role role);

    long countByRole(Role role);

    long countByStatus(AccountStatus status);

    long countByRoleAndStatus(Role role, AccountStatus status);

    long countByRoleAndStatusAndTrustedIssuer(Role role, AccountStatus status, boolean trustedIssuer);

    @Query("""
            SELECT u FROM User u
            WHERE (:role IS NULL OR u.role = :role)
              AND (:status IS NULL OR u.status = :status)
              AND (:search IS NULL OR :search = '' OR
                   LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(COALESCE(u.organizationName, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY u.createdAt DESC
            """)
    List<User> searchUsers(
            @Param("role") Role role,
            @Param("status") AccountStatus status,
            @Param("search") String search
    );
}
