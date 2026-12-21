package com.example.transactions.fdel1.service;

import com.example.transactions.common.service.AbstractTransactionService;
import com.example.transactions.common.validation.TransactionValidator;
import java.math.BigDecimal;
import java.util.Map;

/** Supplies the L1 balance API on top of shared validation and idempotency orchestration. */
public final class TransactionService extends AbstractTransactionService {
    private final TransactionProcessingService processingService;

    /** Creates the L1 service with its default in-memory processor. */
    public TransactionService() {
        this(new TransactionValidator(), new TransactionProcessingService());
    }

    /** Creates the L1 service with injected common validation and L1 processing components. */
    public TransactionService(
            TransactionValidator validator, TransactionProcessingService processingService) {
        super(validator, processingService);
        this.processingService = processingService;
    }

    /** Returns current L1 account balances. */
    public Map<String, BigDecimal> getBalances() {
        return processingService.getBalances();
    }
}
