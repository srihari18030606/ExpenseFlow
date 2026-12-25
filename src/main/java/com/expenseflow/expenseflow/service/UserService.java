
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.request.RegisterRequest;
import com.expenseflow.expenseflow.dto.response.RegisterResponse;
import com.expenseflow.expenseflow.entity.Role;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.exception.EmailAlreadyExistsException;
import com.expenseflow.expenseflow.repository.RoleRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.expenseflow.expenseflow.exception.EmailAlreadyExistsException;

import com.expenseflow.expenseflow.dto.request.LoginRequest;
import com.expenseflow.expenseflow.dto.response.LoginResponse;
import com.expenseflow.expenseflow.exception.InvalidCredentialsException;
import com.expenseflow.expenseflow.security.JwtService;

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



@Transactional(readOnly = true)
public LoginResponse loginUser(LoginRequest request) {

    // 1. Normalize email
    String email = request.getEmail().trim().toLowerCase();

    // 2. Find user by email
    User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new InvalidCredentialsException(
                            "Invalid email or password"));

    // 3. Check account status
    if (!Boolean.TRUE.equals(user.getIsActive())) {
        throw new InvalidCredentialsException(
                "Invalid email or password");
    }

    // 4. Verify password using BCrypt
    if (!passwordEncoder.matches(
            request.getPassword(),
            user.getPasswordHash())) {

        throw new InvalidCredentialsException(
                "Invalid email or password");
    }

    // 5. Get user role
    String role = user.getRole().getRoleName();

    // 6. Generate JWT
    String token = jwtService.generateToken(email, role);

    // 7. Return login response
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


    @Transactional
    public RegisterResponse registerUser(RegisterRequest request) {

        // 1. Normalize email
        String email = request.getEmail().trim().toLowerCase();

        // 2. Check whether email already exists
        if (userRepository.existsByEmail(email)) {
    throw new EmailAlreadyExistsException(
            "Email is already registered");
}

        // 3. Fetch EMPLOYEE role
        Role employeeRole = roleRepository
                .findByRoleName("EMPLOYEE")
                .orElseThrow(() -> new IllegalStateException(
                        "EMPLOYEE role not found"));

        // 4. Create new user
        User user = new User();

        user.setFullName(request.getFullName().trim());
        user.setEmail(email);

        // 5. Encrypt password
        user.setPasswordHash(
                passwordEncoder.encode(request.getPassword()));

        // 6. Assign employee role
        user.setRole(employeeRole);

        // 7. Activate account
        user.setIsActive(true);

        // 8. Save user in database
        User savedUser = userRepository.save(user);

        // 9. Return response without password
        return new RegisterResponse(
                savedUser.getUserId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getRole().getRoleName(),
                "Registration successful"
        );
    }
}
