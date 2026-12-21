package com.example.transactions.common.service;

import com.example.transactions.common.model.TransactionRequest;
import com.example.transactions.common.model.TransactionResult;
import java.util.List;

/** Adapter implemented by each assessment level's transaction processor. */
public interface TransactionProcessingPort {
    String validateSequence(TransactionRequest request);

    void enqueue(TransactionRequest request, TransactionResult result);

    void processAccounts(List<String> accountIds);
}
