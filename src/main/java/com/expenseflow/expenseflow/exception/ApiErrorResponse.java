
package com.expenseflow.expenseflow.exception;

import java.time.OffsetDateTime;

public record ApiErrorResponse(
        int status,
        String error,
        String message,
        OffsetDateTime timestamp
) {
}
