import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { TransactionBatchResponse, TransactionDraft } from './transaction.models';

@Injectable({ providedIn: 'root' })
export class TransactionApiService {
  private readonly http = inject(HttpClient);

  submitBatch(transactions: TransactionDraft[]): Observable<TransactionBatchResponse> {
    return this.http.post<TransactionBatchResponse>('/api/v1/transactions/batch', {
      transactions,
    });
  }
}
