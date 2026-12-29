
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.request.LoginRequest;
import com.expenseflow.expenseflow.dto.request.RegisterRequest;
import com.expenseflow.expenseflow.dto.response.LoginResponse;
import com.expenseflow.expenseflow.dto.response.RegisterResponse;

import com.expenseflow.expenseflow.entity.Role;
import com.expenseflow.expenseflow.entity.User;

import com.expenseflow.expenseflow.exception.EmailAlreadyExistsException;
import com.expenseflow.expenseflow.exception.InvalidCredentialsException;

import com.expenseflow.expenseflow.repository.RoleRepository;
import com.expenseflow.expenseflow.repository.UserRepository;
import com.expenseflow.expenseflow.security.JwtService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // Authenticate an existing user.
    @Transactional(readOnly = true)
    public LoginResponse loginUser(LoginRequest request) {

        if (request == null ||
                request.getEmail() == null ||
                request.getEmail().isBlank() ||
                request.getPassword() == null ||
                request.getPassword().isBlank()) {

            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Invalid email or password"
                        )
                );

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPasswordHash())) {

            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        if (user.getRole() == null ||
                user.getRole().getRoleName() == null) {

            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        String role = user.getRole().getRoleName();

        String token = jwtService.generateToken(email, role);

        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs() / 1000,
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                role
        );
    }

    // Register a new employee.
    @Transactional
    public RegisterResponse registerUser(RegisterRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Registration request is required"
            );
        }

        if (request.getEmail() == null ||
                request.getEmail().isBlank()) {

            throw new IllegalArgumentException("Email is required");
        }

        if (request.getFullName() == null ||
                request.getFullName().isBlank()) {

            throw new IllegalArgumentException("Full name is required");
        }

        if (request.getPassword() == null ||
                request.getPassword().isBlank()) {

            throw new IllegalArgumentException("Password is required");
        }

        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        String fullName = request.getFullName().trim();

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(
                    "Email is already registered"
            );
        }

        Role employeeRole = roleRepository
                .findByRoleName("EMPLOYEE")
                .orElseThrow(() ->
                        new IllegalStateException(
                                "EMPLOYEE role not found"
                        )
                );

        User user = new User();

        user.setFullName(fullName);
        user.setEmail(email);

        user.setPasswordHash(
                passwordEncoder.encode(request.getPassword())
        );

        user.setRole(employeeRole);
        user.setIsActive(true);

        try {
            User savedUser = userRepository.saveAndFlush(user);

            return new RegisterResponse(
                    savedUser.getUserId(),
                    savedUser.getFullName(),
                    savedUser.getEmail(),
                    savedUser.getRole().getRoleName(),
                    "Registration successful"
            );

        } catch (DataIntegrityViolationException exception) {

            throw new EmailAlreadyExistsException(
                    "Email is already registered"
            );
        }
    }
}
