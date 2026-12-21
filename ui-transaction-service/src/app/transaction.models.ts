export type TransactionType = 'CREDIT' | 'DEBIT' | 'REVERSAL';

export interface TransactionDraft {
  transactionId: string;
  requestId: string;
  accountId: string;
  transactionType: TransactionType;
  amount: string;
  currency: string;
  sequenceNumber: string;
}

export interface TransactionOutcome {
  transactionId: string | null;
  requestId: string | null;
  status: string;
  attempts: number;
  error: string | null;
}

export interface LedgerEntry {
  transactionId: string;
  accountId: string;
  sequenceNumber: number;
  transactionType: string;
  amount: number;
  currency: string;
  balanceAfter: number;
}

export interface TransactionBatchResponse {
  results: TransactionOutcome[];
  summary: Record<string, number>;
  ledger: LedgerEntry[];
  balances: Record<string, number>;
}
