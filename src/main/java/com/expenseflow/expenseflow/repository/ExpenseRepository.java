
package com.expenseflow.expenseflow.repository;

import com.expenseflow.expenseflow.entity.Expense;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    // Get all expenses submitted by an employee.
    List<Expense> findByEmployee_UserId(Long employeeId);

    // Get expenses by status.
    List<Expense> findByStatus(String status);

    // Get expenses by employee and status.
    List<Expense> findByEmployee_UserIdAndStatus(
            Long employeeId,
            String status
    );

    // Get employee expenses, newest first.
    List<Expense> findByEmployee_UserIdOrderByCreatedAtDesc(
            Long employeeId
    );

    // Get employee expenses by status, newest first.
    List<Expense> findByEmployee_UserIdAndStatusOrderByCreatedAtDesc(
            Long employeeId,
            String status
    );

    // Find an expense belonging to a particular employee.
    Optional<Expense> findByExpenseIdAndEmployee_UserId(
            Long expenseId,
            Long employeeId
    );

    // Get pending expenses assigned to a particular manager.
    List<Expense> findByEmployee_Manager_UserIdAndStatusOrderBySubmittedAtAsc(
            Long managerId,
            String status
    );

    // Get expenses by status, oldest submission first.
    List<Expense> findByStatusOrderBySubmittedAtAsc(String status);

    // Retrieve and lock an expense before changing its status.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Expense e WHERE e.expenseId = :expenseId")
    Optional<Expense> findByExpenseIdForUpdate(
            @Param("expenseId") Long expenseId
    );
}
