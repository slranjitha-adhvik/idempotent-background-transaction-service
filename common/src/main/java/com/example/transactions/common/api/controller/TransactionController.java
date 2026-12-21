package com.example.transactions.common.api.controller;

import com.example.transactions.common.api.model.TransactionBatchRequest;
import com.example.transactions.common.api.model.TransactionBatchResponse;
import com.example.transactions.common.api.model.TransactionOutcome;
import com.example.transactions.common.model.TransactionResult;
import com.example.transactions.common.model.TransactionStatus;
import com.example.transactions.common.service.AbstractTransactionService;
import jakarta.validation.Valid;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Shared Spring endpoint for transaction batches.
 *
 * <p>Each application supplies its level-specific transaction service and response factory.
 */
@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {
    private final AbstractTransactionService transactionService;
    private final TransactionBatchResponseFactory responseFactory;

    /** Creates the controller using the level's service and response factory. */
    public TransactionController(
            AbstractTransactionService transactionService,
            TransactionBatchResponseFactory responseFactory) {
        this.transactionService = transactionService;
        this.responseFactory = responseFactory;
    }

    /**
     * Converts and processes submitted rows, then builds a level-specific response.
     * Invalid rows receive individual failure outcomes; they do not stop the rest of the batch.
     * Batch calls are serialized so the response reflects one consistent state snapshot.
     *
     * @param request body containing the transaction rows
     * @return outcomes for this batch and level-specific report data
     */
    @PostMapping("/batch")
    public synchronized TransactionBatchResponse processBatch(
            @Valid @RequestBody TransactionBatchRequest request) {
        List<Map<String, String>> rows = request.transactions().stream()
                .map(this::toTransactionFields)
                .toList();
        List<TransactionOutcome> outcomes = transactionService.processBatch(rows).stream()
                .map(TransactionOutcome::from)
                .toList();
        return responseFactory.create(outcomes, summarizeResults());
    }

    /** Counts all recorded results by their current status, including earlier batches. */
    private Map<TransactionStatus, Integer> summarizeResults() {
        Map<TransactionStatus, Integer> counts = new EnumMap<>(TransactionStatus.class);
        for (TransactionStatus status : TransactionStatus.values()) {
            counts.put(status, 0);
        }
        for (TransactionResult result : transactionService.getResults()) {
            counts.put(result.getStatus(), counts.get(result.getStatus()) + 1);
        }
        return Map.copyOf(counts);
    }

    /**
     * Converts JSON values to the common validator's string-field format.
     *
     * @param input one JSON transaction row, or {@code null}
     * @return validator input with null and malformed values preserved for validation
     */
    private Map<String, String> toTransactionFields(Map<String, Object> input) {
        if (input == null) {
            return null;
        }

        Map<String, String> fields = new LinkedHashMap<>();
        input.forEach((key, value) ->
                fields.put(key, value == null ? null : value.toString()));
        return fields;
    }
}
