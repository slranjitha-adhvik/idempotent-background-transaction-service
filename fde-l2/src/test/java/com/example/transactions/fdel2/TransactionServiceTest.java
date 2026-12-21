package com.example.transactions.fdel2;

import com.example.transactions.fdel2.model.LedgerEntry;
import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.fdel2.service.TransactionService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class TransactionServiceTest {
    private TransactionServiceTest() {}

    public static void main(String[] args) {
        outOfOrderRecordsAreAppliedInSequence();
        missingSequenceWaitsUntilGapArrives();
        acceptanceScenarioRetriesNewAccountSequenceOnce();
        duplicateAndConflictingReplayDoNotRepeatEffect();
        reversalIsAppliedAsDebitAdjustment();
        invalidRecordDoesNotStopBatch();
        transientFailureRetriesWithoutDuplicateEffect();
        retryExhaustionBlocksOrderAndOperatorRetryUnblocks();
        permanentFailureDuringOperatorRetryConsumesSequence();
        debitFailureDoesNotChangeBalanceAndConsumesSequence();
        reusedRequestIdCannotClaimAnotherTransaction();
        System.out.println("All transaction service tests passed.");
    }

    private static void outOfOrderRecordsAreAppliedInSequence() {
        TransactionService service = new TransactionService();

        List<TransactionResult> results = service.processBatch(List.of(
                transaction("tx-2", "req-2", 2, "ACC-1", "DEBIT", "4"),
                transaction("tx-1", "req-1", 1, "ACC-1", "CREDIT", "10")));

        check(results.get(0).getStatus() == TransactionStatus.PROCESSED, "seq 2 should complete");
        check(results.get(1).getStatus() == TransactionStatus.PROCESSED, "seq 1 should complete");
        check(service.ledger().stream().map(LedgerEntry::transactionId).toList()
                .equals(List.of("tx-1", "tx-2")), "ledger must follow sequence order");
        check(service.balances().get("ACC-1").compareTo(new BigDecimal("6")) == 0,
                "balance should include both ordered effects");
    }

    private static void missingSequenceWaitsUntilGapArrives() {
        TransactionService service = new TransactionService();
        TransactionResult first = service.processBatch(
                List.of(transaction("tx-2", "req-2", 2, "ACC-1", "CREDIT", "10"))).getFirst();

        check(first.getStatus() == TransactionStatus.PENDING, "future sequence must be pending");
        check(service.ledger().isEmpty(), "pending transaction must have no effect");

        service.processBatch(List.of(transaction("tx-1", "req-1", 1, "ACC-1", "CREDIT", "10")));

        check(first.getStatus() == TransactionStatus.PROCESSED,
                "gap arrival should drain pending sequence");
        check(service.ledger().stream().map(LedgerEntry::transactionId).toList()
                .equals(List.of("tx-1", "tx-2")), "transactions must process in order");
    }

    private static void acceptanceScenarioRetriesNewAccountSequenceOnce() {
        TransactionService service = new TransactionService(2, Map.of("TXN-2005", 1));
        List<TransactionResult> results = service.processBatch(List.of(
                transaction("TXN-2002", "REQ-2", 2, "ACC-201", "DEBIT", "40"),
                transaction("TXN-2001", "REQ-1", 1, "ACC-201", "CREDIT", "100"),
                transaction("TXN-2002", "REQ-2-DUP", 2, "ACC-201", "DEBIT", "40"),
                transaction("TXN-2003", "REQ-3", 3, "ACC-201", "CREDIT", "25"),
                transaction("TXN-2004", "REQ-4", 1, "ACC-202", "DEBIT", "-10"),
                transaction("TXN-2005", "REQ-5", 1, "ACC-203", "CREDIT", "500")));

        check(results.stream().map(TransactionResult::getStatus).toList().equals(List.of(
                        TransactionStatus.PROCESSED,
                        TransactionStatus.PROCESSED,
                        TransactionStatus.DUPLICATE,
                        TransactionStatus.PROCESSED,
                        TransactionStatus.FAILED,
                        TransactionStatus.PROCESSED)),
                "acceptance rows should isolate invalid, duplicate, ordered, and retried outcomes");
        check(results.get(5).getAttempts() == 2,
                "new account sequence 1 should retry the injected transient failure once");
        check(service.ledger().stream().map(LedgerEntry::transactionId).toList().equals(List.of(
                        "TXN-2001", "TXN-2002", "TXN-2003", "TXN-2005")),
                "acceptance rows should create one effect per processed transaction in order");
        check(service.balances().get("ACC-201").compareTo(new BigDecimal("85")) == 0,
                "ordered account transactions should produce the expected final balance");
        check(service.balances().get("ACC-203").compareTo(new BigDecimal("500")) == 0,
                "retried transaction should apply its balance effect once");
        check(service.summary().get(TransactionStatus.DUPLICATE) == 1,
                "acceptance summary should count the duplicate");
    }

    private static void duplicateAndConflictingReplayDoNotRepeatEffect() {
        TransactionService service = new TransactionService();
        service.processBatch(List.of(transaction("tx-1", "req-1", 1, "ACC-1", "CREDIT", "10")));

        List<TransactionResult> results = service.processBatch(List.of(
                transaction("tx-1", "req-1-replay", 1, "ACC-1", "CREDIT", "10"),
                transaction("tx-1", "req-conflict", 1, "ACC-1", "CREDIT", "11"),
                transaction("tx-1", "req-1", 1, "ACC-1", "CREDIT", "12")));

        check(results.get(0).getStatus() == TransactionStatus.DUPLICATE,
                "same business request is duplicate");
        check(results.get(1).getStatus() == TransactionStatus.FAILED,
                "changed payload must fail");
        check(results.get(2).getStatus() == TransactionStatus.FAILED,
                "reusing a request ID with changed business fields must fail");
        check(service.ledger().size() == 1, "replays must not add ledger effects");
        check(service.balances().get("ACC-1").compareTo(new BigDecimal("10")) == 0,
                "replays must not update balance");
    }

    private static void invalidRecordDoesNotStopBatch() {
        TransactionService service = new TransactionService();
        List<TransactionResult> results = service.processBatch(List.of(
                transaction("tx-bad", "req-bad", 1, "ACC-1", "CREDIT", "-1"),
                transaction("tx-good", "req-good", 1, "ACC-2", "CREDIT", "10")));

        check(results.get(0).getStatus() == TransactionStatus.FAILED, "invalid amount must fail");
        check(results.get(1).getStatus() == TransactionStatus.PROCESSED,
                "later valid row must process");
        check(service.ledger().size() == 1, "invalid row must not create a ledger entry");
    }

    private static void reversalIsAppliedAsDebitAdjustment() {
        TransactionService service = new TransactionService();
        List<TransactionResult> results = service.processBatch(List.of(
                transaction("tx-credit", "req-credit", 1, "ACC-1", "CREDIT", "10"),
                transaction("tx-reversal", "req-reversal", 2, "ACC-1", "REVERSAL", "4")));

        check(results.get(1).getStatus() == TransactionStatus.PROCESSED,
                "reversal type should process");
        check(service.balances().get("ACC-1").compareTo(new BigDecimal("6")) == 0,
                "reversal should subtract its amount in this simplified model");
    }

    private static void transientFailureRetriesWithoutDuplicateEffect() {
        TransactionService service = new TransactionService(2, Map.of("tx-1", 1));
        TransactionResult result = service.processBatch(
                List.of(transaction("tx-1", "req-1", 1, "ACC-1", "CREDIT", "10"))).getFirst();

        check(result.getStatus() == TransactionStatus.PROCESSED, "retry should eventually process");
        check(result.getAttempts() == 2, "one simulated failure means two attempts");
        check(result.getError() == null, "successful retry should clear transient error");
        check(service.ledger().size() == 1, "retry must apply the effect once");
        check(service.balances().get("ACC-1").compareTo(new BigDecimal("10")) == 0,
                "retry must update balance once");
    }

    private static void retryExhaustionBlocksOrderAndOperatorRetryUnblocks() {
        TransactionService service = new TransactionService(1, Map.of("tx-1", 2));
        List<TransactionResult> results = service.processBatch(List.of(
                transaction("tx-1", "req-1", 1, "ACC-1", "CREDIT", "10"),
                transaction("tx-2", "req-2", 2, "ACC-1", "CREDIT", "10")));

        check(results.get(0).getStatus() == TransactionStatus.FAILED,
                "exhausted transaction must fail");
        check(results.get(1).getStatus() == TransactionStatus.PENDING,
                "later sequence must remain pending");
        check(service.ledger().isEmpty(), "failed sequence must have no partial effect");

        check(service.retryFailed("tx-1"), "operator retry should succeed");
        check(results.get(0).getStatus() == TransactionStatus.PROCESSED,
                "retried transaction should process");
        check(results.get(1).getStatus() == TransactionStatus.PROCESSED,
                "unblocked transaction should drain");
        check(service.ledger().stream().map(LedgerEntry::transactionId).toList()
                .equals(List.of("tx-1", "tx-2")), "recovery must preserve order");
    }

    private static void permanentFailureDuringOperatorRetryConsumesSequence() {
        TransactionService service = new TransactionService(1, Map.of("tx-1", 2));
        List<TransactionResult> results = service.processBatch(List.of(
                transaction("tx-1", "req-1", 1, "ACC-1", "DEBIT", "10"),
                transaction("tx-2", "req-2", 2, "ACC-1", "CREDIT", "5")));

        check(results.get(0).getStatus() == TransactionStatus.FAILED,
                "transient retry exhaustion should leave the head failed");
        check(results.get(1).getStatus() == TransactionStatus.PENDING,
                "later sequence should wait before operator recovery");
        check(!service.retryFailed("tx-1"),
                "operator retry should report false when the business operation fails");
        check(results.get(0).getStatus() == TransactionStatus.FAILED,
                "permanent failure during operator retry should remain failed");
        check(results.get(1).getStatus() == TransactionStatus.PROCESSED,
                "permanent operator-retry failure should still advance the sequence");
        check(service.ledger().stream().map(LedgerEntry::transactionId).toList()
                .equals(List.of("tx-2")), "only the later successful transaction is posted");
        check(service.balances().get("ACC-1").compareTo(new BigDecimal("5")) == 0,
                "the later transaction should update the balance after the failed debit");
    }

    private static void debitFailureDoesNotChangeBalanceAndConsumesSequence() {
        TransactionService service = new TransactionService();
        List<TransactionResult> results = service.processBatch(List.of(
                transaction("tx-1", "req-1", 1, "ACC-1", "DEBIT", "10"),
                transaction("tx-2", "req-2", 2, "ACC-1", "CREDIT", "5")));

        check(results.get(0).getStatus() == TransactionStatus.FAILED, "overdraft debit must fail");
        check(results.get(1).getStatus() == TransactionStatus.PROCESSED,
                "next sequence should continue");
        check(service.balances().get("ACC-1").compareTo(new BigDecimal("5")) == 0,
                "failed debit must not change balance");
        check(service.ledger().stream().map(LedgerEntry::transactionId).toList()
                .equals(List.of("tx-2")), "only successful transaction is posted");
    }

    private static void reusedRequestIdCannotClaimAnotherTransaction() {
        TransactionService service = new TransactionService();
        service.processBatch(List.of(transaction(
                "tx-1", "req-shared", 1, "ACC-1", "CREDIT", "10")));
        TransactionResult result = service.processBatch(List.of(transaction(
                "tx-2", "req-shared", 2, "ACC-1", "CREDIT", "10"))).getFirst();

        check(result.getStatus() == TransactionStatus.FAILED, "request ID conflict must fail");
        check(service.ledger().size() == 1, "conflicting request ID must not post effect");
    }

    private static Map<String, String> transaction(
            String transactionId,
            String requestId,
            int sequence,
            String accountId,
            String type,
            String amount) {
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
