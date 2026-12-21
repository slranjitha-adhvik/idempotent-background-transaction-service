package com.example.transactions.fdel2.model;

import java.math.BigDecimal;

/**
 * Immutable record of a successfully applied balance change.
 *
 * @param transactionId business transaction that produced the ledger entry
 * @param accountId account affected by the transaction
 * @param sequenceNumber account-local sequence used to order the entry
 * @param transactionType applied transaction type
 * @param amount transaction amount
 * @param currency currency supplied with the transaction
 * @param balanceAfter account balance immediately after applying the entry
 */
public record LedgerEntry(
        String transactionId,
        String accountId,
        int sequenceNumber,
        String transactionType,
        BigDecimal amount,
        String currency,
        BigDecimal balanceAfter) {}
