package com.expenseflow.expenseflow.dto.response;

import java.time.OffsetDateTime;

public record ApprovalHistoryResponse(

        Long approvalId,
        Long expenseId,
        Long reviewerId,
        String reviewerName,
        String stage,
        String decision,
        Integer submissionVersion,
        String comments,
        OffsetDateTime reviewedAt

) {}