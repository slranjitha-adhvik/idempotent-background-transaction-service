package com.example.transactions.common.api.model;

import com.example.transactions.common.model.TransactionStatus;
import java.util.List;
import java.util.Map;

/** Shared response contract implemented by each level's transaction API. */
public interface TransactionBatchResponse {
    /** Returns immutable outcomes for this request, in the same order as its input rows. */
    List<TransactionOutcome> results();

    /** Returns status counts across all results currently recorded by the service. */
    Map<TransactionStatus, Integer> summary();
}
