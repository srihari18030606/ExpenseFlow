
package com.expenseflow.expenseflow.repository;

import com.expenseflow.expenseflow.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Find user by email and fetch role.
    @EntityGraph(attributePaths = "role")
    Optional<User> findByEmail(String email);

    // Check whether email already exists.
    boolean existsByEmail(String email);

    // Get employees assigned to a manager.
    List<User> findByManager_UserId(Long managerId);

    // Get users by role.
    List<User> findByRole_RoleName(String roleName);
}
