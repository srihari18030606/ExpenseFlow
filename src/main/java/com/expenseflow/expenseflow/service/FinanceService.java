
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.request.ApprovalDecisionRequest;
import com.expenseflow.expenseflow.dto.request.FinancePaymentRequest;
import com.expenseflow.expenseflow.dto.request.FinanceRejectRequest;

import com.expenseflow.expenseflow.dto.response.ApprovalHistoryResponse;
import com.expenseflow.expenseflow.dto.response.ApprovalResponse;
import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import com.expenseflow.expenseflow.dto.response.ManagerExpenseDetailResponse;
import com.expenseflow.expenseflow.dto.response.ReceiptResponse;
import com.expenseflow.expenseflow.dto.response.ReimbursementResponse;

import com.expenseflow.expenseflow.entity.Approval;
import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.entity.Receipt;
import com.expenseflow.expenseflow.entity.Reimbursement;
import com.expenseflow.expenseflow.entity.User;

import com.expenseflow.expenseflow.repository.ApprovalRepository;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.ReceiptRepository;
import com.expenseflow.expenseflow.repository.ReimbursementRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FinanceService {

    private final ExpenseRepository expenseRepository;
    private final ReceiptRepository receiptRepository;
    private final ApprovalRepository approvalRepository;
    private final UserRepository userRepository;
    private final ReimbursementRepository reimbursementRepository;
    private final AuditLogService auditLogService;

    // Get the currently logged-in finance administrator.
    private User getCurrentFinanceUser() {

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

        User financeUser = userRepository.findByEmail(
                authentication.getName()
        ).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Finance user not found"
                )
        );

        if (!Boolean.TRUE.equals(financeUser.getIsActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Finance account is inactive"
            );
        }

        if (financeUser.getRole() == null ||
                !"FINANCE_ADMIN".equals(
                        financeUser.getRole().getRoleName()
                )) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Finance administrator access required"
            );
        }

        return financeUser;
    }

    // Retrieve an expense awaiting finance review.
    // Retrieve and lock an expense awaiting finance review.
