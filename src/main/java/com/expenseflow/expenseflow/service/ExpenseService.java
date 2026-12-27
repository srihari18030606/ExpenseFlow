
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.request.ExpenseRequest;
import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.entity.ExpenseCategory;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.repository.ExpenseCategoryRepository;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import jakarta.transaction.Transactional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.Locale;
import java.util.Map;
import com.expenseflow.expenseflow.entity.Approval;
import com.expenseflow.expenseflow.dto.response.ApprovalHistoryResponse;
import com.expenseflow.expenseflow.repository.ApprovalRepository;

import com.expenseflow.expenseflow.entity.Reimbursement;
import com.expenseflow.expenseflow.dto.response.ReimbursementResponse;
import com.expenseflow.expenseflow.repository.ReimbursementRepository;
import java.util.Optional;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final ExpenseCategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final ApprovalRepository approvalRepository;
    private final ReimbursementRepository reimbursementRepository;

    public ExpenseService(
        ExpenseRepository expenseRepository,
        ExpenseCategoryRepository categoryRepository,
        UserRepository userRepository,
        AuditLogService auditLogService, ApprovalRepository approvalRepository, ReimbursementRepository reimbursementRepository) {

    this.expenseRepository = expenseRepository;
    this.categoryRepository = categoryRepository;
    this.userRepository = userRepository;
    this.auditLogService = auditLogService;
    this.approvalRepository = approvalRepository;
    this.reimbursementRepository = reimbursementRepository;
}


    // Get logged-in employee expenses filtered by status
    @Transactional
    public List<ExpenseResponse> getMyExpensesByStatus(String status) {

        // 1. Validate status
        Set<String> allowedStatuses = Set.of(
                "DRAFT",
                "SUBMITTED",
                "MANAGER_APPROVED",
                "MANAGER_REJECTED",
                "FINANCE_VERIFIED",
                "FINANCE_REJECTED",
                "PAID"
        );

        String normalizedStatus = status.trim().toUpperCase(Locale.ROOT);

        if (!allowedStatuses.contains(normalizedStatus)) {
            throw new IllegalArgumentException("Invalid expense status");
        }

        // 2. Identify logged-in employee
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User employee = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found"));

        // 3. Retrieve expenses by employee and status
        List<Expense> expenses =
                expenseRepository
                        .findByEmployee_UserIdAndStatusOrderByCreatedAtDesc(
                                employee.getUserId(),
                                normalizedStatus
                        );

        // 4. Convert entities into response DTOs
        return expenses.stream()
                .map(this::mapToResponse)
                .toList();
    }


    @Transactional
    public ExpenseResponse submitExpense(ExpenseRequest request) {

        // 1. Get authenticated employee email from JWT
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        // 2. Find employee in database
        User employee = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found"));

        // 3. Find selected expense category
        ExpenseCategory category = categoryRepository
                .findById(request.categoryId())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Expense category not found"));

        // 4. Check whether category is active
        if (!Boolean.TRUE.equals(category.getIsActive())) {
            throw new IllegalArgumentException(
                    "Selected expense category is inactive");
        }

        // 5. Create expense
        Expense expense = new Expense();

        expense.setEmployee(employee);
        expense.setCategory(category);
        expense.setAmount(request.amount());
        expense.setExpenseDate(request.expenseDate());
        expense.setMerchantName(request.merchantName());
        expense.setDescription(request.description());

        // 6. Set submission details
        expense.setCurrency("INR");
        expense.setStatus("SUBMITTED");
        expense.setSubmissionVersion(1);
        expense.setSubmittedAt(OffsetDateTime.now());

        // 7. Save expense in PostgreSQL
        Expense savedExpense = expenseRepository.save(expense);

        // 8. Record expense submission in audit logs
auditLogService.log(
        "EXPENSE_SUBMITTED",
        "EXPENSE",
        savedExpense.getExpenseId(),
        Map.of(
                "amount", savedExpense.getAmount(),
                "currency", savedExpense.getCurrency(),
                "category", category.getCategoryName(),
                "status", savedExpense.getStatus(),
                "submissionVersion", savedExpense.getSubmissionVersion()
        )
);

        // 8. Return response
        return new ExpenseResponse(
                savedExpense.getExpenseId(),
                employee.getUserId(),
                category.getCategoryId(),
                category.getCategoryName(),
                savedExpense.getAmount(),
                savedExpense.getCurrency(),
                savedExpense.getExpenseDate(),
                savedExpense.getMerchantName(),
                savedExpense.getDescription(),
                savedExpense.getStatus(),
                savedExpense.getSubmissionVersion(),
                savedExpense.getSubmittedAt(),
                savedExpense.getCreatedAt()
        );
    }


    // Get all expenses belonging to the logged-in employee
    @Transactional
    public List<ExpenseResponse> getMyExpenses() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User employee = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found"));

        List<Expense> expenses =
                expenseRepository
                        .findByEmployee_UserIdOrderByCreatedAtDesc(
                                employee.getUserId());

        return expenses.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }


    // Get a specific expense belonging to the logged-in employee
    @Transactional
    public ExpenseResponse getMyExpenseById(Long expenseId) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User employee = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found"));

        Expense expense = expenseRepository
                .findByExpenseIdAndEmployee_UserId(
                        expenseId, employee.getUserId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Expense not found"));

        return mapToResponse(expense);
    }

    // Get approval history for an employee's own expense
@Transactional
public List<ApprovalHistoryResponse> getMyExpenseApprovalHistory(
        Long expenseId) {

    // 1. Identify logged-in employee
    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    User employee = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("Employee not found"));

    // 2. Verify expense belongs to this employee
    Expense expense = expenseRepository
            .findByExpenseIdAndEmployee_UserId(
                    expenseId,
                    employee.getUserId()
            )
            .orElseThrow(() ->
                    new IllegalArgumentException("Expense not found"));

    // 3. Retrieve approval history
    List<Approval> approvals =
            approvalRepository
                    .findByExpense_ExpenseIdOrderByReviewedAtAsc(
                            expense.getExpenseId()
                    );

    // 4. Convert to response DTO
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

@Transactional
public Optional<ReimbursementResponse> getMyExpenseReimbursement(
        Long expenseId) {

    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    User employee = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("Employee not found"));

    Expense expense = expenseRepository
            .findByExpenseIdAndEmployee_UserId(
                    expenseId,
                    employee.getUserId())
            .orElseThrow(() ->
                    new IllegalArgumentException("Expense not found"));

    return reimbursementRepository
            .findByExpense_ExpenseId(expense.getExpenseId())
            .map(reimbursement -> new ReimbursementResponse(
                    reimbursement.getReimbursementId(),
                    expense.getExpenseId(),
                    reimbursement.getProcessedBy().getUserId(),
                    reimbursement.getProcessedBy().getFullName(),
                    reimbursement.getAmount(),
                    reimbursement.getStatus(),
                    reimbursement.getPaymentReference(),
                    reimbursement.getPaidAt(),
                    reimbursement.getCreatedAt()
            ));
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
