import { HttpErrorResponse } from '@angular/common/http';
import { CommonModule } from '@angular/common';
import { Component, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import {
  LedgerEntry,
  TransactionBatchResponse,
  TransactionDraft,
  TransactionOutcome,
} from './transaction.models';
import { TransactionApiService } from './transaction-api.service';

@Component({
  imports: [CommonModule, FormsModule],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly transactions = signal<TransactionDraft[]>([this.createDraft(1)]);
  protected readonly response = signal<TransactionBatchResponse | null>(null);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal('');

  private nextDraftId = 2;

  constructor(private readonly transactionApi: TransactionApiService) {}

  protected addTransaction(): void {
    this.transactions.update((rows) => [...rows, this.createDraft(this.nextDraftId++)]);
  }

  protected removeTransaction(index: number): void {
    this.transactions.update((rows) => rows.filter((_, rowIndex) => rowIndex !== index));
  }

  protected submitBatch(): void {
    if (this.submitting() || this.transactions().length === 0) {
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set('');
    this.transactionApi
      .submitBatch(this.transactions())
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (result) => this.response.set(result),
        error: (error: unknown) => this.errorMessage.set(this.describeError(error)),
      });
  }

  protected summaryEntries(): [string, number][] {
    return Object.entries(this.response()?.summary ?? {});
  }

  protected balanceEntries(result: TransactionBatchResponse): [string, number][] {
    return Object.entries(result.balances);
  }

  protected trackByTransaction(_: number, item: TransactionOutcome): string {
    return item.transactionId ?? item.requestId ?? String(_);
  }

  protected trackByLedger(_: number, item: LedgerEntry): string {
    return `${item.accountId}-${item.sequenceNumber}-${item.transactionId}`;
  }

  private createDraft(id: number): TransactionDraft {
    const suffix = String(id).padStart(3, '0');
    return {
      transactionId: `txn-${suffix}`,
      requestId: `req-${suffix}`,
      accountId: `account-${suffix}`,
      transactionType: 'CREDIT',
      amount: '100.00',
      currency: 'USD',
      sequenceNumber: '1',
    };
  }

  private describeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (typeof error.error === 'string' && error.error.trim()) {
        return error.error;
      }

      if (typeof error.error?.message === 'string') {
        return error.error.message;
      }

      return error.status
        ? `The transaction service returned HTTP ${error.status}.`
        : 'Could not reach the transaction service. Check that the API is running.';
    }

    return 'An unexpected error occurred while submitting the batch.';
  }
}
