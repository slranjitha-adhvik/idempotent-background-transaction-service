package com.example.transactions.fdel2.service;

import com.example.transactions.fdel2.model.LedgerEntry;
import com.example.transactions.fdel2.model.TransactionRecord;
import com.example.transactions.common.model.TransactionRequest;
import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.common.service.TransactionProcessingPort;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

/**
 * Owns L2 sequence reservations, retries, in-memory balances, and ledger effects.
 */
public final class TransactionProcessingService implements TransactionProcessingPort {
    private static final Logger LOGGER =
            Logger.getLogger(TransactionProcessingService.class.getName());

    private static final class TransientProcessingException extends Exception {
        private static final long serialVersionUID = 1L;

        private TransientProcessingException(String message) {
            super(message);
        }
    }

    private static final class PermanentProcessingException extends Exception {
        private static final long serialVersionUID = 1L;

        private PermanentProcessingException(String message) {
            super(message);
        }
    }

    private final int maxRetries;
    private final Map<String, Integer> remainingTransientFailures;
    private final Map<String, Map<Integer, String>> sequenceOwners = new HashMap<>();
    private final Map<String, Map<Integer, TransactionRecord>> pending = new HashMap<>();
    private final Map<String, TransactionRecord> records = new HashMap<>();
    private final Map<String, Integer> nextSequence = new HashMap<>();
    private final Map<String, BigDecimal> balances = new TreeMap<>();
    private final List<LedgerEntry> ledger = new ArrayList<>();

    /**
     * Configures bounded automatic retries and simulated transient failures.
     *
     * @param maxRetries retries allowed after the initial attempt
     * @param transientFailures number of simulated failures keyed by transaction ID
     */
    public TransactionProcessingService(
            int maxRetries, Map<String, Integer> transientFailures) {
        if (maxRetries < 0) {
            throw new IllegalArgumentException("maxRetries cannot be negative");
        }
        for (int failures : transientFailures.values()) {
            if (failures < 0) {
                throw new IllegalArgumentException("transient failure counts cannot be negative");
            }
        }
        this.maxRetries = maxRetries;
        this.remainingTransientFailures = new HashMap<>(transientFailures);
    }

    /**
     * Rejects stale or already-reserved account sequences before accepting a transaction.
     *
     * @return an explanation for invalid sequences, otherwise {@code null}
     */
    @Override
    public String validateSequence(TransactionRequest request) {
        int expected = nextSequence.computeIfAbsent(request.getAccountId(), ignored -> 1);
        if (request.getSequenceNumber() < expected) {
            return "sequenceNumber is older than the next expected sequence";
        }

        String reservedBy = sequenceOwners
                .computeIfAbsent(request.getAccountId(), ignored -> new HashMap<>())
                .get(request.getSequenceNumber());
        if (reservedBy != null) {
            return "account sequence is already reserved by another transaction";
        }
        return null;
    }

    /** Reserves the account sequence and buffers the transaction for ordered processing. */
    @Override
    public void enqueue(TransactionRequest request, TransactionResult result) {
        TransactionRecord record = new TransactionRecord(request, result);
        records.put(request.getTransactionId(), record);
        sequenceOwners.get(request.getAccountId())
                .put(request.getSequenceNumber(), request.getTransactionId());
        pending.computeIfAbsent(request.getAccountId(), ignored -> new TreeMap<>())
                .put(request.getSequenceNumber(), record);
    }

    /** Processes each touched account in sequence order without allowing cross-account blocking. */
    @Override
    public void processAccounts(List<String> accountIds) {
        for (String accountId : accountIds) {
            drainAccount(accountId);
        }
    }

    /**
     * Retries an exhausted transient failure only when it is still the account's head sequence.
     *
     * @return true when the retry succeeds and processing advances
     */
    public boolean retryFailed(String transactionId) {
        TransactionRecord record = records.get(transactionId);
        if (record == null) {
            throw new IllegalArgumentException("unknown transactionId: " + transactionId);
        }
        return retryFailedRecord(record);
    }

    private boolean retryFailedRecord(TransactionRecord record) {
        if (record.getResult().getStatus() != TransactionStatus.FAILED || !record.isRetryable()) {
            return false;
        }

        TransactionRequest request = record.getRequest();
        if (nextSequence.getOrDefault(request.getAccountId(), 1) != request.getSequenceNumber()) {
            return false;
        }

        attemptRecord(record);
        TransactionStatus status = record.getResult().getStatus();
        boolean permanentFailure =
                status == TransactionStatus.FAILED && !record.isRetryable();
        if (status == TransactionStatus.PROCESSED || permanentFailure) {
            consumeSequence(record);
            drainAccount(request.getAccountId());
            return status == TransactionStatus.PROCESSED;
        }
        return false;
    }

