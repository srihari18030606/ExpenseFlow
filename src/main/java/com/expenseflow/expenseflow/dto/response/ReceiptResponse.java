
package com.expenseflow.expenseflow.dto.response;

import java.time.OffsetDateTime;

public record ReceiptResponse(

        Long receiptId,
        Long expenseId,
        String fileName,
        String contentType,
        Long fileSizeBytes,
        OffsetDateTime uploadedAt

) {}
