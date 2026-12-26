package com.expenseflow.expenseflow.dto.response;

import java.util.List;

public record ManagerExpenseDetailResponse(
        ExpenseResponse expense,
        List<ReceiptResponse> receipts
) {}