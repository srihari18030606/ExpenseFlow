
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.response.AuditLogResponse;
import com.expenseflow.expenseflow.entity.AuditLog;
import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.repository.AuditLogRepository;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;

    // Get the currently authenticated user.
    private User getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication.getName() == null ||
                "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        User user = userRepository.findByEmail(
                authentication.getName()
        ).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                )
        );

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Account is inactive"
            );
        }

        return user;
    }

    // Record an activity.
@Transactional
public void log(
        String action,
        String entityType,
        Long entityId,
        Map<String, Object> details) {

    if (action == null || action.isBlank()) {
        throw new IllegalArgumentException(
                "Audit action is required"
        );
    }

    if (entityType == null || entityType.isBlank()) {
        throw new IllegalArgumentException(
                "Audit entity type is required"
        );
    }

    if (entityId == null) {
        throw new IllegalArgumentException(
                "Audit entity ID is required"
        );
    }

    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    AuditLog auditLog = new AuditLog();

    if (authentication != null
            && authentication.isAuthenticated()
            && authentication.getName() != null
            && !"anonymousUser".equals(authentication.getName())) {

        User user = userRepository
                .findByEmail(authentication.getName())
                .orElse(null);

        auditLog.setUser(user);
    }

    auditLog.setAction(action.trim());
    auditLog.setEntityType(entityType.trim());
    auditLog.setEntityId(entityId);
    auditLog.setDetails(details);

    auditLogRepository.save(auditLog);
}


    // Retrieve all audit logs.
    // Only finance administrators can access this method.
    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAllAuditLogs() {

        User currentUser = getCurrentUser();

        if (currentUser.getRole() == null ||
                !"FINANCE_ADMIN".equals(
                        currentUser.getRole().getRoleName())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Finance administrator access required"
            );
        }

        return auditLogRepository
                .findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Retrieve audit logs for a particular expense.
    @Transactional(readOnly = true)
    public List<AuditLogResponse> getExpenseAuditLogs(Long expenseId) {

        User currentUser = getCurrentUser();

        if (expenseId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense ID is required"
            );
        }

        String roleName = currentUser.getRole() != null
                ? currentUser.getRole().getRoleName()
                : null;

        if ("MANAGER".equals(roleName)) {

            Expense expense = expenseRepository.findById(expenseId)
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Expense not found"
                            )
                    );

            // Verify that the expense belongs to this manager.
            if (expense.getEmployee() == null ||
                    expense.getEmployee().getManager() == null ||
                    !currentUser.getUserId().equals(
                            expense.getEmployee().getManager().getUserId()
                    )) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Expense not found"
                );
            }

        } else if (!"FINANCE_ADMIN".equals(roleName)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Audit log access denied"
            );
        }

        return auditLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(
                        "EXPENSE",
                        expenseId
                )
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Convert AuditLog entity into response DTO.
    private AuditLogResponse mapToResponse(AuditLog auditLog) {

        User user = auditLog.getUser();

        return new AuditLogResponse(
                auditLog.getAuditId(),
                user != null ? user.getUserId() : null,
                user != null ? user.getFullName() : "System",
                auditLog.getAction(),
                auditLog.getEntityType(),
                auditLog.getEntityId(),
                auditLog.getDetails(),
                auditLog.getCreatedAt()
        );
    }
}