    /** Consumes a terminal head sequence and removes its retained pending entry. */
    private void consumeSequence(TransactionRecord record) {
        TransactionRequest request = record.getRequest();
        Map<Integer, TransactionRecord> accountPending = pending.get(request.getAccountId());
        if (accountPending != null) {
            accountPending.remove(request.getSequenceNumber(), record);
        }
        nextSequence.put(request.getAccountId(), request.getSequenceNumber() + 1);
    }

    /** Returns an immutable snapshot of successfully applied ledger entries. */
    public List<LedgerEntry> getLedger() {
        return List.copyOf(ledger);
    }

    /** Returns an immutable snapshot of the in-memory account balances. */
    public Map<String, BigDecimal> getBalances() {
        return Map.copyOf(balances);
    }

    /** Applies consecutive sequences, stopping at gaps or retryable failures. */
    private void drainAccount(String accountId) {
        Map<Integer, TransactionRecord> accountPending =
                pending.computeIfAbsent(accountId, ignored -> new TreeMap<>());
        while (true) {
            int sequence = nextSequence.get(accountId);
            TransactionRecord record = accountPending.get(sequence);
            if (record == null) {
                markFutureTransactionsPending(accountPending, sequence);
                return;
            }

            attemptRecord(record);
            if (record.getResult().getStatus() == TransactionStatus.FAILED
                    && record.isRetryable()) {
                markFutureTransactionsPending(accountPending, sequence);
                return;
            }

            accountPending.remove(sequence);
            nextSequence.put(accountId, sequence + 1);
        }
    }

    /** Marks later queued requests pending while an earlier sequence blocks the account. */
    private void markFutureTransactionsPending(
            Map<Integer, TransactionRecord> accountPending, int sequence) {
        for (Map.Entry<Integer, TransactionRecord> entry : accountPending.entrySet()) {
            if (entry.getKey() > sequence
                    && entry.getValue().getResult().getStatus() == TransactionStatus.RECEIVED) {
                entry.getValue().getResult().setStatus(TransactionStatus.PENDING);
            }
        }
    }

    /**
     * Runs bounded attempts and updates the result lifecycle without applying failed attempts.
     */
    private void attemptRecord(TransactionRecord record) {
        TransactionRequest request = record.getRequest();
        TransactionResult result = record.getResult();
        result.setStatus(TransactionStatus.PROCESSING);
        result.setError(null);
        record.setRetryable(false);

        for (int attempt = 1; attempt <= maxRetries + 1; attempt++) {
            result.setAttempts(result.getAttempts() + 1);
            try {
                simulateTransientFailure(request.getTransactionId());
                apply(request);
            } catch (TransientProcessingException error) {
                result.setError(error.getMessage());
                LOGGER.warning("transaction_retry transaction_id=" + request.getTransactionId()
                        + " attempt=" + attempt);
                if (attempt <= maxRetries) {
                    result.setStatus(TransactionStatus.RETRY_PENDING);
                    continue;
                }
                result.setStatus(TransactionStatus.FAILED);
                record.setRetryable(true);
                LOGGER.severe("transaction_failed transaction_id=" + request.getTransactionId()
                        + " status=" + result.getStatus() + " attempts=" + result.getAttempts());
                return;
            } catch (PermanentProcessingException error) {
                result.setError(error.getMessage());
                result.setStatus(TransactionStatus.FAILED);
                LOGGER.warning("transaction_failed transaction_id=" + request.getTransactionId()
                        + " status=" + result.getStatus() + " error=" + result.getError());
                return;
            }

            result.setStatus(TransactionStatus.PROCESSED);
            result.setError(null);
            LOGGER.info("transaction_processed transaction_id=" + request.getTransactionId()
                    + " status=" + result.getStatus() + " attempts=" + result.getAttempts());
            return;
        }
    }

    /** Injects configured transient failures before the business effect is applied. */
    private void simulateTransientFailure(String transactionId)
            throws TransientProcessingException {
        int remaining = remainingTransientFailures.getOrDefault(transactionId, 0);
        if (remaining > 0) {
            remainingTransientFailures.put(transactionId, remaining - 1);
            throw new TransientProcessingException("simulated transient processing failure");
        }
    }

    /**
     * Calculates the new balance first, then records the balance and ledger effect together.
     *
     * @throws PermanentProcessingException when a debit would overdraw the account
     */
    private void apply(TransactionRequest request) throws PermanentProcessingException {
        BigDecimal current = balances.getOrDefault(request.getAccountId(), BigDecimal.ZERO);
        BigDecimal updated;
        if (request.getTransactionType().equals("CREDIT")) {
            updated = current.add(request.getAmount());
        } else {
            updated = current.subtract(request.getAmount());
            if (updated.signum() < 0) {
                throw new PermanentProcessingException(
                        "debit would result in a negative balance");
            }
        }

        LedgerEntry entry = new LedgerEntry(
                request.getTransactionId(),
                request.getAccountId(),
                request.getSequenceNumber(),
                request.getTransactionType(),
                request.getAmount(),
                request.getCurrency(),
                updated);
        balances.put(request.getAccountId(), updated);
        ledger.add(entry);
    }
}
