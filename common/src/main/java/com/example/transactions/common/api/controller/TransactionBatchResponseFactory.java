package com.example.transactions.common.api.controller;

import com.example.transactions.common.api.model.TransactionBatchResponse;
import com.example.transactions.common.api.model.TransactionOutcome;
import com.example.transactions.common.model.TransactionStatus;
import java.util.List;
import java.util.Map;

/** Builds each FDE level's response from shared outcomes and cumulative status counts. */
public interface TransactionBatchResponseFactory {
    /**
     * Creates the response returned after the shared controller processes a batch.
     *
     * @param outcomes immutable outcomes for the submitted batch, in input order
     * @param summary cumulative status counts across the service's recorded history
     * @return the shared response contract, optionally extended with level-specific data
     */
    TransactionBatchResponse create(
            List<TransactionOutcome> outcomes,
            Map<TransactionStatus, Integer> summary);
}
