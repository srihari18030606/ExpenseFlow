
package com.expenseflow.expenseflow.service;

import com.expenseflow.expenseflow.dto.response.ReceiptResponse;
import com.expenseflow.expenseflow.entity.Expense;
import com.expenseflow.expenseflow.entity.Receipt;
import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.repository.ExpenseRepository;
import com.expenseflow.expenseflow.repository.ReceiptRepository;
import com.expenseflow.expenseflow.repository.UserRepository;

import jakarta.transaction.Transactional;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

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
        this.storagePath = receiptStoragePath.toAbsolutePath().normalize();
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

    // Get an expense belonging to the logged-in employee.
    private Expense getEmployeeExpense(
            Long expenseId,
            User employee) {

        if (expenseId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense ID is required"
            );
        }

        return expenseRepository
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
    }

    // Upload a receipt for an employee's expense.
    @Transactional
    public ReceiptResponse uploadReceipt(
            Long expenseId,
            MultipartFile file) {

        User employee = getCurrentEmployee();

        Expense expense = getEmployeeExpense(expenseId, employee);

        // Check whether file is empty.
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select a file"
            );
        }

        // Check file size.
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File size must not exceed 5 MB"
            );
        }

        // Validate original filename.
        String originalFileName = file.getOriginalFilename();

        if (originalFileName == null ||
                originalFileName.isBlank() ||
                originalFileName.contains("/") ||
                originalFileName.contains("\\") ||
                originalFileName.length() > 255 ||
                originalFileName.chars().anyMatch(Character::isISOControl)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid file name"
            );
        }

        String lowerFileName =
                originalFileName.toLowerCase(Locale.ROOT);

        String contentType = file.getContentType();

        // Validate allowed file extensions and content types.
        boolean validPdf = lowerFileName.endsWith(".pdf")
                && "application/pdf".equalsIgnoreCase(contentType);

        boolean validJpeg = (
                lowerFileName.endsWith(".jpg") ||
                lowerFileName.endsWith(".jpeg"))
                && "image/jpeg".equalsIgnoreCase(contentType);

        boolean validPng = lowerFileName.endsWith(".png")
                && "image/png".equalsIgnoreCase(contentType);

        if (!validPdf && !validJpeg && !validPng) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only PDF, JPG, JPEG and PNG files are allowed"
            );
        }

        // Read uploaded file.
        byte[] fileBytes;

        try {
            fileBytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to read uploaded file",
                    ex
            );
        }

        // Verify actual file size.
        if (fileBytes.length == 0 ||
                fileBytes.length > MAX_FILE_SIZE) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid file size"
            );
        }

        // Validate file signature.
        boolean validSignature = false;

        if (validPdf) {

            validSignature = startsWith(
                    fileBytes,
                    new byte[]{
                            '%', 'P', 'D', 'F', '-'
                    }
            );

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

            validSignature = startsWith(
                    fileBytes,
                    pngSignature
            );
        }

        if (!validSignature) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File content does not match its file type"
            );
        }

        // Generate unique stored filename.
        String extension = lowerFileName.substring(
                lowerFileName.lastIndexOf(".")
        );

        String storedFileName = UUID.randomUUID() + extension;

        Path destination = null;

        try {

            // Create storage directory if it does not exist.
            Files.createDirectories(storagePath);

            Path storageRoot = storagePath.toRealPath();

            destination = storageRoot.resolve(storedFileName)
                    .normalize();

            // Prevent path traversal.
            if (!destination.startsWith(storageRoot)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid storage path"
                );
            }

            // Store file.
            Files.write(
                    destination,
                    fileBytes,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
            );

            // Save receipt metadata.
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

            // Remove stored file if metadata saving fails.
            if (destination != null) {
                try {
                    Files.deleteIfExists(destination);
                } catch (IOException cleanupException) {
                    ex.addSuppressed(cleanupException);
                }
            }

            if (ex instanceof ResponseStatusException responseException) {
                throw responseException;
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to store receipt",
                    ex
            );
        }
    }

    // Check whether file starts with the expected signature.
    private boolean startsWith(
            byte[] content,
            byte[] signature) {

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

    // Get all receipts belonging to an employee's expense.
    @Transactional
    public List<ReceiptResponse> getReceiptsByExpenseId(
            Long expenseId) {

        User employee = getCurrentEmployee();

        getEmployeeExpense(expenseId, employee);

        List<Receipt> receipts =
                receiptRepository
                        .findByExpense_ExpenseIdAndExpense_Employee_UserId(
                                expenseId,
                                employee.getUserId()
                        );

        return receipts.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get a specific receipt belonging to an employee's expense.
    @Transactional
    public ReceiptResponse getReceiptById(
            Long expenseId,
            Long receiptId) {

        User employee = getCurrentEmployee();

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
                        )
                );

        return mapToResponse(receipt);
    }

    // Download a receipt after verifying employee ownership.
    @Transactional
    public ResponseEntity<Resource> downloadReceipt(
            Long expenseId,
            Long receiptId) {

        User employee = getCurrentEmployee();

        // Verify receipt, expense and employee ownership.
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
                        )
                );

        try {

            // Resolve the actual storage directory.
            Path storageRoot = storagePath.toRealPath();

            // Resolve the actual file path.
            Path filePath = Path.of(receipt.getStoragePath())
                    .toRealPath();

            // Validate that the file is inside the storage directory.
            if (!filePath.startsWith(storageRoot) ||
                    !Files.isRegularFile(filePath) ||
                    !Files.isReadable(filePath)) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Receipt file not found"
                );
            }

            // Create file resource.
            Resource resource = new FileSystemResource(filePath);

            // Prepare content type.
            MediaType mediaType;

            try {
                mediaType = MediaType.parseMediaType(
                        receipt.getContentType()
                );
            } catch (Exception ex) {
                mediaType = MediaType.APPLICATION_OCTET_STREAM;
            }

            // Prepare secure download headers.
            ContentDisposition contentDisposition =
                    ContentDisposition.attachment()
                            .filename(
                                    receipt.getFileName(),
                                    StandardCharsets.UTF_8
                            )
                            .build();

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .contentLength(Files.size(filePath))
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            contentDisposition.toString()
                    )
                    .header(
        "X-Content-Type-Options",
        "nosniff"
)
                    .body(resource);

        } catch (IOException ex) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Receipt file not found",
                    ex
            );
        }
    }

    // Convert Receipt entity into ReceiptResponse DTO.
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
