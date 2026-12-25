package com.expenseflow.expenseflow.repository;

import com.expenseflow.expenseflow.entity.ExpenseCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ExpenseCategoryRepository
        extends JpaRepository<ExpenseCategory, Long> {

    Optional<ExpenseCategory> findByCategoryName(String categoryName);
}