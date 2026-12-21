package com.example.transactions.fdel2.service;

import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.common.service.AbstractTransactionService;
import com.example.transactions.common.validation.TransactionValidator;
import com.example.transactions.fdel2.model.LedgerEntry;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Adds L2 retry, ledger, and processing-report APIs to the shared transaction flow. */
public final class TransactionService extends AbstractTransactionService {
    private final TransactionProcessingService processingService;

    /** Creates the L2 service with two automatic retries and no injected failures. */
    public TransactionService() {
        this(2, Map.of());
    }

    /** Creates the L2 service with configurable retry behavior. */
    public TransactionService(int maxRetries, Map<String, Integer> transientFailures) {
        this(new TransactionValidator(),
                new TransactionProcessingService(maxRetries, transientFailures));
    }

    /** Creates the L2 service with injected common validation and L2 processing components. */
    public TransactionService(
            TransactionValidator validator, TransactionProcessingService processingService) {
        super(validator, processingService);
        this.processingService = processingService;
    }

    /**
     * Requests operator recovery for a transiently failed transaction.
     *
     * @param transactionId business transaction identifier
     * @return true when recovery succeeds and the account sequence advances
     */
    public boolean retryFailed(String transactionId) {
        return processingService.retryFailed(transactionId);
    }

    /** Counts recorded outcomes by their current processing status. */
    public Map<TransactionStatus, Integer> summary() {
        Map<TransactionStatus, Integer> counts = new EnumMap<>(TransactionStatus.class);
        for (TransactionStatus status : TransactionStatus.values()) {
            counts.put(status, 0);
        }
        for (TransactionResult result : getResults()) {
            counts.put(result.getStatus(), counts.get(result.getStatus()) + 1);
        }
        return Map.copyOf(counts);
    }

    /** Provides the shared result-history API using the L2 naming convention. */
    public List<TransactionResult> results() {
        return getResults();
    }

    /** Returns successfully applied L2 ledger entries. */
    public List<LedgerEntry> ledger() {
        return processingService.getLedger();
    }

    /** Returns the current L2 account balances. */
    public Map<String, BigDecimal> balances() {
        return processingService.getBalances();
    }
}
