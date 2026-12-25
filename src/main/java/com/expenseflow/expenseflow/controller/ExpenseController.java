
package com.expenseflow.expenseflow.controller;

import com.expenseflow.expenseflow.dto.request.ExpenseRequest;
import com.expenseflow.expenseflow.dto.response.ExpenseResponse;
import com.expenseflow.expenseflow.service.ExpenseService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;


@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> submitExpense(
            @Valid @RequestBody ExpenseRequest request) {

        ExpenseResponse response =
                expenseService.submitExpense(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // Get all expenses of the logged-in employee
    @GetMapping("/my")
    public ResponseEntity<List<ExpenseResponse>> getMyExpenses() {

        List<ExpenseResponse> expenses =
                expenseService.getMyExpenses();

        return ResponseEntity.ok(expenses);
    }


    // Get a specific expense of the logged-in employee
    @GetMapping("/my/{expenseId}")
    public ResponseEntity<ExpenseResponse> getMyExpenseById(
            @PathVariable Long expenseId) {

        ExpenseResponse response =
                expenseService.getMyExpenseById(expenseId);

        return ResponseEntity.ok(response);
    }


    // Filter logged-in employee expenses by status
    @GetMapping("/my/status/{status}")
    public ResponseEntity<List<ExpenseResponse>> getMyExpensesByStatus(
            @PathVariable String status) {

        List<ExpenseResponse> expenses =
                expenseService.getMyExpensesByStatus(status);

        return ResponseEntity.ok(expenses);
    }


}
