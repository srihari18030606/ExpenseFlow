
package com.expenseflow.expenseflow.controller;

import com.expenseflow.expenseflow.dto.response.AuditLogResponse;
import com.expenseflow.expenseflow.service.AuditLogService;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogService auditLogService;

    // Only finance administrators can view all audit logs.
    @GetMapping
    @PreAuthorize("hasRole('FINANCE_ADMIN')")
    public List<AuditLogResponse> getAllAuditLogs() {

        return auditLogService.getAllAuditLogs();
    }

    // Finance administrators and managers can request expense logs.
    // Manager ownership must also be checked in the service.
    @GetMapping("/expense/{expenseId}")
    @PreAuthorize("hasAnyRole('MANAGER', 'FINANCE_ADMIN')")
    public List<AuditLogResponse> getExpenseAuditLogs(
            @PathVariable Long expenseId) {

        return auditLogService.getExpenseAuditLogs(expenseId);
    }
}
