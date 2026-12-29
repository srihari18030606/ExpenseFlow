
package com.expenseflow.expenseflow.controller;

import com.expenseflow.expenseflow.dto.response.ReceiptResponse;
import com.expenseflow.expenseflow.service.ReceiptService;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/expenses")
@PreAuthorize("hasRole('EMPLOYEE')")
public class ReceiptController {

    private final ReceiptService receiptService;

    public ReceiptController(ReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    // Upload a receipt for an expense.
    @PostMapping(
            value = "/{expenseId}/receipts",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ReceiptResponse> uploadReceipt(
            @PathVariable Long expenseId,
            @RequestParam("file") MultipartFile file) {

        ReceiptResponse response =
                receiptService.uploadReceipt(expenseId, file);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Get all receipts for an expense.
    @GetMapping("/{expenseId}/receipts")
    public ResponseEntity<List<ReceiptResponse>>
            getReceiptsByExpenseId(
                    @PathVariable Long expenseId) {

        return ResponseEntity.ok(
                receiptService.getReceiptsByExpenseId(expenseId)
        );
    }

    // Get a specific receipt for an expense.
    @GetMapping("/{expenseId}/receipts/{receiptId}")
    public ResponseEntity<ReceiptResponse> getReceiptById(
            @PathVariable Long expenseId,
            @PathVariable Long receiptId) {

        return ResponseEntity.ok(
                receiptService.getReceiptById(expenseId, receiptId)
        );
    }

    // Download a specific receipt.
    @GetMapping("/{expenseId}/receipts/{receiptId}/download")
    public ResponseEntity<Resource> downloadReceipt(
            @PathVariable Long expenseId,
            @PathVariable Long receiptId) {

        return receiptService.downloadReceipt(
                expenseId,
                receiptId
        );
    }
}
