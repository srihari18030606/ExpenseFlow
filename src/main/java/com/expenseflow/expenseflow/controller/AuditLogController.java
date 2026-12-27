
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
@PreAuthorize("hasAnyRole('MANAGER', 'FINANCE_ADMIN')")
public class AuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping
    public List<AuditLogResponse> getAllAuditLogs() {
        return auditLogService.getAllAuditLogs();
    }

    @GetMapping("/expense/{expenseId}")
    public List<AuditLogResponse> getExpenseAuditLogs(
            @PathVariable Long expenseId) {

        return auditLogService.getExpenseAuditLogs(expenseId);
    }
}
