package com.example.transactions.fdel2.model;

import com.example.transactions.common.model.TransactionRequest;
import com.example.transactions.common.model.TransactionResult;

/** L2 processing state that links a validated request to its mutable result. */
public final class TransactionRecord {
    private final TransactionRequest request;
    private final TransactionResult result;
    private boolean retryable;

    /**
     * Creates an L2 record for the accepted request and its processing outcome.
     *
     * @param request validated transaction data
     * @param result mutable status and attempt details for that transaction
     */
    public TransactionRecord(TransactionRequest request, TransactionResult result) {
        this.request = request;
        this.result = result;
    }

    public TransactionRequest getRequest() {
        return request;
    }

    public TransactionResult getResult() {
        return result;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public void setRetryable(boolean retryable) {
        this.retryable = retryable;
    }
}
