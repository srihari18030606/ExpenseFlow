
package com.expenseflow.expenseflow.controller;

import com.expenseflow.expenseflow.dto.request.RegisterRequest;
import com.expenseflow.expenseflow.dto.response.RegisterResponse;
import com.expenseflow.expenseflow.service.UserService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.expenseflow.expenseflow.dto.request.LoginRequest;
import com.expenseflow.expenseflow.dto.response.LoginResponse;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        RegisterResponse response =
                userService.registerUser(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


@PostMapping("/login")
public ResponseEntity<LoginResponse> login(
        @Valid @RequestBody LoginRequest request) {

    LoginResponse response = userService.loginUser(request);

    return ResponseEntity.ok(response);
}

}
