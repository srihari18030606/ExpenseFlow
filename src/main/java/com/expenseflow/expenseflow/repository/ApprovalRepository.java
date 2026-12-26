package com.expenseflow.expenseflow.repository;

import com.expenseflow.expenseflow.entity.Approval;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApprovalRepository
        extends JpaRepository<Approval, Long> {

    List<Approval> findByExpense_ExpenseId(Long expenseId);

    List<Approval> findByReviewer_UserId(Long reviewerId);

    List<Approval> findByExpense_ExpenseIdOrderByReviewedAtAsc(
        Long expenseId
);
} 