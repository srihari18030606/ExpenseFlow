
package com.expenseflow.expenseflow.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record ExpenseResponse(

        Long expenseId,
        Long employeeId,
        Long categoryId,
        String categoryName,
        BigDecimal amount,
        String currency,
        LocalDate expenseDate,
        String merchantName,
        String description,
        String status,
        Integer submissionVersion,
        OffsetDateTime submittedAt,
        OffsetDateTime createdAt

) {}
