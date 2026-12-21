package com.example.transactions.fdel1;

import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.fdel1.service.TransactionService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class TransactionServiceTest {
    private TransactionServiceTest() {}

    public static void main(String[] args) {
        processesOutOfOrderRequestsInSequence();
        duplicateDoesNotApplyTwice();
        reversalIsAppliedAsDebitAdjustment();
        invalidRowDoesNotStopBatch();
        System.out.println("All FDE L1 tests passed.");
    }

    private static void processesOutOfOrderRequestsInSequence() {
        TransactionService service = new TransactionService();
        List<TransactionResult> results = service.processBatch(List.of(
                row("tx-2", "req-2", "ACC-1", "DEBIT", "4", 2),
                row("tx-1", "req-1", "ACC-1", "CREDIT", "10", 1)));

        check(results.get(0).getStatus() == TransactionStatus.PROCESSED,
                "seq 2 should process after seq 1 arrives");
        check(results.get(1).getStatus() == TransactionStatus.PROCESSED,
                "seq 1 should process");
        check(service.getBalances().get("ACC-1").compareTo(new BigDecimal("6")) == 0,
                "balance should reflect sequence-ordered effects");
    }

    private static void duplicateDoesNotApplyTwice() {
        TransactionService service = new TransactionService();
        service.processBatch(List.of(row("tx-1", "req-1", "ACC-1", "CREDIT", "10", 1)));

        TransactionResult duplicate = service.processBatch(
                List.of(row("tx-1", "req-replay", "ACC-1", "CREDIT", "10", 1))).get(0);

        check(duplicate.getStatus() == TransactionStatus.DUPLICATE,
                "same transaction should be marked duplicate");
        check(service.getBalances().get("ACC-1").compareTo(new BigDecimal("10")) == 0,
                "duplicate must not alter balance");
    }

    private static void invalidRowDoesNotStopBatch() {
        TransactionService service = new TransactionService();
        List<TransactionResult> results = service.processBatch(List.of(
                row("tx-bad", "req-bad", "ACC-1", "CREDIT", "-1", 1),
                row("tx-good", "req-good", "ACC-2", "CREDIT", "5", 1)));

        check(results.get(0).getStatus() == TransactionStatus.FAILED,
                "invalid amount should fail");
        check(results.get(1).getStatus() == TransactionStatus.PROCESSED,
                "valid row should continue");
    }

    private static void reversalIsAppliedAsDebitAdjustment() {
        TransactionService service = new TransactionService();
        List<TransactionResult> results = service.processBatch(List.of(
                row("tx-credit", "req-credit", "ACC-1", "CREDIT", "10", 1),
                row("tx-reversal", "req-reversal", "ACC-1", "REVERSAL", "4", 2)));

        check(results.get(1).getStatus() == TransactionStatus.PROCESSED,
                "reversal type should process");
        check(service.getBalances().get("ACC-1").compareTo(new BigDecimal("6")) == 0,
                "reversal should subtract its amount in this simplified model");
    }

    private static Map<String, String> row(
            String transactionId,
            String requestId,
            String accountId,
            String type,
            String amount,
            int sequence) {
        return Map.of(
                "transactionId", transactionId,
                "requestId", requestId,
                "accountId", accountId,
                "transactionType", type,
                "amount", amount,
                "currency", "USD",
                "sequenceNumber", Integer.toString(sequence));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
