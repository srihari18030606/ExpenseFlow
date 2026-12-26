package com.expenseflow.expenseflow.dto.response;

import java.time.OffsetDateTime;

public record ApprovalResponse(
        Long approvalId,
        Long expenseId,
        Long reviewerId,
        String stage,
        String decision,
        Integer submissionVersion,
        String comments,
        String expenseStatus,
        OffsetDateTime reviewedAt
) {}