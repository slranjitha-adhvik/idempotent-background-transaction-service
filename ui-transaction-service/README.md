# Transaction Console

Angular client for the FDE L2 Spring Boot transaction API.

## Run locally

Start the backend from the repository root:

```sh
mvn -f fde-l2/pom.xml spring-boot:run
```

In another terminal:

```sh
cd ui-transaction-service
npm start
```

Open [http://localhost:4200](http://localhost:4200). The Angular development server proxies `/api` requests to `http://localhost:8080`; no CORS changes are needed for local development.

The form submits to `POST /api/v1/transactions/batch`. Amounts are sent as strings to preserve decimal precision through the Spring API's `BigDecimal` conversion. Each response displays this batch's outcomes and the service's cumulative summary, balances, and ledger.

## Build and tests

```sh
npm run build
npm test -- --watch=false
```

For deployment, serve the built Angular application and configure the web server to proxy `/api` to the Spring Boot service.
