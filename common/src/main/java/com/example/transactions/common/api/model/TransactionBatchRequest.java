package com.example.transactions.common.api.model;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.Map;

/**
 * HTTP request containing transaction rows using the common validator's field names.
 *
 * @param transactions JSON rows to validate and process as one batch; numeric values retain
 *     decimal precision through the configured JSON mapper
 */
public record TransactionBatchRequest(
        @NotEmpty List<Map<String, Object>> transactions) {}
