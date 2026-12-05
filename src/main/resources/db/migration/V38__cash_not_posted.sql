-- Money dated before its account opened is counted in the opening balance, not posted. Kept so the opening date
-- can't later move earlier over it and lose it from the book.
CREATE TABLE cash_not_posted (
  source_type text NOT NULL,
  source_id bigint NOT NULL,
  account_id bigint NOT NULL REFERENCES cash_account(id) ON DELETE CASCADE,
  occurred_on date NOT NULL,
  PRIMARY KEY (source_type, source_id));
CREATE INDEX cash_not_posted_account_idx ON cash_not_posted (account_id, occurred_on);
