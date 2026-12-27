
package com.expenseflow.expenseflow.dto.response;

import java.time.OffsetDateTime;
import java.util.Map;

public record AuditLogResponse(
        Long auditId,
        Long userId,
        String userName,
        String action,
        String entityType,
        Long entityId,
        Map<String, Object> details,
        OffsetDateTime createdAt
) {}
