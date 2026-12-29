
package com.expenseflow.expenseflow.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FinancePaymentRequest(

        @NotBlank(message = "Payment reference is required")
        @Size(
                max = 150,
                message = "Payment reference cannot exceed 150 characters"
        )
        String paymentReference

) {}
