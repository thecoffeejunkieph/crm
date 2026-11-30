-- Accounting: cash accounts, expenses, transfers, owner entries, the cash ledger and month close
-- (spec 2026-11-30-accounting-design).
CREATE TABLE cash_account (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name text NOT NULL UNIQUE,
  kind text NOT NULL CHECK (kind IN ('CASH','BANK','E_WALLET')),
  opening_balance numeric(14,2) NOT NULL DEFAULT 0,
  opening_date date NOT NULL,
  archived_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  version bigint NOT NULL DEFAULT 0);

CREATE TABLE expense_category (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name text NOT NULL UNIQUE,
  section text NOT NULL CHECK (section IN ('COST_OF_SALES','OPERATING','OTHER','ASSET_PURCHASE','TAX_REMITTANCE')),
  archived_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  version bigint NOT NULL DEFAULT 0);

INSERT INTO expense_category (name, section) VALUES
  ('Rent','OPERATING'), ('Salaries & wages','OPERATING'), ('Utilities','OPERATING'),
  ('Delivery & freight','OPERATING'), ('Fuel & transport','OPERATING'), ('Supplies','OPERATING'),
  ('Bank charges','OPERATING'), ('Professional fees','OPERATING'), ('Taxes & licenses','OPERATING'),
  ('Repairs & maintenance','OPERATING'), ('Other','OPERATING'),
  ('Freight-in','COST_OF_SALES'), ('Equipment','ASSET_PURCHASE'),
  ('VAT payment','TAX_REMITTANCE'), ('EWT remittance','TAX_REMITTANCE'), ('Income tax','TAX_REMITTANCE');

CREATE TABLE expense (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  number text NOT NULL UNIQUE,
  spent_on date NOT NULL,
  category_id bigint NOT NULL REFERENCES expense_category(id),
  description text NOT NULL,
  account_id bigint NOT NULL REFERENCES cash_account(id),
  method text NOT NULL CHECK (method IN ('CASH','BANK_TRANSFER','CHECK','GCASH','CARD','OTHER')),
  supplier_id bigint REFERENCES supplier(id),
  payee_name text, payee_tin text,
  or_number text,
  vat_treatment text NOT NULL CHECK (vat_treatment IN ('VATABLE','NON_VAT','EXEMPT','ZERO_RATED')),
  gross_amount numeric(14,2) NOT NULL CHECK (gross_amount > 0),
  net_amount numeric(14,2) NOT NULL,
  input_vat numeric(14,2) NOT NULL DEFAULT 0,
  ewt_pct numeric(5,2) NOT NULL DEFAULT 0 CHECK (ewt_pct BETWEEN 0 AND 100),
  ewt_amount numeric(14,2) NOT NULL DEFAULT 0,
  cash_paid numeric(14,2) NOT NULL,
  form2307_key text,
  status text NOT NULL CHECK (status IN ('PENDING','APPROVED','REJECTED','VOID')),
  receipt_key text,
  reject_reason text, void_reason text, voided_on date,
  recorded_by bigint REFERENCES app_user(id),
  approved_by bigint REFERENCES app_user(id),
  approved_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  version bigint NOT NULL DEFAULT 0);
CREATE INDEX expense_spent_on_idx ON expense (spent_on);
CREATE INDEX expense_category_idx ON expense (category_id);
CREATE INDEX expense_status_idx ON expense (status);

CREATE TABLE cash_transfer (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  from_account_id bigint NOT NULL REFERENCES cash_account(id),
  to_account_id bigint NOT NULL REFERENCES cash_account(id),
  amount numeric(14,2) NOT NULL CHECK (amount > 0),
  transferred_on date NOT NULL,
  reference text, notes text,
  voided_on date,
  created_by bigint REFERENCES app_user(id),
  created_at timestamptz NOT NULL DEFAULT now(),
  CHECK (from_account_id <> to_account_id));

CREATE TABLE owner_entry (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  kind text NOT NULL CHECK (kind IN ('CAPITAL_IN','DRAWING','LOAN_IN','LOAN_REPAYMENT','OTHER_INCOME')),
  account_id bigint NOT NULL REFERENCES cash_account(id),
  amount numeric(14,2) NOT NULL CHECK (amount > 0),
  entry_date date NOT NULL,
  notes text,
  voided_on date,
  created_by bigint REFERENCES app_user(id),
  created_at timestamptz NOT NULL DEFAULT now());

CREATE TABLE cash_movement (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  account_id bigint REFERENCES cash_account(id),
  occurred_on date NOT NULL,
  direction text NOT NULL CHECK (direction IN ('IN','OUT')),
  amount numeric(14,2) NOT NULL CHECK (amount > 0),
  activity text NOT NULL CHECK (activity IN ('OPERATING','INVESTING','FINANCING','TRANSFER')),
  line text NOT NULL,
  source_type text NOT NULL CHECK (source_type IN
    ('CUSTOMER_PAYMENT','REFUND','SUPPLIER_PAYMENT','EXPENSE','AD_SPEND','TRANSFER','OWNER_ENTRY')),
  source_id bigint NOT NULL,
  description text,
  reverses_id bigint REFERENCES cash_movement(id),
  reversed_by bigint REFERENCES cash_movement(id),
  created_by bigint REFERENCES app_user(id),
  created_at timestamptz NOT NULL DEFAULT now());
-- One live posting per source and direction.
CREATE UNIQUE INDEX cash_movement_live_uq ON cash_movement (source_type, source_id, direction)
  WHERE reverses_id IS NULL AND reversed_by IS NULL;
CREATE INDEX cash_movement_account_date_idx ON cash_movement (account_id, occurred_on);

CREATE TABLE accounting_period (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  month date NOT NULL UNIQUE CHECK (extract(day FROM month) = 1),
  closed_at timestamptz,
  closed_by bigint REFERENCES app_user(id),
  reopened_at timestamptz,
  reopened_by bigint REFERENCES app_user(id),
  reopen_reason text);

INSERT INTO document_counter VALUES ('EXPENSE', 1);

ALTER TABLE user_role DROP CONSTRAINT user_role_role_check,
  ADD CONSTRAINT user_role_role_check CHECK (role IN ('ADMIN','SALES','WAREHOUSE','ACCOUNTANT'));
