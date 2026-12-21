package com.example.transactions.common.model;

/** Mutable processing outcome whose status and attempts advance during execution. */
public final class TransactionResult {
    private final String transactionId;
    private final String requestId;
    private TransactionStatus status;
    private int attempts;
    private String error;

    /**
     * Creates a result with no processing attempts yet recorded.
     *
     * @param transactionId business transaction identifier, if available
     * @param requestId request identifier, if available
     * @param status initial processing status
     * @param error initial failure detail, if any
     */
    public TransactionResult(
            String transactionId,
            String requestId,
            TransactionStatus status,
            String error) {
        this(transactionId, requestId, status, 0, error);
    }

    /**
     * Creates a result with an explicit attempt count.
     *
     * @param transactionId business transaction identifier, if available
     * @param requestId request identifier, if available
     * @param status current processing status
     * @param attempts number of processing attempts so far
     * @param error failure detail, if any
     */
    public TransactionResult(
            String transactionId,
            String requestId,
            TransactionStatus status,
            int attempts,
            String error) {
        this.transactionId = transactionId;
        this.requestId = requestId;
        this.status = status;
        this.attempts = attempts;
        this.error = error;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getRequestId() {
        return requestId;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public void setStatus(TransactionStatus status) {
        this.status = status;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }
}
