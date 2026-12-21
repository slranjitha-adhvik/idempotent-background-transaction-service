package com.example.transactions.common.api.model;

import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.common.model.TransactionStatus;

/**
 * Immutable HTTP snapshot of one transaction result.
 *
 * @param transactionId business transaction identifier, or null when unavailable
 * @param requestId request/idempotency identifier, or null when unavailable
 * @param status final or current processing status when the response is created
 * @param attempts number of processing attempts recorded so far
 * @param error failure detail, or null when there is no recorded error
 */
public record TransactionOutcome(
        String transactionId,
        String requestId,
        TransactionStatus status,
        int attempts,
        String error) {
    /**
     * Copies the current result fields so later state transitions cannot alter this response.
     *
     * @param result mutable service result to snapshot
     * @return immutable outcome for the API response
     */
    public static TransactionOutcome from(TransactionResult result) {
        return new TransactionOutcome(
                result.getTransactionId(),
                result.getRequestId(),
                result.getStatus(),
                result.getAttempts(),
                result.getError());
    }
}
