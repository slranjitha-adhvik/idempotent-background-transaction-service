import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { TransactionApiService } from './transaction-api.service';
import { TransactionBatchResponse, TransactionDraft } from './transaction.models';

describe('TransactionApiService', () => {
  let service: TransactionApiService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TransactionApiService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTesting.verify());

  it('posts the batch to the transaction API and returns its response', () => {
    const transactions: TransactionDraft[] = [
      {
        transactionId: 'txn-001',
        requestId: 'req-001',
        accountId: 'account-001',
        transactionType: 'CREDIT',
        amount: '0.1234567890123456789',
        currency: 'USD',
        sequenceNumber: '1',
      },
    ];
    const response: TransactionBatchResponse = {
      results: [],
      summary: { PROCESSED: 1 },
      ledger: [],
      balances: { 'account-001': 0.12345678901234568 },
    };

    service.submitBatch(transactions).subscribe((result) => {
      expect(result).toEqual(response);
    });

    const request = httpTesting.expectOne('/api/v1/transactions/batch');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ transactions });
    request.flush(response);
  });
});
