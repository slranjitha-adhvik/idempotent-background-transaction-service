package com.example.transactions.fdel1.service;

import com.example.transactions.common.model.TransactionRequest;
import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.common.service.TransactionProcessingPort;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

/** Applies accepted L1 requests in account-sequence order using in-memory balances. */
public final class TransactionProcessingService implements TransactionProcessingPort {
    private static final Logger LOGGER =
            Logger.getLogger(TransactionProcessingService.class.getName());

    private static final class PendingTransaction {
        private final TransactionRequest request;
        private final TransactionResult result;

        private PendingTransaction(TransactionRequest request, TransactionResult result) {
            this.request = request;
            this.result = result;
        }
    }

    private final Map<String, Map<Integer, PendingTransaction>> pendingByAccount = new HashMap<>();
    private final Map<String, Integer> nextSequenceByAccount = new HashMap<>();
    private final Map<String, BigDecimal> balances = new TreeMap<>();

    /**
     * Rejects stale sequence numbers and sequences already reserved by another request.
     *
     * @return an explanation when the sequence is invalid, otherwise {@code null}
     */
    @Override
    public String validateSequence(TransactionRequest request) {
        int expected = nextSequenceByAccount.getOrDefault(request.getAccountId(), 1);
        if (request.getSequenceNumber() < expected) {
            return "sequenceNumber is older than the next expected sequence";
        }
        Map<Integer, PendingTransaction> accountPending =
                pendingByAccount.get(request.getAccountId());
        if (accountPending != null && accountPending.containsKey(request.getSequenceNumber())) {
            return "account sequence is already reserved";
        }
        return null;
    }

    /** Reserves a valid account sequence until it can be applied in order. */
    @Override
    public void enqueue(TransactionRequest request, TransactionResult result) {
        pendingByAccount
                .computeIfAbsent(request.getAccountId(), ignored -> new TreeMap<>())
                .put(request.getSequenceNumber(), new PendingTransaction(request, result));
        nextSequenceByAccount.putIfAbsent(request.getAccountId(), 1);
    }

    /** Drains ready transactions for each account touched by the current batch. */
    @Override
    public void processAccounts(List<String> accountIds) {
        for (String accountId : accountIds) {
            drain(accountId);
        }
    }

    /** Returns an immutable snapshot of the current in-memory balances. */
    public Map<String, BigDecimal> getBalances() {
        return Map.copyOf(balances);
    }

    /** Applies consecutive sequences and leaves future sequences pending across gaps. */
    private void drain(String accountId) {
        Map<Integer, PendingTransaction> accountPending = pendingByAccount.get(accountId);
        while (true) {
            int expected = nextSequenceByAccount.get(accountId);
            PendingTransaction transaction = accountPending.get(expected);
            if (transaction == null) {
                markFutureTransactionsPending(accountPending, expected);
                return;
            }

            apply(transaction);
            accountPending.remove(expected);
            nextSequenceByAccount.put(accountId, expected + 1);
        }
    }

    /** Marks queued transactions as pending when an earlier sequence is missing. */
    private void markFutureTransactionsPending(
            Map<Integer, PendingTransaction> accountPending, int expected) {
        for (Map.Entry<Integer, PendingTransaction> entry : accountPending.entrySet()) {
            if (entry.getKey() > expected
                    && entry.getValue().result.getStatus() == TransactionStatus.RECEIVED) {
                entry.getValue().result.setStatus(TransactionStatus.PENDING);
            }
        }
    }

    /** Calculates a balance change before committing it, rejecting overdrafts without mutation. */
    private void apply(PendingTransaction transaction) {
        TransactionRequest request = transaction.request;
        BigDecimal current = balances.getOrDefault(request.getAccountId(), BigDecimal.ZERO);
        BigDecimal updated = request.getTransactionType().equals("CREDIT")
                ? current.add(request.getAmount())
                : current.subtract(request.getAmount());

        if (updated.signum() < 0) {
            transaction.result.setStatus(TransactionStatus.FAILED);
            transaction.result.setError("debit would result in a negative balance");
            LOGGER.warning("transaction_failed transaction_id=" + request.getTransactionId());
            return;
        }

        balances.put(request.getAccountId(), updated);
        transaction.result.setStatus(TransactionStatus.PROCESSED);
        LOGGER.info("transaction_processed transaction_id=" + request.getTransactionId());
    }
}