private Expense getExpenseForFinanceReview(Long expenseId) {

    Expense expense = expenseRepository
            .findByExpenseIdForUpdate(expenseId)
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Expense not found"
                    )
            );

    if (!"MANAGER_APPROVED".equals(expense.getStatus())) {
        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Only manager-approved expenses can be reviewed"
        );
    }

    return expense;
}

    // Get pending finance expenses.
    @Transactional(readOnly = true)
    public List<ExpenseResponse> getPendingExpenses() {

        getCurrentFinanceUser();

        List<Expense> expenses =
                expenseRepository.findByStatusOrderBySubmittedAtAsc(
                        "MANAGER_APPROVED"
                );

        return expenses.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get approval history.
    @Transactional(readOnly = true)
    public List<ApprovalHistoryResponse> getApprovalHistory(
            Long expenseId) {

        getCurrentFinanceUser();

        expenseRepository.findById(expenseId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Expense not found"
                        )
                );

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

    // Get complete expense details.
    @Transactional(readOnly = true)
    public ManagerExpenseDetailResponse getExpenseDetails(
            Long expenseId) {

        getCurrentFinanceUser();

        Expense expense = expenseRepository
        .findByExpenseIdForUpdate(expenseId)
        .orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Expense not found"
                )
        );

        List<ReceiptResponse> receiptResponses =
                receiptRepository.findByExpense_ExpenseId(expenseId)
                        .stream()
                        .map(this::mapReceiptToResponse)
                        .toList();

        return new ManagerExpenseDetailResponse(
                mapToResponse(expense),
                receiptResponses
        );
    }

    // Verify an expense approved by the manager.
    @Transactional
    public ApprovalResponse verifyExpense(
            Long expenseId,
            ApprovalDecisionRequest request) {

        User financeUser = getCurrentFinanceUser();

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Approval request is required"
            );
        }

        Expense expense = getExpenseForFinanceReview(expenseId);

        Approval approval = new Approval();

        approval.setExpense(expense);
        approval.setReviewer(financeUser);
        approval.setStage("FINANCE");
        approval.setDecision("APPROVED");
        approval.setSubmissionVersion(expense.getSubmissionVersion());
        approval.setComments(request.comments());

        Approval savedApproval = approvalRepository.save(approval);

        expense.setStatus("FINANCE_VERIFIED");
        expenseRepository.save(expense);

        auditLogService.log(
                "FINANCE_VERIFIED",
                "EXPENSE",
                expense.getExpenseId(),
                Map.of(
                        "financeUserId", financeUser.getUserId(),
                        "decision", "APPROVED",
                        "comments", request.comments() == null
                                ? ""
                                : request.comments(),
                        "status", expense.getStatus()
                )
        );

        return new ApprovalResponse(
                savedApproval.getApprovalId(),
                expense.getExpenseId(),
                financeUser.getUserId(),
                savedApproval.getStage(),
                savedApproval.getDecision(),
                savedApproval.getSubmissionVersion(),
                savedApproval.getComments(),
                expense.getStatus(),
                savedApproval.getReviewedAt()
        );
    }

    // Reject an expense during finance review.
    @Transactional
    public ApprovalResponse rejectExpense(
            Long expenseId,
            FinanceRejectRequest request) {

        User financeUser = getCurrentFinanceUser();

        if (request == null ||
                request.reason() == null ||
                request.reason().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Finance rejection reason is required"
            );
        }

        String reason = request.reason().trim();

        Expense expense = getExpenseForFinanceReview(expenseId);

        Approval approval = new Approval();

        approval.setExpense(expense);
        approval.setReviewer(financeUser);
        approval.setStage("FINANCE");
        approval.setDecision("REJECTED");
        approval.setSubmissionVersion(expense.getSubmissionVersion());
        approval.setComments(reason);

        Approval savedApproval = approvalRepository.save(approval);

        expense.setStatus("FINANCE_REJECTED");
        expenseRepository.save(expense);

        auditLogService.log(
                "FINANCE_REJECTED",
                "EXPENSE",
                expense.getExpenseId(),
                Map.of(
                        "financeUserId", financeUser.getUserId(),
                        "decision", "REJECTED",
                        "reason", reason,
                        "status", expense.getStatus()
                )
        );

        return new ApprovalResponse(
                savedApproval.getApprovalId(),
                expense.getExpenseId(),
                financeUser.getUserId(),
                savedApproval.getStage(),
                savedApproval.getDecision(),
                savedApproval.getSubmissionVersion(),
                savedApproval.getComments(),
                expense.getStatus(),
                savedApproval.getReviewedAt()
        );
    }

    // Process reimbursement payment.
    @Transactional
    public ReimbursementResponse processPayment(
            Long expenseId,
            FinancePaymentRequest request) {

        User financeUser = getCurrentFinanceUser();

        if (request == null ||
                request.paymentReference() == null ||
                request.paymentReference().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment reference is required"
            );
        }

        String paymentReference =
                request.paymentReference().trim();

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Expense not found"
                        )
                );

        if (!"FINANCE_VERIFIED".equals(expense.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only finance-verified expenses can be paid"
            );
        }

        // Prevent duplicate reimbursement creation.
        if (reimbursementRepository
                .findByExpense_ExpenseId(expenseId)
                .isPresent()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Reimbursement already exists for this expense"
            );
        }

        Reimbursement reimbursement = new Reimbursement();

        reimbursement.setExpense(expense);
        reimbursement.setProcessedBy(financeUser);
        reimbursement.setAmount(expense.getAmount());
        reimbursement.setPaymentReference(paymentReference);
        reimbursement.setStatus("PAID");
        reimbursement.setPaidAt(OffsetDateTime.now());

        Reimbursement savedReimbursement =
                reimbursementRepository.save(reimbursement);

        expense.setStatus("PAID");
        expenseRepository.save(expense);

        auditLogService.log(
                "REIMBURSEMENT_PAID",
                "EXPENSE",
                expense.getExpenseId(),
                Map.of(
                        "financeUserId", financeUser.getUserId(),
                        "reimbursementId",
                        savedReimbursement.getReimbursementId(),
                        "amount", savedReimbursement.getAmount(),
                        "paymentReference", paymentReference,
                        "status", expense.getStatus()
                )
        );

        return new ReimbursementResponse(
                savedReimbursement.getReimbursementId(),
                expense.getExpenseId(),
                financeUser.getUserId(),
                financeUser.getFullName(),
                savedReimbursement.getAmount(),
                savedReimbursement.getStatus(),
                savedReimbursement.getPaymentReference(),
                savedReimbursement.getPaidAt(),
                savedReimbursement.getCreatedAt()
        );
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

    // Convert Expense entity into ExpenseResponse.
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
