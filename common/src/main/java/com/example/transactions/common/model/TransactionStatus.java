package com.example.transactions.common.model;

/** Lifecycle states returned by transaction processing; status is owned by the service. */
public enum TransactionStatus {
    /** Accepted by the service but not yet started. */
    RECEIVED,
    /** Currently being applied. */
    PROCESSING,
    /** Applied successfully. */
    PROCESSED,
    /** Recognized replay that did not apply another business effect. */
    DUPLICATE,
    /** Rejected or exhausted processing without a successful effect. */
    FAILED,
    /** Waiting for an automatic retry after a transient failure. */
    RETRY_PENDING,
    /** Waiting for an earlier account sequence to be processed. */
    PENDING
}
