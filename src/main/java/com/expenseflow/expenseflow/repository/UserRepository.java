package com.expenseflow.expenseflow.repository;

import com.expenseflow.expenseflow.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;

public interface UserRepository extends JpaRepository<User, Long> {

    @EntityGraph(attributePaths = "role")
Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByManager_UserId(Long managerId);

    List<User> findByRole_RoleName(String roleName);
}