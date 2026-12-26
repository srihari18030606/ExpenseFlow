package com.expenseflow.expenseflow.dto.request;

import jakarta.validation.constraints.Size;

public record ApprovalDecisionRequest(

        @Size(max = 2000, message = "Comments cannot exceed 2000 characters")
        String comments

) {}