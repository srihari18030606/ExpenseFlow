
package com.expenseflow.expenseflow.repository;

import com.expenseflow.expenseflow.entity.Reimbursement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReimbursementRepository
        extends JpaRepository<Reimbursement, Long> {

    Optional<Reimbursement> findByExpense_ExpenseId(Long expenseId);

    boolean existsByExpense_ExpenseId(Long expenseId);
}
