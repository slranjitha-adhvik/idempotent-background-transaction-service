package com.example.transactions.fdel2.api;

import com.example.transactions.common.api.controller.TransactionBatchResponseFactory;
import com.example.transactions.fdel2.service.TransactionService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/** Boots the FDE L2 REST API and its in-memory transaction service. */
@SpringBootApplication(scanBasePackages = {
        "com.example.transactions.common.api.controller",
        "com.example.transactions.fdel2.api"
})
public class FdeL2ApiApplication {
    /** Starts the embedded HTTP server. */
    public static void main(String[] args) {
        SpringApplication.run(FdeL2ApiApplication.class, args);
    }

    /** Registers the L2 transaction service as a shared application bean. */
    @Bean
    TransactionService transactionService() {
        return new TransactionService();
    }

    /** Registers the L2-specific extension to the shared transaction API response. */
    @Bean
    TransactionBatchResponseFactory transactionBatchResponseFactory(
            TransactionService transactionService) {
        return new L2TransactionBatchResponseFactory(transactionService);
    }
}
