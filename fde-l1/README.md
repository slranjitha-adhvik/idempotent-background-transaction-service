# FDE L1 — Scoped transaction processor

A small Java 21 in-memory example focused on a clear guided solution: validate records, process account sequences in order, and prevent duplicate balance updates. The shared status model includes `RETRY_PENDING` and `PROCESSING`; this L1 implementation does not simulate retries, which are demonstrated in L2.

## Run tests

From the repository root:

```sh
mkdir -p fde-l1/out
javac --release 21 -d fde-l1/out \
  common/src/main/java/com/example/transactions/common/model/TransactionRequest.java \
  common/src/main/java/com/example/transactions/common/model/TransactionResult.java \
  common/src/main/java/com/example/transactions/common/model/TransactionStatus.java \
  common/src/main/java/com/example/transactions/common/validation/TransactionValidator.java \
  common/src/main/java/com/example/transactions/common/service/TransactionProcessingPort.java \
  common/src/main/java/com/example/transactions/common/service/AbstractTransactionService.java \
  common/src/test/java/com/example/transactions/common/validation/TransactionValidatorTest.java \
  fde-l1/src/main/java/com/example/transactions/fdel1/service/TransactionProcessingService.java \
  fde-l1/src/main/java/com/example/transactions/fdel1/service/TransactionService.java \
  fde-l1/src/test/java/com/example/transactions/fdel1/TransactionServiceTest.java
java -cp fde-l1/out com.example.transactions.common.validation.TransactionValidatorTest
java -cp fde-l1/out com.example.transactions.fdel1.TransactionServiceTest
```

The sample CSV uses the common transaction fields and demonstrates out-of-order input plus a duplicate. L1 processing is in-memory and sequence numbers start at 1 per account. Invalid records fail independently. This is intentionally a scoped baseline, not a durable or concurrent service.

## L1 design

- **Shared POJOs:** `common/.../model/` provides `TransactionRequest`, `TransactionResult`, and `TransactionStatus` to both levels.
- **Services:** common `AbstractTransactionService` handles validation, idempotency, and batch ingestion; L1 `TransactionProcessingService` owns per-account ordering and balance effects.
- **Validation:** the common `TransactionValidator` validates and normalizes raw fields before they enter either processing flow. Its shared tests cover required identifiers, supported types, positive amounts, currency format, and positive sequence numbers.
- `REVERSAL` is accepted as a debit-style balance adjustment. Without an original transaction reference, this example cannot verify which transaction is being reversed; production reversal rules should require and validate that reference.
- `transactionId` is the idempotency key; matching replays are `DUPLICATE` and do not change balances.
- Sequence numbers are drained in order; missing sequence numbers remain `PENDING`.
- Input validation and overdraft checks prevent invalid ledger effects.
- Tests cover ordering, duplicate requests, and invalid-row isolation.

L1-specific services are grouped beneath `src/main/java/com/example/transactions/fdel1/`; shared POJOs and validation live in the repository-level `common/` source tree.
