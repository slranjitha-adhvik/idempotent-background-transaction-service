package com.example.transactions.common.validation;

import com.example.transactions.common.model.TransactionRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Validates and normalizes raw transaction fields shared by the L1 and L2 services. */
public final class TransactionValidator {
    private static final Pattern CURRENCY_PATTERN = Pattern.compile("[A-Za-z]{3}");
    private static final List<String> REQUIRED_FIELDS = List.of(
            "transactionId", "requestId", "accountId", "transactionType",
            "amount", "currency", "sequenceNumber");

    /**
     * Validates mandatory identifiers, business fields, currency, amount, and account sequence.
     *
     * @param raw untrusted transaction fields keyed by their documented names
     * @return normalized immutable transaction request
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    public TransactionRequest validate(Map<String, String> raw) {
        if (raw == null) {
            throw new IllegalArgumentException("transaction must be an object");
        }
        for (String field : REQUIRED_FIELDS) {
            if (raw.get(field) == null) {
                throw new IllegalArgumentException("missing required field: " + field);
            }
        }

        String transactionId = requiredText(raw, "transactionId");
        String requestId = requiredText(raw, "requestId");
        String accountId = requiredText(raw, "accountId");
        String type = requiredText(raw, "transactionType").toUpperCase(Locale.ROOT);
        if (!type.equals("CREDIT") && !type.equals("DEBIT") && !type.equals("REVERSAL")) {
            throw new IllegalArgumentException(
                    "transactionType must be CREDIT, DEBIT, or REVERSAL");
        }

        String currency = requiredText(raw, "currency");
        if (!CURRENCY_PATTERN.matcher(currency).matches()) {
            throw new IllegalArgumentException("currency must be a three-letter code");
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(raw.get("amount").trim());
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("amount must be a valid positive number");
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }

        int sequenceNumber;
        try {
            sequenceNumber = Integer.parseInt(raw.get("sequenceNumber").trim());
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("sequenceNumber must be a positive integer");
        }
        if (sequenceNumber < 1) {
            throw new IllegalArgumentException("sequenceNumber must be a positive integer");
        }

        return new TransactionRequest(
                transactionId,
                requestId,
                accountId,
                type,
                amount,
                currency.toUpperCase(Locale.ROOT),
                sequenceNumber);
    }

    /** Returns a trimmed non-empty field value or rejects it with a field-specific error. */
    private static String requiredText(Map<String, String> raw, String field) {
        String value = raw.get(field);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must be a non-empty string");
        }
        return value.trim();
    }
}
