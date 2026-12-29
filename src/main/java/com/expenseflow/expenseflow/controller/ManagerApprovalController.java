
package com.expenseflow.expenseflow.controller;

import com.expenseflow.expenseflow.dto.request.ApprovalDecisionRequest;
import com.expenseflow.expenseflow.dto.request.RejectExpenseRequest;
import com.expenseflow.expenseflow.dto.response.ApprovalHistoryResponse;
import com.expenseflow.expenseflow.dto.response.ApprovalResponse;
import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import com.expenseflow.expenseflow.dto.response.ManagerExpenseDetailResponse;
import com.expenseflow.expenseflow.service.ManagerApprovalService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/manager/expenses")
@PreAuthorize("hasRole('MANAGER')")
public class ManagerApprovalController {

    private final ManagerApprovalService managerApprovalService;

    public ManagerApprovalController(
            ManagerApprovalService managerApprovalService) {
        this.managerApprovalService = managerApprovalService;
    }

    // Get pending expenses assigned to the logged-in manager.
    @GetMapping("/pending")
    public ResponseEntity<List<ExpenseResponse>> getPendingExpenses() {

        List<ExpenseResponse> expenses =
                managerApprovalService.getPendingExpenses();

        return ResponseEntity.ok(expenses);
    }

    // Get complete details of an employee expense.
    @GetMapping("/{expenseId}")
    public ResponseEntity<ManagerExpenseDetailResponse> getExpenseDetails(
            @PathVariable Long expenseId) {

        ManagerExpenseDetailResponse response =
                managerApprovalService.getExpenseDetails(expenseId);

        return ResponseEntity.ok(response);
    }

    // Approve an employee expense.
    @PostMapping("/{expenseId}/approve")
    public ResponseEntity<ApprovalResponse> approveExpense(
            @PathVariable Long expenseId,
            @Valid @RequestBody ApprovalDecisionRequest request) {

        ApprovalResponse response =
                managerApprovalService.approveExpense(expenseId, request);

        return ResponseEntity.ok(response);
    }

    // Reject an employee expense.
    @PostMapping("/{expenseId}/reject")
    public ResponseEntity<ApprovalResponse> rejectExpense(
            @PathVariable Long expenseId,
            @Valid @RequestBody RejectExpenseRequest request) {

        ApprovalResponse response =
                managerApprovalService.rejectExpense(expenseId, request);

        return ResponseEntity.ok(response);
    }

    // Get approval history of an employee expense.
    @GetMapping("/{expenseId}/approvals")
    public ResponseEntity<List<ApprovalHistoryResponse>> getApprovalHistory(
            @PathVariable Long expenseId) {

        List<ApprovalHistoryResponse> history =
                managerApprovalService.getApprovalHistory(expenseId);

        return ResponseEntity.ok(history);
    }
}
