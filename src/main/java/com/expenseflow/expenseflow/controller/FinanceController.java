
package com.expenseflow.expenseflow.controller;

import com.expenseflow.expenseflow.dto.request.ApprovalDecisionRequest;
import com.expenseflow.expenseflow.dto.request.FinancePaymentRequest;
import com.expenseflow.expenseflow.dto.request.FinanceRejectRequest;
import com.expenseflow.expenseflow.dto.response.ApprovalHistoryResponse;
import com.expenseflow.expenseflow.dto.response.ApprovalResponse;
import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import com.expenseflow.expenseflow.dto.response.ManagerExpenseDetailResponse;
import com.expenseflow.expenseflow.dto.response.ReimbursementResponse;
import com.expenseflow.expenseflow.service.FinanceService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/finance/expenses")
@RequiredArgsConstructor
@PreAuthorize("hasRole('FINANCE_ADMIN')")
public class FinanceController {

    private final FinanceService financeService;

    @GetMapping("/pending")
    public List<ExpenseResponse> getPendingExpenses() {
        return financeService.getPendingExpenses();
    }

    @GetMapping("/{expenseId}")
public ManagerExpenseDetailResponse getExpenseDetails(
        @PathVariable Long expenseId) {

    return financeService.getExpenseDetails(expenseId);
}

@PostMapping("/{expenseId}/verify")
public ApprovalResponse verifyExpense(
        @PathVariable Long expenseId,
        @Valid @RequestBody ApprovalDecisionRequest request) {

    return financeService.verifyExpense(expenseId, request);
}

@PostMapping("/{expenseId}/reject")
public ApprovalResponse rejectExpense(
        @PathVariable Long expenseId,
        @Valid @RequestBody FinanceRejectRequest request) {

    return financeService.rejectExpense(expenseId, request);
}

@PostMapping("/{expenseId}/pay")
public ReimbursementResponse processPayment(
        @PathVariable Long expenseId,
        @Valid @RequestBody FinancePaymentRequest request) {

    return financeService.processPayment(expenseId, request);
}

@GetMapping("/{expenseId}/history")
public List<ApprovalHistoryResponse> getApprovalHistory(
        @PathVariable Long expenseId) {

    return financeService.getApprovalHistory(expenseId);
}
}
