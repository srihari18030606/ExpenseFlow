
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.response.ReceiptResponse;
import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.entity.Receipt;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.ReceiptRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import jakarta.transaction.Transactional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ContentDisposition;
import java.nio.charset.StandardCharsets;

@Service
public class ReceiptService {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    private final ReceiptRepository receiptRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final Path storagePath;

    public ReceiptService(
            ReceiptRepository receiptRepository,
            ExpenseRepository expenseRepository,
            UserRepository userRepository,
            Path receiptStoragePath) {

        this.receiptRepository = receiptRepository;
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.storagePath = receiptStoragePath;
    }

    @Transactional
    public ReceiptResponse uploadReceipt(
            Long expenseId, MultipartFile file) {

        // 1. Check whether file is empty
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a file");
        }

        // 2. Check file size
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "File size must not exceed 5 MB");
        }

        // 3. Get logged-in employee
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User employee = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found"));

        // 4. Verify expense ownership
        Expense expense = expenseRepository
                .findByExpenseIdAndEmployee_UserId(
                        expenseId, employee.getUserId())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Expense not found or access denied"));

        // 5. Validate original filename
        String originalFileName = file.getOriginalFilename();

        if (originalFileName == null ||
                originalFileName.isBlank() ||
                originalFileName.contains("/") ||
                originalFileName.contains("\\")) {

            throw new IllegalArgumentException("Invalid file name");
        }

        String lowerFileName =
                originalFileName.toLowerCase(Locale.ROOT);

        // 6. Validate allowed file extensions and content types
        String contentType = file.getContentType();

        boolean validPdf = lowerFileName.endsWith(".pdf")
                && "application/pdf".equalsIgnoreCase(contentType);

        boolean validJpeg = (
                lowerFileName.endsWith(".jpg") ||
                lowerFileName.endsWith(".jpeg"))
                && "image/jpeg".equalsIgnoreCase(contentType);

        boolean validPng = lowerFileName.endsWith(".png")
                && "image/png".equalsIgnoreCase(contentType);

        if (!validPdf && !validJpeg && !validPng) {
            throw new IllegalArgumentException(
                    "Only PDF, JPG, JPEG and PNG files are allowed");
        }

        // 7. Read and verify basic file signature
        byte[] fileBytes;

        try {
            fileBytes = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Unable to read uploaded file", ex);
        }

        boolean validSignature = false;

        if (validPdf) {
            validSignature = startsWith(fileBytes, "%PDF-".getBytes());
        } else if (validJpeg) {
            validSignature = fileBytes.length >= 3
                    && (fileBytes[0] & 0xFF) == 0xFF
                    && (fileBytes[1] & 0xFF) == 0xD8
                    && (fileBytes[2] & 0xFF) == 0xFF;
        } else if (validPng) {
            byte[] pngSignature = {
                    (byte) 0x89, 0x50, 0x4E, 0x47,
                    0x0D, 0x0A, 0x1A, 0x0A
            };

            validSignature = startsWith(fileBytes, pngSignature);
        }

        if (!validSignature) {
            throw new IllegalArgumentException(
                    "File content does not match its file type");
        }

        // 8. Generate unique stored filename
        String extension = lowerFileName.substring(
                lowerFileName.lastIndexOf("."));

        String storedFileName = UUID.randomUUID() + extension;

        Path destination = storagePath.resolve(storedFileName)
                .normalize();

        if (!destination.startsWith(storagePath)) {
            throw new IllegalArgumentException("Invalid storage path");
        }

        // 9. Store file and save receipt metadata
        try {
            Files.write(
                    destination,
                    fileBytes,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
            );

            Receipt receipt = new Receipt();

            receipt.setExpense(expense);
            receipt.setFileName(originalFileName);
            receipt.setStoragePath(destination.toString());
            receipt.setContentType(contentType);
            receipt.setFileSizeBytes((long) fileBytes.length);

            Receipt savedReceipt = receiptRepository.save(receipt);

            return new ReceiptResponse(
                    savedReceipt.getReceiptId(),
                    expense.getExpenseId(),
                    savedReceipt.getFileName(),
                    savedReceipt.getContentType(),
                    savedReceipt.getFileSizeBytes(),
                    savedReceipt.getUploadedAt()
            );

        } catch (IOException | RuntimeException ex) {

            // Remove uploaded file if database save fails
            try {
                Files.deleteIfExists(destination);
            } catch (IOException cleanupException) {
                ex.addSuppressed(cleanupException);
            }

            throw new IllegalStateException(
                    "Unable to store receipt", ex);
        }
    }

    private boolean startsWith(byte[] content, byte[] signature) {

        if (content.length < signature.length) {
            return false;
        }

        for (int i = 0; i < signature.length; i++) {
            if (content[i] != signature[i]) {
                return false;
            }
        }

        return true;
    }


    // Get all receipts belonging to an employee's expense
    @Transactional
    public java.util.List<ReceiptResponse> getReceiptsByExpenseId(
            Long expenseId) {

        // 1. Get logged-in employee
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User employee = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found"));

        // 2. Verify expense ownership and retrieve receipts
        java.util.List<Receipt> receipts =
                receiptRepository
                        .findByExpense_ExpenseIdAndExpense_Employee_UserId(
                                expenseId,
                                employee.getUserId()
                        );

        // 3. Convert to response DTOs
        return receipts.stream()
                .map(this::mapToResponse)
                .toList();
    }


    // Get a specific receipt belonging to an employee's expense
    @Transactional
    public ReceiptResponse getReceiptById(
            Long expenseId, Long receiptId) {

        // 1. Get logged-in employee
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User employee = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found"));

        // 2. Find receipt with ownership verification
        Receipt receipt = receiptRepository
                .findByReceiptIdAndExpense_ExpenseIdAndExpense_Employee_UserId(
                        receiptId,
                        expenseId,
                        employee.getUserId()
                )
                .orElseThrow(() ->
                        new IllegalArgumentException("Receipt not found"));

        // 3. Return response
        return mapToResponse(receipt);
    }

    // Download a receipt after verifying employee ownership
