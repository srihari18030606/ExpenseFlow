
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.request.ExpenseRequest;
import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import com.expenseflow.expenseflow.dto.response.ApprovalHistoryResponse;
import com.expenseflow.expenseflow.dto.response.ReimbursementResponse;

import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.entity.ExpenseCategory;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.entity.Approval;

import com.expenseflow.expenseflow.entity.Reimbursement;

import com.expenseflow.expenseflow.repository.ExpenseCategoryRepository;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.UserRepository;
import com.expenseflow.expenseflow.repository.ApprovalRepository;
import com.expenseflow.expenseflow.repository.ReimbursementRepository;

import jakarta.transaction.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
            AuditLogService auditLogService,
            ApprovalRepository approvalRepository,
            ReimbursementRepository reimbursementRepository) {

        this.expenseRepository = expenseRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.approvalRepository = approvalRepository;
        this.reimbursementRepository = reimbursementRepository;
    }

    // Get the currently authenticated employee.
    private User getCurrentEmployee() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication.getName() == null ||
                "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        User employee = userRepository.findByEmail(
                authentication.getName()
        ).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Employee not found"
                )
        );

        if (!Boolean.TRUE.equals(employee.getIsActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Employee account is inactive"
            );
        }

        if (employee.getRole() == null ||
                !"EMPLOYEE".equals(employee.getRole().getRoleName())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Employee access required"
            );
        }

        return employee;
    }

    // Validate expense status filter.
    private String validateStatus(String status) {

        Set<String> allowedStatuses = Set.of(
                "DRAFT",
                "SUBMITTED",
                "MANAGER_APPROVED",
                "MANAGER_REJECTED",
                "FINANCE_VERIFIED",
                "FINANCE_REJECTED",
                "PAID"
        );

        if (status == null || status.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense status is required"
            );
        }

        String normalizedStatus =
                status.trim().toUpperCase(Locale.ROOT);

        if (!allowedStatuses.contains(normalizedStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid expense status"
            );
        }

        return normalizedStatus;
    }

    // Get logged-in employee expenses filtered by status.
    @Transactional
    public List<ExpenseResponse> getMyExpensesByStatus(String status) {

        User employee = getCurrentEmployee();

        String normalizedStatus = validateStatus(status);

        List<Expense> expenses =
                expenseRepository
                        .findByEmployee_UserIdAndStatusOrderByCreatedAtDesc(
                                employee.getUserId(),
                                normalizedStatus
                        );

        return expenses.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Submit a new employee expense.
    @Transactional
    public ExpenseResponse submitExpense(ExpenseRequest request) {

        User employee = getCurrentEmployee();

        // Validate request.
        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense request is required"
            );
        }

        if (request.categoryId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense category is required"
            );
        }

        if (request.amount() == null ||
                request.amount().compareTo(BigDecimal.ZERO) <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense amount must be greater than zero"
            );
        }

        if (request.expenseDate() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense date is required"
            );
        }

        // Find selected expense category.
        ExpenseCategory category = categoryRepository
                .findById(request.categoryId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Expense category not found"
                        )
                );

        // Check whether category is active.
        if (!Boolean.TRUE.equals(category.getIsActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Selected expense category is inactive"
            );
        }

        // Create expense.
        Expense expense = new Expense();

        expense.setEmployee(employee);
        expense.setCategory(category);
        expense.setAmount(request.amount());
        expense.setExpenseDate(request.expenseDate());
        expense.setMerchantName(request.merchantName());
        expense.setDescription(request.description());

        // Set submission details.
        expense.setCurrency("INR");
        expense.setStatus("SUBMITTED");
        expense.setSubmissionVersion(1);
        expense.setSubmittedAt(OffsetDateTime.now());

        // Save expense.
        Expense savedExpense = expenseRepository.save(expense);

        // Record expense submission in audit logs.
        auditLogService.log(
                "EXPENSE_SUBMITTED",
                "EXPENSE",
                savedExpense.getExpenseId(),
                Map.of(
                        "amount", savedExpense.getAmount(),
                        "currency", savedExpense.getCurrency(),
                        "category", category.getCategoryName(),
                        "status", savedExpense.getStatus(),
                        "submissionVersion",
                        savedExpense.getSubmissionVersion()
                )
        );

        return mapToResponse(savedExpense);
    }

    // Get all expenses belonging to the logged-in employee.
    @Transactional
    public List<ExpenseResponse> getMyExpenses() {

        User employee = getCurrentEmployee();

        List<Expense> expenses =
                expenseRepository
                        .findByEmployee_UserIdOrderByCreatedAtDesc(
                                employee.getUserId()
                        );

        return expenses.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get a specific expense belonging to the logged-in employee.
    @Transactional
    public ExpenseResponse getMyExpenseById(Long expenseId) {

        User employee = getCurrentEmployee();

        Expense expense = expenseRepository
                .findByExpenseIdAndEmployee_UserId(
                        expenseId,
                        employee.getUserId()
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Expense not found"
                        )
                );

        return mapToResponse(expense);
    }

    // Get approval history for an employee's own expense.
    @Transactional
    public List<ApprovalHistoryResponse> getMyExpenseApprovalHistory(
            Long expenseId) {

        User employee = getCurrentEmployee();

        // Verify expense belongs to this employee.
        Expense expense = expenseRepository
                .findByExpenseIdAndEmployee_UserId(
                        expenseId,
                        employee.getUserId()
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Expense not found"
                        )
                );

        // Retrieve approval history.
        List<Approval> approvals =
                approvalRepository
                        .findByExpense_ExpenseIdOrderByReviewedAtAsc(
                                expense.getExpenseId()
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

    // Get reimbursement details for an employee's own expense.
    @Transactional
    public Optional<ReimbursementResponse> getMyExpenseReimbursement(
            Long expenseId) {

        User employee = getCurrentEmployee();

        Expense expense = expenseRepository
                .findByExpenseIdAndEmployee_UserId(
                        expenseId,
                        employee.getUserId()
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Expense not found"
                        )
                );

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
