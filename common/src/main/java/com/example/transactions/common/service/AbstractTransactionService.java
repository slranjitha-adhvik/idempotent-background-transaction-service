package com.example.transactions.common.service;

import com.example.transactions.common.model.TransactionRequest;
import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.common.validation.TransactionValidator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.logging.Logger;

/** Shares validation, idempotency, and batch orchestration between FDE levels. */
public abstract class AbstractTransactionService {
    private static final Logger LOGGER =
            Logger.getLogger(AbstractTransactionService.class.getName());

    private final TransactionValidator validator;
    private final TransactionProcessingPort processingPort;
    private final Map<String, TransactionRequest> requestsByTransactionId = new HashMap<>();
    private final Map<String, String> transactionIdByRequestId = new HashMap<>();
    private final List<TransactionResult> results = new ArrayList<>();

    protected AbstractTransactionService(
            TransactionValidator validator, TransactionProcessingPort processingPort) {
        this.validator = validator;
        this.processingPort = processingPort;
    }

    /**
     * Validates rows, handles duplicate/conflicting IDs, and submits accepted work by account.
     *
     * @param rows raw transaction fields keyed by the documented input names
     * @return results for this batch in input order
     */
    public final List<TransactionResult> processBatch(List<Map<String, String>> rows) {
        List<TransactionResult> batchResults = new ArrayList<>();
        TreeSet<String> touchedAccounts = new TreeSet<>();

        for (Map<String, String> raw : rows) {
            String transactionId = raw == null ? null : raw.get("transactionId");
            String requestId = raw == null ? null : raw.get("requestId");
            TransactionRequest request;
            try {
                request = validator.validate(raw);
            } catch (IllegalArgumentException error) {
                addResult(new TransactionResult(
                        transactionId, requestId, TransactionStatus.FAILED, error.getMessage()),
                        batchResults);
                LOGGER.warning("transaction_rejected transaction_id=" + transactionId
                        + " error=" + error.getMessage());
                continue;
            }

            if (handleDuplicateOrConflict(request, batchResults)) {
                continue;
            }

            String sequenceError = processingPort.validateSequence(request);
            if (sequenceError != null) {
                addResult(new TransactionResult(
                        request.getTransactionId(), request.getRequestId(),
                        TransactionStatus.FAILED, sequenceError), batchResults);
                LOGGER.warning("transaction_rejected transaction_id=" + request.getTransactionId()
                        + " error=" + sequenceError);
                continue;
            }

            TransactionResult result = addResult(
                    new TransactionResult(
                            request.getTransactionId(), request.getRequestId(),
                            TransactionStatus.RECEIVED, null),
                    batchResults);
            requestsByTransactionId.put(request.getTransactionId(), request);
            transactionIdByRequestId.put(request.getRequestId(), request.getTransactionId());
            processingPort.enqueue(request, result);
            touchedAccounts.add(request.getAccountId());
        }

        processingPort.processAccounts(List.copyOf(touchedAccounts));
        return List.copyOf(batchResults);
    }

    /** Returns an immutable snapshot of outcomes recorded across all batches. */
    public final List<TransactionResult> getResults() {
        return List.copyOf(results);
    }

    private boolean handleDuplicateOrConflict(
            TransactionRequest request, List<TransactionResult> batchResults) {
        String requestOwner = transactionIdByRequestId.get(request.getRequestId());
        if (requestOwner != null) {
            TransactionRequest original = requestsByTransactionId.get(requestOwner);
            if (!requestOwner.equals(request.getTransactionId())
                    || !original.hasSameBusinessFields(request)) {
                addResult(new TransactionResult(
                        request.getTransactionId(), request.getRequestId(),
                        TransactionStatus.FAILED,
                        "requestId or transactionId was reused with different business fields"),
                        batchResults);
                LOGGER.warning("transaction_conflict transaction_id="
                        + request.getTransactionId());
            } else {
                addResult(new TransactionResult(
                        request.getTransactionId(), request.getRequestId(),
                        TransactionStatus.DUPLICATE, null), batchResults);
                LOGGER.info("transaction_duplicate transaction_id="
                        + request.getTransactionId());
            }
            return true;
        }

        TransactionRequest original = requestsByTransactionId.get(request.getTransactionId());
        if (original == null) {
            return false;
        }
        if (!original.hasSameBusinessFields(request)) {
            addResult(new TransactionResult(
                    request.getTransactionId(), request.getRequestId(),
                    TransactionStatus.FAILED,
                    "transactionId was reused with different business fields"), batchResults);
            LOGGER.warning("transaction_conflict transaction_id=" + request.getTransactionId());
        } else {
            transactionIdByRequestId.put(request.getRequestId(), request.getTransactionId());
            addResult(new TransactionResult(
                    request.getTransactionId(), request.getRequestId(),
                    TransactionStatus.DUPLICATE, null), batchResults);
            LOGGER.info("transaction_duplicate transaction_id=" + request.getTransactionId());
        }
        return true;
    }

    private TransactionResult addResult(
            TransactionResult result, List<TransactionResult> batchResults) {
        results.add(result);
        batchResults.add(result);
        return result;
    }
}
