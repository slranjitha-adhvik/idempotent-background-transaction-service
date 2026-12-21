package com.example.transactions.fdel2.api;

import com.example.transactions.common.api.model.TransactionBatchResponse;
import com.example.transactions.common.api.model.TransactionOutcome;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.fdel2.model.LedgerEntry;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** HTTP response with batch outcomes and a snapshot of the L2 processing state. */
public record L2TransactionBatchResponse(
        List<TransactionOutcome> results,
        Map<TransactionStatus, Integer> summary,
        List<LedgerEntry> ledger,
        Map<String, BigDecimal> balances) implements TransactionBatchResponse {}
