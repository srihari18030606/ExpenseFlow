
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.ReceiptRepository;
import com.expenseflow.expenseflow.repository.ReimbursementRepository;
import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import com.expenseflow.expenseflow.entity.Receipt;
import com.expenseflow.expenseflow.dto.response.ReceiptResponse;
import com.expenseflow.expenseflow.dto.response.ManagerExpenseDetailResponse;
import java.util.List;
import com.expenseflow.expenseflow.entity.Approval;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.dto.request.ApprovalDecisionRequest;
import com.expenseflow.expenseflow.dto.request.FinanceRejectRequest;
import com.expenseflow.expenseflow.dto.response.ApprovalHistoryResponse;
import com.expenseflow.expenseflow.dto.response.ApprovalResponse;
import com.expenseflow.expenseflow.repository.ApprovalRepository;
import com.expenseflow.expenseflow.repository.UserRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.context.SecurityContextHolder;
import com.expenseflow.expenseflow.entity.Reimbursement;
import com.expenseflow.expenseflow.dto.request.FinancePaymentRequest;
import com.expenseflow.expenseflow.dto.response.ReimbursementResponse;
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

private User getCurrentFinanceUser() {

    String email = SecurityContextHolder.getContext()
            .getAuthentication()
            .getName();

    return userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new RuntimeException("Finance user not found"));
}

