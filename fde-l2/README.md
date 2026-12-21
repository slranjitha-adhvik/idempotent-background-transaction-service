# FDE L2 — Production-aware transaction processor

This standalone Java 21 example adds sequence ordering, bounded transient retries and operator recovery, transaction lifecycle reporting, and explicit production trade-offs. State is in memory; it is not a production ledger.

## Run

From the repository root:

```sh
mkdir -p fde-l2/out
javac --release 21 -d fde-l2/out \
  common/src/main/java/com/example/transactions/common/model/TransactionRequest.java \
  common/src/main/java/com/example/transactions/common/model/TransactionStatus.java \
  common/src/main/java/com/example/transactions/common/model/TransactionResult.java \
  common/src/main/java/com/example/transactions/common/validation/TransactionValidator.java \
  common/src/main/java/com/example/transactions/common/service/TransactionProcessingPort.java \
  common/src/main/java/com/example/transactions/common/service/AbstractTransactionService.java \
  common/src/test/java/com/example/transactions/common/validation/TransactionValidatorTest.java \
  fde-l2/src/main/java/com/example/transactions/fdel2/model/LedgerEntry.java \
  fde-l2/src/main/java/com/example/transactions/fdel2/model/TransactionRecord.java \
  fde-l2/src/main/java/com/example/transactions/fdel2/service/TransactionProcessingService.java \
  fde-l2/src/main/java/com/example/transactions/fdel2/service/TransactionService.java \
  fde-l2/src/main/java/com/example/transactions/fdel2/cli/TransactionServiceApplication.java \
  fde-l2/src/test/java/com/example/transactions/fdel2/TransactionServiceTest.java
java -cp fde-l2/out com.example.transactions.fdel2.cli.TransactionServiceApplication fde-l2/sample-input.csv TXN-2005
java -cp fde-l2/out com.example.transactions.common.validation.TransactionValidatorTest
java -cp fde-l2/out com.example.transactions.fdel2.TransactionServiceTest
```

The CSV columns are `transactionId,requestId,accountId,transactionType,amount,currency,sequenceNumber`, in that order. The small CLI adapter accepts plain comma-separated cells (no quoted commas). The optional second argument simulates one transient failure for that transaction ID. The service API accepts a failure plan and can be called by another input adapter.

## REST API

FDE L2 also provides an optional Spring Boot HTTP adapter. It uses the same service and shared validation/idempotency logic as the CLI.

From the repository root, start the API with:

```sh
mvn -f fde-l2/pom.xml spring-boot:run
```

Submit a batch as JSON:

```sh
curl -X POST http://localhost:8080/api/v1/transactions/batch \
  -H 'Content-Type: application/json' \
  -d '{
    "transactions": [
      {
        "transactionId": "http-tx-1",
        "requestId": "http-req-1",
        "accountId": "ACC-1",
        "transactionType": "CREDIT",
        "amount": 100,
        "currency": "USD",
        "sequenceNumber": 1
      }
    ]
  }'
```

The JSON response contains `results` for this batch, cumulative `summary` counts, the current `ledger`, and account `balances`. Invalid transaction rows are represented with `FAILED` results; an empty batch is rejected with HTTP 400. The API state remains in memory and resets when the process restarts.

Run the Spring API/controller tests with:

```sh
mvn -f fde-l2/pom.xml test
```

## Design and trade-offs

- **POJOs:** Request, result, and status are shared from `common/.../model/`; L2-specific ledger and stored-transaction models remain under its `model/`.
- **Validation:** the shared `TransactionValidator` validates and normalizes raw fields before they enter either level's services. Its tests cover required identifiers, supported types, positive amounts, currency format, and positive sequence numbers.
- `REVERSAL` is accepted as a debit-style balance adjustment. Without an original transaction reference, this example cannot verify which transaction is being reversed; production reversal rules should require and validate that reference.
- **Services:** common `AbstractTransactionService` coordinates validation/idempotency through a processing port; L2 `TransactionProcessingService` handles ordering, retry, balance/ledger effects, and recovery.
- **Input/output:** `TransactionServiceApplication` reads CSV and writes one deterministic JSON report to stdout. The optional Spring `TransactionController` in `common` shares request handling; the L2 response factory adds ledger and balance data. Usage/input/output diagnostics use `Logger` separately, so they do not corrupt the CLI report.
- **Idempotency:** `transactionId` is the business idempotency key. A repeat with identical business fields is `DUPLICATE` and creates no ledger entry; reuse with changed fields fails. `requestId` cannot silently identify another transaction.
- **Ordering:** Sequences start at 1 independently per account. Future sequences remain `PENDING` until gaps arrive. The sample gives `TXN-2005` sequence 1 because `ACC-203` is a new account, allowing its simulated transient failure to exercise retry rather than remain pending behind four missing sequences. Conflicting transaction IDs at an already-reserved account sequence fail.
- **Retry and recovery:** Transient errors are retried up to `maxRetries` after the first attempt. Exhaustion leaves the sequence `FAILED` and blocks later work for that account. `retryFailed(transactionId)` allows an operator to retry the exhausted transient failure; successful recovery drains newly unblocked work. Permanent business failures consume their sequence without applying a ledger effect.
- **Consistency:** The balance is calculated before the in-memory balance and ledger are changed. This gives a single-process atomic decision, not durable transactional guarantees. Overdrafts fail without changing the balance.
- **Observability and data handling:** Each input gets a status, `summary()` counts outcomes, and logs include transaction ID/status/attempt but not account IDs, amounts, or currency. Invalid rows are isolated and do not stop the batch.
- **Tests:** Covers the sample acceptance scenario, out-of-order processing, sequence gaps, duplicate/conflicting replay, validation isolation, retry success/exhaustion/recovery, overdraft consistency, and request-ID reuse.

## Production hardening

Persist transaction state, sequence reservations, ledger/balance updates, and an outbox record in one database transaction. Enforce unique constraints on transaction ID, request ID, and `(accountId, sequenceNumber)`. Use a durable at-least-once queue, bounded exponential backoff with jitter, dead-letter/manual recovery, and per-account locking or compare-and-swap. Add structured logs, queue-age/retry/failure/gap metrics, tracing, access controls, retention policies, and alerts. External side effects need an outbox or their own idempotency contract.

AI may speed up scaffolding and test discovery, but generated code still needs review against business invariants and concurrency/durability requirements.