@Transactional
public ResponseEntity<Resource> downloadReceipt(
        Long expenseId, Long receiptId) {

    // 1. Get logged-in employee
    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    User employee = userRepository.findByEmail(email)
            .orElseThrow(() ->
                    new IllegalArgumentException("Employee not found"));

    // 2. Verify receipt, expense and employee ownership
    Receipt receipt = receiptRepository
            .findByReceiptIdAndExpense_ExpenseIdAndExpense_Employee_UserId(
                    receiptId,
                    expenseId,
                    employee.getUserId()
            )
            .orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Receipt not found"
                    ));

    // 3. Validate stored file path
    Path filePath = Path.of(receipt.getStoragePath())
            .toAbsolutePath()
            .normalize();

    if (!filePath.startsWith(storagePath)
            || !Files.isRegularFile(filePath)
            || !Files.isReadable(filePath)) {

        throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Receipt file not found"
        );
    }

    // 4. Create file resource
    Resource resource = new FileSystemResource(filePath);

    // 5. Prepare content type
    MediaType mediaType;

    try {
        mediaType = MediaType.parseMediaType(receipt.getContentType());
    } catch (Exception ex) {
        mediaType = MediaType.APPLICATION_OCTET_STREAM;
    }

    // 6. Prepare download headers
    ContentDisposition contentDisposition =
            ContentDisposition.attachment()
                    .filename(
                            receipt.getFileName(),
                            StandardCharsets.UTF_8
                    )
                    .build();

    return ResponseEntity.ok()
            .contentType(mediaType)
            .contentLength(receipt.getFileSizeBytes())
            .header(
                    HttpHeaders.CONTENT_DISPOSITION,
                    contentDisposition.toString()
            )
            .body(resource);
}

    // Convert Receipt entity into ReceiptResponse DTO
    private ReceiptResponse mapToResponse(Receipt receipt) {

        return new ReceiptResponse(
                receipt.getReceiptId(),
                receipt.getExpense().getExpenseId(),
                receipt.getFileName(),
                receipt.getContentType(),
                receipt.getFileSizeBytes(),
                receipt.getUploadedAt()
        );
    }

}
