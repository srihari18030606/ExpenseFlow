
package com.expenseflow.expenseflow.repository;

import com.expenseflow.expenseflow.entity.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReceiptRepository
        extends JpaRepository<Receipt, Long> {

    List<Receipt> findByExpense_ExpenseId(Long expenseId);

    List<Receipt> findByExpense_ExpenseIdAndExpense_Employee_UserId(
            Long expenseId, Long employeeId);

    Optional<Receipt> findByReceiptIdAndExpense_ExpenseIdAndExpense_Employee_UserId(
            Long receiptId, Long expenseId, Long employeeId);
}
