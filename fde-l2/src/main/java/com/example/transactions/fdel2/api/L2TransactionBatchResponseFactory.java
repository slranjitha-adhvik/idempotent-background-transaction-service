package com.example.transactions.fdel2.api;

import com.example.transactions.common.api.controller.TransactionBatchResponseFactory;
import com.example.transactions.common.api.model.TransactionBatchResponse;
import com.example.transactions.common.api.model.TransactionOutcome;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.fdel2.service.TransactionService;
import java.util.List;
import java.util.Map;

/** Adds L2 ledger and balance data to the shared transaction API response. */
public final class L2TransactionBatchResponseFactory
        implements TransactionBatchResponseFactory {
    private final TransactionService transactionService;

    /** Creates the L2 response factory using the configured L2 service. */
    public L2TransactionBatchResponseFactory(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /** Creates an L2 response while retaining the shared response contract. */
    @Override
    public TransactionBatchResponse create(
            List<TransactionOutcome> outcomes,
            Map<TransactionStatus, Integer> summary) {
        return new L2TransactionBatchResponse(
                outcomes,
                summary,
                transactionService.ledger(),
                transactionService.balances());
    }
}
