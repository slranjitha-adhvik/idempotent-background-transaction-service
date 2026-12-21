# Idempotent Background Transaction Service

Two standalone Java implementations of the same transaction-processing problem, separated by assessment level for clarity:

- [FDE L1](fde-l1/README.md): scoped baseline, basic validation, idempotency, ordered processing, and focused tests.
- [FDE L2](fde-l2/README.md): the more complete version with retry/recovery, reporting, and production-readiness trade-offs.

`common/` holds the shared request, result, and status POJOs, validation, idempotent batch orchestration, and the Spring batch API. API request/response models are in `common/api/model/`; the controller and response-factory contract are in `common/api/controller/`. The controller delegates level-specific response details to a response factory. Status is service-owned and exposed in the result model, rather than accepted from the caller. Each level keeps its own processing service, tests, sample input, and run instructions. The CLI examples can be compiled with the JDK alone; FDE L2 also includes an optional Spring Boot REST API that uses Maven.

`ui-transaction-service/` is an Angular client for the FDE L2 REST API. See its [README](ui-transaction-service/README.md) for local startup instructions.
