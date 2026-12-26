package com.expenseflow.expenseflow.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FinancePaymentRequest(

    @NotBlank(message = "Payment reference is required")
    @Size(max = 150)
    String paymentReference

) {}