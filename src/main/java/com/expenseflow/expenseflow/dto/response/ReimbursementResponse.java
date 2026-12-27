package com.expenseflow.expenseflow.dto.response;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record ReimbursementResponse(
    Long reimbursementId,
    Long expenseId,
    Long processedBy,
    String processedByName,
    BigDecimal amount,
    String status,
    String paymentReference,
    OffsetDateTime paidAt,
    OffsetDateTime createdAt
) {}