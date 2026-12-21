package com.example.transactions.common.model;

import java.math.BigDecimal;

/** Validated and normalized transaction data used by the processing services. */
public final class TransactionRequest {
    private final String transactionId;
    private final String requestId;
    private final String accountId;
    private final String transactionType;
    private final BigDecimal amount;
    private final String currency;
    private final int sequenceNumber;

    /**
     * Creates a validated transaction request.
     *
     * @param transactionId business transaction identifier used for deduplication
     * @param requestId unique identifier for this submission
     * @param accountId account whose balance and sequence are affected
     * @param transactionType validated transaction type
     * @param amount positive transaction amount
     * @param currency validated three-letter currency code
     * @param sequenceNumber account-local ordering number
     */
    public TransactionRequest(
            String transactionId,
            String requestId,
            String accountId,
            String transactionType,
            BigDecimal amount,
            String currency,
            int sequenceNumber) {
        this.transactionId = transactionId;
        this.requestId = requestId;
        this.accountId = accountId;
        this.transactionType = transactionType;
        this.amount = amount;
        this.currency = currency;
        this.sequenceNumber = sequenceNumber;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    /**
     * Compares transaction data while excluding IDs used to identify the request.
     *
     * @param other request to compare
     * @return true when the account, type, amount, currency, and sequence match
     */
    public boolean hasSameBusinessFields(TransactionRequest other) {
        return accountId.equals(other.accountId)
                && transactionType.equals(other.transactionType)
                && amount.compareTo(other.amount) == 0
                && currency.equals(other.currency)
                && sequenceNumber == other.sequenceNumber;
    }
}
