
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.response.AuditLogResponse;
import com.expenseflow.expenseflow.entity.AuditLog;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.repository.AuditLogRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    // Record an activity
    @Transactional
    public void log(
            String action,
            String entityType,
            Long entityId,
            Map<String, Object> details) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        AuditLog auditLog = new AuditLog();

        if (authentication != null
                && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName())) {

            User user = userRepository
                    .findByEmail(authentication.getName())
                    .orElse(null);

            auditLog.setUser(user);
        }

        auditLog.setAction(action);
        auditLog.setEntityType(entityType);
        auditLog.setEntityId(entityId);
        auditLog.setDetails(details);

        auditLogRepository.save(auditLog);
    }

    // Retrieve all audit logs
    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAllAuditLogs() {

        return auditLogRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Retrieve audit logs for a particular expense
    @Transactional(readOnly = true)
    public List<AuditLogResponse> getExpenseAuditLogs(Long expenseId) {

        return auditLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(
                        "EXPENSE",
                        expenseId
                )
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Convert AuditLog entity into response DTO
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