private Expense getExpenseForFinanceReview(Long expenseId) {

    Expense expense = expenseRepository.findById(expenseId)
            .orElseThrow(() ->
                    new RuntimeException("Expense not found"));

    if (!"MANAGER_APPROVED".equals(expense.getStatus())) {
        throw new IllegalArgumentException(
                "Only manager-approved expenses can be reviewed"
        );
    }

    return expense;
}

    public List<ExpenseResponse> getPendingExpenses() {

        List<Expense> expenses =
            expenseRepository.findByStatusOrderBySubmittedAtAsc(
                "MANAGER_APPROVED"
            );

        return expenses.stream()
                .map(expense -> new ExpenseResponse(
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
                ))
                .toList();
    }

    public List<ApprovalHistoryResponse> getApprovalHistory(
        Long expenseId) {

    Expense expense = expenseRepository.findById(expenseId)
            .orElseThrow(() ->
                    new RuntimeException("Expense not found"));

    List<Approval> approvals =
            approvalRepository
                    .findByExpense_ExpenseIdOrderByReviewedAtAsc(
                            expenseId
                    );

    return approvals.stream()
            .map(approval -> new ApprovalHistoryResponse(
                    approval.getApprovalId(),
                    expense.getExpenseId(),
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

    
public ManagerExpenseDetailResponse getExpenseDetails(Long expenseId) {

    Expense expense = expenseRepository.findById(expenseId)
            .orElseThrow(() ->
                    new RuntimeException("Expense not found"));

    // Finance must be able to view expenses after verification too.
    List<Receipt> receipts =
            receiptRepository.findByExpense_ExpenseId(expenseId);

    List<ReceiptResponse> receiptResponses = receipts.stream()
            .map(receipt -> new ReceiptResponse(
                    receipt.getReceiptId(),
                    expense.getExpenseId(),
                    receipt.getFileName(),
                    receipt.getContentType(),
                    receipt.getFileSizeBytes(),
                    receipt.getUploadedAt()
            ))
            .toList();

    ExpenseResponse expenseResponse = new ExpenseResponse(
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

    return new ManagerExpenseDetailResponse(
            expenseResponse,
            receiptResponses
    );
}

@Transactional
public ApprovalResponse verifyExpense(
        Long expenseId,
        ApprovalDecisionRequest request) {

    Expense expense = getExpenseForFinanceReview(expenseId);
    User financeUser = getCurrentFinanceUser();

    Approval approval = new Approval();
    approval.setExpense(expense);
    approval.setReviewer(financeUser);
    approval.setStage("FINANCE");
    approval.setDecision("APPROVED");
    approval.setSubmissionVersion(expense.getSubmissionVersion());
    approval.setComments(request.comments());

    approvalRepository.save(approval);

    expense.setStatus("FINANCE_VERIFIED");
    expenseRepository.save(expense);

    // Record Finance verification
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
            approval.getApprovalId(),
            expense.getExpenseId(),
            financeUser.getUserId(),
            approval.getStage(),
            approval.getDecision(),
            approval.getSubmissionVersion(),
            approval.getComments(),
            expense.getStatus(),
            approval.getReviewedAt()
    );
}

@Transactional
public ApprovalResponse rejectExpense(
        Long expenseId,
        FinanceRejectRequest request) {

    Expense expense = getExpenseForFinanceReview(expenseId);
    User financeUser = getCurrentFinanceUser();

    Approval approval = new Approval();
    approval.setExpense(expense);
    approval.setReviewer(financeUser);
    approval.setStage("FINANCE");
    approval.setDecision("REJECTED");
    approval.setSubmissionVersion(expense.getSubmissionVersion());
    approval.setComments(request.reason());

    approvalRepository.save(approval);

    expense.setStatus("FINANCE_REJECTED");
    expenseRepository.save(expense);

    // Record Finance rejection
auditLogService.log(
        "FINANCE_REJECTED",
        "EXPENSE",
        expense.getExpenseId(),
        Map.of(
                "financeUserId", financeUser.getUserId(),
                "decision", "REJECTED",
                "reason", request.reason(),
                "status", expense.getStatus()
        )
);

    return new ApprovalResponse(
            approval.getApprovalId(),
            expense.getExpenseId(),
            financeUser.getUserId(),
            approval.getStage(),
            approval.getDecision(),
            approval.getSubmissionVersion(),
            approval.getComments(),
            expense.getStatus(),
            approval.getReviewedAt()
    );
}

@Transactional
public ReimbursementResponse processPayment(
        Long expenseId,
        FinancePaymentRequest request) {

    Expense expense = expenseRepository.findById(expenseId)
            .orElseThrow(() ->
                    new RuntimeException("Expense not found"));

    if (!"FINANCE_VERIFIED".equals(expense.getStatus())) {
        throw new IllegalArgumentException(
                "Only finance-verified expenses can be paid"
        );
    }

    if (reimbursementRepository.findByExpense_ExpenseId(expenseId)
            .isPresent()) {
        throw new IllegalArgumentException(
                "Reimbursement already exists for this expense"
        );
    }

    User financeUser = getCurrentFinanceUser();

    Reimbursement reimbursement = new Reimbursement();
    reimbursement.setExpense(expense);
    reimbursement.setProcessedBy(financeUser);
    reimbursement.setAmount(expense.getAmount());
    reimbursement.setStatus("PENDING_PAYMENT");

    reimbursementRepository.save(reimbursement);

    reimbursement.setPaymentReference(request.paymentReference());
    reimbursement.setStatus("PAID");
    reimbursement.setPaidAt(java.time.OffsetDateTime.now());

    expense.setStatus("PAID");
    expenseRepository.save(expense);

    // Record reimbursement payment
auditLogService.log(
        "REIMBURSEMENT_PAID",
        "EXPENSE",
        expense.getExpenseId(),
        Map.of(
                "financeUserId", financeUser.getUserId(),
                "reimbursementId", reimbursement.getReimbursementId(),
                "amount", reimbursement.getAmount(),
                "paymentReference", reimbursement.getPaymentReference(),
                "status", expense.getStatus()
        )
);

    return new ReimbursementResponse(
        reimbursement.getReimbursementId(),
        expense.getExpenseId(),
        financeUser.getUserId(),
        financeUser.getFullName(),
        reimbursement.getAmount(),
        reimbursement.getStatus(),
        reimbursement.getPaymentReference(),
        reimbursement.getPaidAt(),
        reimbursement.getCreatedAt()
);
}
}
