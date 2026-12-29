
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.request.ApprovalDecisionRequest;
import com.expenseflow.expenseflow.dto.request.RejectExpenseRequest;
import com.expenseflow.expenseflow.dto.response.ApprovalHistoryResponse;
import com.expenseflow.expenseflow.dto.response.ApprovalResponse;
import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import com.expenseflow.expenseflow.dto.response.ManagerExpenseDetailResponse;
import com.expenseflow.expenseflow.dto.response.ReceiptResponse;

import com.expenseflow.expenseflow.entity.Approval;
import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.entity.Receipt;
import com.expenseflow.expenseflow.entity.User;

import com.expenseflow.expenseflow.repository.ApprovalRepository;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.ReceiptRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import jakarta.transaction.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class ManagerApprovalService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final ReceiptRepository receiptRepository;
    private final ApprovalRepository approvalRepository;
    private final AuditLogService auditLogService;

    public ManagerApprovalService(
            ExpenseRepository expenseRepository,
            UserRepository userRepository,
            ReceiptRepository receiptRepository,
            ApprovalRepository approvalRepository,
            AuditLogService auditLogService) {

        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.receiptRepository = receiptRepository;
        this.approvalRepository = approvalRepository;
        this.auditLogService = auditLogService;
    }

    // Get the currently logged-in manager.
    private User getCurrentManager() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication.getName() == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Manager not found"
                        ));
    }

    // Retrieve an expense only if it belongs to this manager.
    // Used for normal read operations.
    private Expense getAssignedExpense(
            Long expenseId,
            User manager) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Expense not found"
                        ));

        validateManagerOwnership(expense, manager);

        return expense;
    }

    // Retrieve and lock an assigned expense before modifying it.
    private Expense getAssignedExpenseForUpdate(
            Long expenseId,
            User manager) {

        Expense expense = expenseRepository
                .findByExpenseIdForUpdate(expenseId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Expense not found"
                        ));

        validateManagerOwnership(expense, manager);

        return expense;
    }

    // Verify that the expense belongs to the logged-in manager.
    private void validateManagerOwnership(
            Expense expense,
            User manager) {

        if (expense.getEmployee() == null ||
                expense.getEmployee().getManager() == null ||
                !manager.getUserId().equals(
                        expense.getEmployee().getManager().getUserId()
                )) {

            // Hide expenses belonging to other managers.
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Expense not found"
            );
        }
    }

    // Ensure expense is awaiting manager approval.
    private void validatePendingExpense(Expense expense) {

        if (!"SUBMITTED".equals(expense.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only submitted expenses can be processed"
            );
        }
    }

    // Get pending expenses assigned to the logged-in manager.
    @Transactional
    public List<ExpenseResponse> getPendingExpenses() {

        User manager = getCurrentManager();

        List<Expense> expenses =
                expenseRepository
                        .findByEmployee_Manager_UserIdAndStatusOrderBySubmittedAtAsc(
                                manager.getUserId(),
                                "SUBMITTED"
                        );

        return expenses.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get complete expense details for the logged-in manager.
    @Transactional
    public ManagerExpenseDetailResponse getExpenseDetails(
            Long expenseId) {

        User manager = getCurrentManager();

        Expense expense = getAssignedExpense(expenseId, manager);

        List<ReceiptResponse> receipts =
                receiptRepository.findByExpense_ExpenseId(expenseId)
                        .stream()
                        .map(this::mapReceiptToResponse)
                        .toList();

        return new ManagerExpenseDetailResponse(
                mapToResponse(expense),
                receipts
        );
    }

    // Approve an employee expense.
    @Transactional
    public ApprovalResponse approveExpense(
            Long expenseId,
            ApprovalDecisionRequest request) {

        User manager = getCurrentManager();

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Approval request is required"
            );
        }

        // Lock expense to prevent concurrent approval/rejection.
        Expense expense =
                getAssignedExpenseForUpdate(expenseId, manager);

        validatePendingExpense(expense);

        // Create approval record.
        Approval approval = new Approval();

        approval.setExpense(expense);
        approval.setReviewer(manager);
        approval.setStage("MANAGER");
        approval.setDecision("APPROVED");
        approval.setSubmissionVersion(expense.getSubmissionVersion());
        approval.setComments(request.comments());

        Approval savedApproval = approvalRepository.save(approval);

        // Update expense status.
        expense.setStatus("MANAGER_APPROVED");

        expenseRepository.save(expense);

        // Record approval in audit logs.
        auditLogService.log(
                "MANAGER_APPROVED",
                "EXPENSE",
                expense.getExpenseId(),
                Map.of(
                        "managerId", manager.getUserId(),
                        "decision", "APPROVED",
                        "comments",
                        request.comments() == null
                                ? ""
                                : request.comments(),
                        "status", expense.getStatus()
                )
        );

        return new ApprovalResponse(
                savedApproval.getApprovalId(),
                expense.getExpenseId(),
                manager.getUserId(),
                savedApproval.getStage(),
                savedApproval.getDecision(),
                savedApproval.getSubmissionVersion(),
                savedApproval.getComments(),
                expense.getStatus(),
                savedApproval.getReviewedAt()
        );
    }

    // Reject an employee expense.
    @Transactional
    public ApprovalResponse rejectExpense(
            Long expenseId,
            RejectExpenseRequest request) {

        User manager = getCurrentManager();

        if (request == null ||
                request.reason() == null ||
                request.reason().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Rejection reason is required"
            );
        }

        String reason = request.reason().trim();

        // Lock expense to prevent concurrent approval/rejection.
        Expense expense =
                getAssignedExpenseForUpdate(expenseId, manager);

        validatePendingExpense(expense);

        // Create approval record.
        Approval approval = new Approval();

        approval.setExpense(expense);
        approval.setReviewer(manager);
        approval.setStage("MANAGER");
        approval.setDecision("REJECTED");
        approval.setSubmissionVersion(expense.getSubmissionVersion());
        approval.setComments(reason);

        Approval savedApproval = approvalRepository.save(approval);

        // Update expense status.
        expense.setStatus("MANAGER_REJECTED");

        expenseRepository.save(expense);

        // Record rejection in audit logs.
        auditLogService.log(
                "MANAGER_REJECTED",
                "EXPENSE",
                expense.getExpenseId(),
                Map.of(
                        "managerId", manager.getUserId(),
                        "decision", "REJECTED",
                        "reason", reason,
                        "status", expense.getStatus()
                )
        );

        return new ApprovalResponse(
                savedApproval.getApprovalId(),
                expense.getExpenseId(),
                manager.getUserId(),
                savedApproval.getStage(),
                savedApproval.getDecision(),
                savedApproval.getSubmissionVersion(),
                savedApproval.getComments(),
                expense.getStatus(),
                savedApproval.getReviewedAt()
        );
    }

    // Get approval history for an expense.
    @Transactional
    public List<ApprovalHistoryResponse> getApprovalHistory(
            Long expenseId) {

        User manager = getCurrentManager();

        getAssignedExpense(expenseId, manager);

        List<Approval> approvals =
                approvalRepository
                        .findByExpense_ExpenseIdOrderByReviewedAtAsc(
                                expenseId
                        );

        return approvals.stream()
                .map(approval -> new ApprovalHistoryResponse(
                        approval.getApprovalId(),
                        approval.getExpense().getExpenseId(),
                        approval.getReviewer().getUserId(),
                        approval.getReviewer().getFullName(),
                        approval.getStage(),
                        approval.getDecision(),
                        approval.getSubmissionVersion(),
                        approval.getComments(),
                        approval.getReviewedAt()
                ))
                .toList();
    }

    // Convert Receipt entity into ReceiptResponse.
    private ReceiptResponse mapReceiptToResponse(Receipt receipt) {

        return new ReceiptResponse(
                receipt.getReceiptId(),
                receipt.getExpense().getExpenseId(),
                receipt.getFileName(),
                receipt.getContentType(),
                receipt.getFileSizeBytes(),
                receipt.getUploadedAt()
        );
    }

    // Convert Expense entity into ExpenseResponse DTO.
    private ExpenseResponse mapToResponse(Expense expense) {

        return new ExpenseResponse(
                expense.getExpenseId(),
                expense.getEmployee().getUserId(),
                expense.getCategory().getCategoryId(),
                expense.getCategory().getCategoryName(),
                expense.getAmount(),
                expense.getCurrency(),
                expense.getExpenseDate(),
                expense.getMerchantName(),
                expense.getDescription(),
                expense.getStatus(),
                expense.getSubmissionVersion(),
                expense.getSubmittedAt(),
                expense.getCreatedAt()
        );
    }
}
