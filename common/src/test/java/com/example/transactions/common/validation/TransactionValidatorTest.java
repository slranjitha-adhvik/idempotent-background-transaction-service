package com.example.transactions.common.validation;

import com.example.transactions.common.model.TransactionRequest;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

public final class TransactionValidatorTest {
    private final TransactionValidator validator = new TransactionValidator();

    private TransactionValidatorTest() {}

    public static void main(String[] args) {
        TransactionValidatorTest test = new TransactionValidatorTest();
        test.parsesAndNormalizesValidRequest();
        test.acceptsReversalType();
        test.rejectsMissingRequiredFields();
        test.rejectsInvalidTypeAmountCurrencyAndSequence();
        System.out.println("All common validation tests passed.");
    }

    private void parsesAndNormalizesValidRequest() {
        TransactionRequest request = validator.validate(validRequest());

        check(request.getTransactionId().equals("tx-1"), "transactionId should be retained");
        check(request.getRequestId().equals("req-1"), "requestId should be retained");
        check(request.getAccountId().equals("acc-1"), "accountId should be retained");
        check(request.getTransactionType().equals("CREDIT"), "type should be normalized");
        check(request.getAmount().compareTo(new BigDecimal("12.50")) == 0,
                "amount should be parsed as decimal");
        check(request.getCurrency().equals("USD"), "currency should be normalized");
        check(request.getSequenceNumber() == 1, "sequenceNumber should be parsed");
    }

    private void rejectsMissingRequiredFields() {
        Map<String, String> missingAccount = validRequest();
        missingAccount.remove("accountId");
        expectInvalid(missingAccount, "accountId");

        Map<String, String> blankRequestId = validRequest();
        blankRequestId.put("requestId", " ");
        expectInvalid(blankRequestId, "requestId");
        expectInvalid(null, "transaction");
    }

    private void acceptsReversalType() {
        Map<String, String> reversal = validRequest();
        reversal.put("transactionType", "reversal");

        TransactionRequest request = validator.validate(reversal);

        check(request.getTransactionType().equals("REVERSAL"),
                "reversal type should be accepted and normalized");
    }

    private void rejectsInvalidTypeAmountCurrencyAndSequence() {
        Map<String, String> invalidType = validRequest();
        invalidType.put("transactionType", "TRANSFER");
        expectInvalid(invalidType, "transactionType");

        Map<String, String> invalidAmount = validRequest();
        invalidAmount.put("amount", "0");
        expectInvalid(invalidAmount, "amount");

        Map<String, String> invalidCurrency = validRequest();
        invalidCurrency.put("currency", "US");
        expectInvalid(invalidCurrency, "currency");

        Map<String, String> invalidSequence = validRequest();
        invalidSequence.put("sequenceNumber", "0");
        expectInvalid(invalidSequence, "sequenceNumber");
    }

    private void expectInvalid(Map<String, String> input, String expectedMessagePart) {
        try {
            validator.validate(input);
            throw new AssertionError("Expected validation failure for " + expectedMessagePart);
        } catch (IllegalArgumentException error) {
            check(error.getMessage().contains(expectedMessagePart),
                    "validation error should identify " + expectedMessagePart);
        }
    }

    private static Map<String, String> validRequest() {
        return new HashMap<>(Map.of(
                "transactionId", "tx-1",
                "requestId", "req-1",
                "accountId", "acc-1",
                "transactionType", "credit",
                "amount", "12.50",
                "currency", "usd",
                "sequenceNumber", "1"));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
