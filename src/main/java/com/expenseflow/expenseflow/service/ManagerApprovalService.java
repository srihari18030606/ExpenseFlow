package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import jakarta.transaction.Transactional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import com.expenseflow.expenseflow.dto.response.ManagerExpenseDetailResponse;
import com.expenseflow.expenseflow.dto.response.ReceiptResponse;
import com.expenseflow.expenseflow.entity.Receipt;
import com.expenseflow.expenseflow.repository.ReceiptRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.expenseflow.expenseflow.dto.request.ApprovalDecisionRequest;
import com.expenseflow.expenseflow.dto.response.ApprovalResponse;
import com.expenseflow.expenseflow.entity.Approval;
import com.expenseflow.expenseflow.repository.ApprovalRepository;
import com.expenseflow.expenseflow.dto.request.RejectExpenseRequest;
import com.expenseflow.expenseflow.dto.response.ApprovalHistoryResponse;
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

    // Get pending expenses assigned to the logged-in manager
    @Transactional
    public List<ExpenseResponse> getPendingExpenses() {

        // 1. Get logged-in manager's email from JWT
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        // 2. Find manager in database
        User manager = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Manager not found"));

        // 3. Retrieve only assigned employees' submitted expenses
        List<Expense> expenses =
                expenseRepository
                        .findByEmployee_Manager_UserIdAndStatusOrderBySubmittedAtAsc(
                                manager.getUserId(),
                                "SUBMITTED"
                        );

        // 4. Convert entities into response DTOs
        return expenses.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get complete expense details for the logged-in manager
@Transactional
public ManagerExpenseDetailResponse getExpenseDetails(Long expenseId) {

    // 1. Identify logged-in manager
    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    User manager = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Manager not found"
                    ));

    // 2. Find the requested expense
    Expense expense = expenseRepository.findById(expenseId)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Expense not found"
                    ));

    // 3. Verify that the employee belongs to this manager
    User assignedManager = expense.getEmployee().getManager();

    if (assignedManager == null ||
            !assignedManager.getUserId().equals(manager.getUserId())) {

        throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Expense not found"
        );
    }

    // 4. Retrieve receipt metadata
    List<ReceiptResponse> receipts =
            receiptRepository.findByExpense_ExpenseId(expenseId)
                    .stream()
                    .map(this::mapReceiptToResponse)
                    .toList();

    // 5. Return complete expense details
    return new ManagerExpenseDetailResponse(
            mapToResponse(expense),
            receipts
    );
}

// Approve an employee expense
@Transactional
public ApprovalResponse approveExpense(
        Long expenseId,
        ApprovalDecisionRequest request) {

    // 1. Identify logged-in manager
    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    User manager = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Manager not found"
                    ));

    // 2. Find expense
    Expense expense = expenseRepository.findById(expenseId)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Expense not found"
                    ));

    // 3. Verify employee belongs to this manager
    User assignedManager = expense.getEmployee().getManager();

    if (assignedManager == null ||
            !assignedManager.getUserId().equals(manager.getUserId())) {

        throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Expense not found"
        );
    }

    // 4. Verify expense is awaiting manager approval
    if (!"SUBMITTED".equals(expense.getStatus())) {
        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Only submitted expenses can be approved"
        );
    }

    // 5. Create approval record
    Approval approval = new Approval();

    approval.setExpense(expense);
    approval.setReviewer(manager);
    approval.setStage("MANAGER");
    approval.setDecision("APPROVED");
    approval.setSubmissionVersion(expense.getSubmissionVersion());
    approval.setComments(request.comments());

    // 6. Save approval record
    Approval savedApproval = approvalRepository.save(approval);

    // 7. Update expense status
    expense.setStatus("MANAGER_APPROVED");

    expenseRepository.save(expense);

    // Record manager approval in audit logs
auditLogService.log(
        "MANAGER_APPROVED",
        "EXPENSE",
        expense.getExpenseId(),
        Map.of(
                "managerId", manager.getUserId(),
                "decision", "APPROVED",
                "comments", request.comments() == null
                        ? ""
                        : request.comments(),
                "status", expense.getStatus()
        )
);

    // 8. Return approval response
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

// Reject an employee expense
@Transactional
public ApprovalResponse rejectExpense(
        Long expenseId,
        RejectExpenseRequest request) {

    // 1. Identify logged-in manager
    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    User manager = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Manager not found"
                    ));

    // 2. Find expense
    Expense expense = expenseRepository.findById(expenseId)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Expense not found"
                    ));

    // 3. Verify employee belongs to this manager
    User assignedManager = expense.getEmployee().getManager();

    if (assignedManager == null ||
            !assignedManager.getUserId().equals(manager.getUserId())) {

        throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Expense not found"
        );
    }

    // 4. Verify expense is awaiting manager approval
    if (!"SUBMITTED".equals(expense.getStatus())) {
        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Only submitted expenses can be rejected"
        );
    }

    // 5. Validate rejection reason
    String reason = request.reason().trim();

    if (reason.isEmpty()) {
        throw new IllegalArgumentException(
                "Rejection reason is required");
    }

    // 6. Create approval record
    Approval approval = new Approval();

    approval.setExpense(expense);
    approval.setReviewer(manager);
    approval.setStage("MANAGER");
    approval.setDecision("REJECTED");
    approval.setSubmissionVersion(expense.getSubmissionVersion());
    approval.setComments(reason);

    // 7. Save approval record
    Approval savedApproval = approvalRepository.save(approval);

    // 8. Update expense status
    expense.setStatus("MANAGER_REJECTED");

    expenseRepository.save(expense);

    // Record manager rejection in audit logs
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

    // 9. Return response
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

// Get approval history for an expense
@Transactional
public List<ApprovalHistoryResponse> getApprovalHistory(
        Long expenseId) {

    // 1. Identify logged-in manager
    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    User manager = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Manager not found"
                    ));

    // 2. Find expense
    Expense expense = expenseRepository.findById(expenseId)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Expense not found"
                    ));

    // 3. Verify employee belongs to this manager
    User assignedManager = expense.getEmployee().getManager();

    if (assignedManager == null ||
            !assignedManager.getUserId().equals(manager.getUserId())) {

        throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Expense not found"
        );
    }

    // 4. Retrieve approval records in chronological order
    List<Approval> approvals =
            approvalRepository
                    .findByExpense_ExpenseIdOrderByReviewedAtAsc(
                            expenseId
                    );

    // 5. Convert approval entities into response DTOs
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

// Convert Receipt entity into ReceiptResponse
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
    // Convert Expense entity into ExpenseResponse DTO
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