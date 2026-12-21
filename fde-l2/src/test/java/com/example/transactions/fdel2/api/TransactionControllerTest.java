package com.example.transactions.fdel2.api;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TransactionControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void processesBatchAndReturnsOutcomesAndCurrentState() throws Exception {
        mockMvc.perform(post("/api/v1/transactions/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactions": [
                                    {
                                      "transactionId": "http-tx-2",
                                      "requestId": "http-req-2",
                                      "accountId": "HTTP-ACC",
                                      "transactionType": "DEBIT",
                                      "amount": 4,
                                      "currency": "USD",
                                      "sequenceNumber": 2
                                    },
                                    {
                                      "transactionId": "http-tx-1",
                                      "requestId": "http-req-1",
                                      "accountId": "HTTP-ACC",
                                      "transactionType": "CREDIT",
                                      "amount": 10,
                                      "currency": "USD",
                                      "sequenceNumber": 1
                                    },
                                    {
                                      "transactionId": "http-tx-1",
                                      "requestId": "http-req-1",
                                      "accountId": "HTTP-ACC",
                                      "transactionType": "CREDIT",
                                      "amount": 10,
                                      "currency": "USD",
                                      "sequenceNumber": 1
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].status").value("PROCESSED"))
                .andExpect(jsonPath("$.results[1].status").value("PROCESSED"))
                .andExpect(jsonPath("$.results[2].status").value("DUPLICATE"))
                .andExpect(jsonPath("$.summary.PROCESSED").value(2))
                .andExpect(jsonPath("$.summary.DUPLICATE").value(1))
                .andExpect(jsonPath("$.ledger.length()").value(2))
                .andExpect(jsonPath("$.balances['HTTP-ACC']").value(6));
    }

    @Test
    void rejectsAnEmptyBatch() throws Exception {
        mockMvc.perform(post("/api/v1/transactions/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactions":[]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void preservesPrecisionForJsonDecimalAmounts() throws Exception {
        mockMvc.perform(post("/api/v1/transactions/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactions": [{
                                    "transactionId": "precision-tx",
                                    "requestId": "precision-req",
                                    "accountId": "PRECISION-ACC",
                                    "transactionType": "CREDIT",
                                    "amount": 0.12345678901234567890123456789,
                                    "currency": "USD",
                                    "sequenceNumber": 1
                                  }]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "\"PRECISION-ACC\":0.12345678901234567890123456789")));
    }
}
