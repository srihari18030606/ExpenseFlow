
package com.expenseflow.expenseflow.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/test/roles")
public class RoleTestController {

    // Only EMPLOYEE can access
    @GetMapping("/employee")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public Map<String, String> employeeAccess() {

        return Map.of(
                "message", "Employee access granted",
                "role", "EMPLOYEE"
        );
    }

    // Only MANAGER can access
    @GetMapping("/manager")
    @PreAuthorize("hasRole('MANAGER')")
    public Map<String, String> managerAccess() {

        return Map.of(
                "message", "Manager access granted",
                "role", "MANAGER"
        );
    }

    // Only FINANCE_ADMIN can access
    @GetMapping("/finance")
    @PreAuthorize("hasRole('FINANCE_ADMIN')")
    public Map<String, String> financeAccess() {

        return Map.of(
                "message", "Finance admin access granted",
                "role", "FINANCE_ADMIN"
        );
    }
}
