package com.swapkart.repository;

import com.swapkart.entity.User;
import com.swapkart.enums.AccountStatus;
import com.swapkart.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByAccountStatus(AccountStatus status);

    long countByRole(Role role);

    @Query("""
            SELECT u FROM User u
            WHERE (:q IS NULL OR :q = ''
                OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(u.city) LIKE LOWER(CONCAT('%', :q, '%')))
            AND (:status IS NULL OR u.accountStatus = :status)
            ORDER BY u.createdAt DESC
            """)
    Page<User> searchUsers(@Param("q") String q, @Param("status") AccountStatus status, Pageable pageable);
}
