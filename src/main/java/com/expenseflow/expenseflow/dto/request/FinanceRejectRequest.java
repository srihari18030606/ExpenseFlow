
package com.expenseflow.expenseflow.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FinanceRejectRequest(

        @NotBlank(message = "Rejection reason is required")
        @Size(
                max = 2000,
                message = "Rejection reason cannot exceed 2000 characters"
        )
        String reason

) {}
