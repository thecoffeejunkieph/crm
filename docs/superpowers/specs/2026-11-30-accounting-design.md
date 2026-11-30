# Accounting: expenses, cash accounts, P&L, cash flow

Date: 2026-11-30
Status: approved design, pending spec review

## Goal

Track what the business spends next to what it already sells, so that at month end the owners and the accountant get a Profit and Loss report and a cash flow report they can trust and hand over for BIR work. Success: an admin records the month's expenses (staff submit theirs for approval), verifies payments into the right bank/cash account, closes the month, and downloads a P&L and a cash flow statement whose per-account closing balances match the bank statements.

## Decisions

| Topic | Decision |
|---|---|
| Audience | Owners/managers and the accountant (numbers feed BIR filings), so figures are VAT-exclusive and expenses carry BIR details. |
| P&L basis | Accrual: revenue when invoiced, cost of goods with the invoice, expenses on their date. |
| Cash basis | Direct-method cash flow from real cash accounts with opening balances. |
| Bookkeeping model | No double-entry ledger. One `cash_movement` table records every peso in/out of an account; the P&L is computed on read from invoices, order lines, refunds, expenses and ad spend. A ledger/balance sheet can be layered on `cash_movement` later. |
| Expense detail | BIR-ready: payee + TIN, OR/invoice no., VAT treatment, input VAT, EWT and 2307. Only date, category, amount, account required. |
| Who records | Anyone. SALES/WAREHOUSE entries need ADMIN approval; ADMIN/ACCOUNTANT entries post directly. |
| New role | `ACCOUNTANT`: full accounting access, no sales/purchasing writes, 2FA required. |
| Structure | New Spring Modulith module `accounting`. It listens to events from `sales`, `purchasing`, `insights` and uses `files` (receipts), `notifications`, `audit`, `shared`. Nothing depends on it. |
| Corrections | Posted rows are never edited. Voids/deletes post a reversal dated the day they happen, and count in that day's month, so closed months never change. |

## Out of scope (v1)

Balance sheet and trial balance, double-entry journal, depreciation, payroll, VAT summary / 2550Q helper, purchases book with input VAT, register of issued 2307s, recurring expenses, bank reconciliation (ticking), budget vs actual, cash forecast, product/category margin report, stock write-offs as a P&L loss (adjustments carry no cost today), indirect-method "why profit ≠ cash" view, multi-currency.

## Data model (`V33__accounting.sql`)

Conventions as V30: identity bigint ids, `numeric(14,2)` money, `created_at`/`updated_at`/`version` on mutable tables. All dates are business dates in `SalesTime.MANILA`.

- `cash_account`: `name` (unique), `kind` in `CASH, BANK, E_WALLET`, `opening_balance` (default 0, may be negative), `opening_date`, `archived_at`. Opening balance and date can't change once the account has movements.
- `expense_category`: `name` (unique), `section` in `COST_OF_SALES, OPERATING, OTHER, ASSET_PURCHASE, TAX_REMITTANCE`, `archived_at`. Seeded: Rent, Salaries & wages, Utilities, Delivery & freight, Fuel & transport, Supplies, Bank charges, Professional fees, Taxes & licenses, Repairs & maintenance, Other (all `OPERATING`); Freight-in (`COST_OF_SALES`); Equipment (`ASSET_PURCHASE`); VAT payment, EWT remittance, Income tax (`TAX_REMITTANCE`).
- `expense`: `number` (unique, `EXP-` sequence like other documents), `spent_on`, `category_id`, `description`, `account_id` (required), `method` (`PaymentMethod` values), `supplier_id` (FK, nullable) or `payee_name` + `payee_tin`, `or_number`, `vat_treatment` in `VATABLE, NON_VAT, EXEMPT, ZERO_RATED`, `gross_amount > 0`, `net_amount`, `input_vat`, `ewt_pct` (0–100, default 0), `ewt_amount`, `cash_paid`, `form2307_key`, `status` in `PENDING, APPROVED, REJECTED, VOID`, `receipt_key`, `reject_reason`, `void_reason`, `voided_on`, `recorded_by`, `approved_by`, `approved_at`. The receipt and the 2307 are stored like payment proofs (`StorageService`, keys on the row), one of each per expense.
- `cash_transfer`: `from_account_id`, `to_account_id` (different), `amount > 0`, `transferred_on`, `reference`, `notes`, `voided_on`, `created_by`.
- `owner_entry`: `kind` in `CAPITAL_IN, DRAWING, LOAN_IN, LOAN_REPAYMENT, OTHER_INCOME`, `account_id`, `amount > 0`, `entry_date`, `notes`, `voided_on`, `created_by`.
- `cash_movement`: `account_id` (nullable = Unassigned), `occurred_on`, `direction` in `IN, OUT`, `amount > 0`, `activity` in `OPERATING, INVESTING, FINANCING, TRANSFER`, `line` (cash flow line, below), `source_type` in `CUSTOMER_PAYMENT, REFUND, SUPPLIER_PAYMENT, EXPENSE, AD_SPEND, TRANSFER, OWNER_ENTRY`, `source_id`, `description`, `reverses_id` (FK self, nullable), `reversed_by` (FK self, nullable), `created_by`, `created_at`. Partial unique index on (`source_type`, `source_id`, `direction`) where `reverses_id IS NULL AND reversed_by IS NULL`: one live posting per source and direction.
- `accounting_period`: `month` (first of month, unique), `closed_at`, `closed_by`, `reopened_at`, `reopened_by`, `reopen_reason`. A month is closed when a row exists with `closed_at` set and no later reopen.
- Constraint updates: `user_role.role` gains `ACCOUNTANT`; `Role` gains `ACCOUNTANT` (declared last). `document_counter` gains `EXPENSE`.
- `invoice` gains `cogs_amount numeric(14,2)` and `missing_cost_lines int` (default 0), set by `InvoiceService` on every issue and reissue from the order's lines at that moment; existing invoices are backfilled from their order's current lines (V35).
- Backfill (same migration): one `cash_movement` per existing VERIFIED payment (IN `cash_amount` on `received_on`), PAID refund (OUT on `paid_on`), supplier payment (OUT on `paid_on`) and ad spend row (OUT on the month's last day), all with `account_id` NULL.

No `account_id` columns are added to `payment`, `refund`, `supplier_payment` or `ad_spend`: the account travels on the event and lives only on `cash_movement`.

### Expense amounts (computed on save, stored)

- `VATABLE`: `net_amount = gross / 1.12` (2 dp, HALF_UP), `input_vat = gross − net`.
- `NON_VAT`, `EXEMPT`, `ZERO_RATED`: `net_amount = gross`, `input_vat = 0`.
- `ewt_amount = net_amount × ewt_pct / 100` (2 dp, HALF_UP); `cash_paid = gross − ewt_amount`.
- The P&L uses `net_amount`; the cash movement uses `cash_paid`. The withheld EWT leaves cash later as a `TAX_REMITTANCE` expense.

### Cash flow lines and activities

| Source | Direction | Activity | Line |
|---|---|---|---|
| Customer payment | IN | OPERATING | `CUSTOMER_RECEIPTS` |
| Refund | OUT | OPERATING | `REFUNDS` |
| Supplier payment | OUT | OPERATING | `SUPPLIER_PAYMENTS` |
| Expense, section COST_OF_SALES / OPERATING / OTHER | OUT | OPERATING | `EXPENSES` |
| Expense, section TAX_REMITTANCE | OUT | OPERATING | `TAXES` |
| Expense, section ASSET_PURCHASE | OUT | INVESTING | `ASSET_PURCHASES` |
| Ad spend | OUT | OPERATING | `ADVERTISING` |
| Owner OTHER_INCOME | IN | OPERATING | `OTHER_INCOME` |
| Owner CAPITAL_IN / DRAWING | IN / OUT | FINANCING | `OWNER_CAPITAL` / `OWNER_DRAWINGS` |
| Owner LOAN_IN / LOAN_REPAYMENT | IN / OUT | FINANCING | `LOANS_IN` / `LOAN_REPAYMENTS` |
| Transfer | OUT from + IN to | TRANSFER | `TRANSFER` |

## Posting

`accounting` owns a single `CashPosting` service. Listeners are plain synchronous `@EventListener`s, so the movement is written in the source's transaction; if posting throws, the source action rolls back and the user sees the error.

| Trigger | Event | Account from | Posts |
|---|---|---|---|
| Admin verifies a customer payment, or records one (admin records are verified at once) | `PaymentVerified` gains `accountId`, `cashAmount`, `receivedOn`, `orderNumber` | Verify dialog / admin payment form (required) | IN `cashAmount` on `receivedOn` |
| Refund paid | `RefundPaid` gains `accountId`, `paidOn` | Payout form (required) | OUT `amount` on `paidOn` |
| Supplier payment recorded | new `SupplierPaymentRecorded(paymentId, supplierId, accountId, amount, paidOn)` | Payment form (required) | OUT on `paidOn` |
| Supplier payment deleted | new `SupplierPaymentDeleted(paymentId)` | n/a | reversal dated today |
| Ad spend saved/changed | new `AdSpendSaved(adSpendId, month, sourceName, amount, accountId)` | Ad spend form (required when amount > 0) | reverse the live posting (if any), then post OUT on month's last day when amount > 0 |
| Ad spend cleared | new `AdSpendCleared(adSpendId, month)` | n/a | reversal dated today |
| Expense approved (or saved by ADMIN/ACCOUNTANT) | internal | Expense form | OUT `cash_paid` on `spent_on` |
| Expense voided | internal | n/a | reversal dated today |
| Transfer / owner entry saved | internal | Form | per table above |
| Transfer / owner entry voided | internal | n/a | reversal(s) dated today |

The customer's withholding on a payment (`withholdingAmount`) is not cash and is not posted.

Validation in `CashPosting` (each a `DomainException` with a field error):

- Account exists and is not archived; `occurred_on >= account.opening_date`.
- `occurred_on` is not in a closed month. This blocks backdated new entries only; reversals are dated today.
- A source posts once per direction (unique index backs this up).

Reassigning Unassigned: ADMIN/ACCOUNTANT select movements with `account_id IS NULL` dated in open months and set one account. Only `account_id` changes; audited.

## Expense lifecycle

- SALES/WAREHOUSE save → `PENDING`, admins notified (`NotificationType.EXPENSE_SUBMITTED`). The recorder and admins may edit it, and the recorder may delete it, while pending.
- Approval happens on the Expenses page (`approve` / `reject` endpoints), not through the `approvals` module, so that a closed month can refuse the approval in the same request.
- ADMIN approves → `APPROVED`, posted. Approval is refused if `spent_on` is in a closed month (edit the date first). ADMIN rejects with reason → `REJECTED`, recorder notified (`EXPENSE_REJECTED`), nothing posted.
- ADMIN/ACCOUNTANT save → `APPROVED` and posted immediately.
- `APPROVED` → `VOID` (ADMIN/ACCOUNTANT, reason required): reversal dated today; P&L counts the void in today's month.
- Approved expenses are never edited; void and re-enter.

## Month close

- ADMIN/ACCOUNTANT close a month. Refused while any `PENDING` expense is dated in it, and refused unless the month has ended (Manila time).
- Only ADMIN reopens, with a reason; audited.
- Closed months refuse new postings dated in them: payment verification, refund payout, supplier payment, ad spend, expenses, transfers, owner entries, reassignment. Setting an ad spend to zero or clearing it is refused in a closed month too (the P&L reads ad spend directly), and a category's section is locked once any non-`PENDING` expense uses it (renaming stays allowed).

## Reports

All amounts VAT-exclusive where VAT applies. Months are Manila calendar months.

### P&L (`GET /api/accounting/reports/pnl?month=YYYY-MM`)

Columns: this month, last month, change, year to date.

- **Sales**: Σ (`vatable_sales + vat_exempt_sales + zero_rated_sales`) of invoices issued in the month (all statuses), minus the same for invoices voided in the month. A same-month issue and void cancel out. Shipping fees are already inside these figures.
- **Less returns & allowances**: refunds paid in the month that have an `invoice_id`, ex-VAT. `MONEY_ONLY`: `amount`, ÷ 1.12 when `memo_tax_class = 'VATABLE'` and the cited invoice has `vat > 0`. `GOODS_RETURN`: Σ `refund_line.amount`, each ÷ 1.12 when its order line's `tax_class = 'VATABLE'` and the cited invoice has `vat > 0` (an exempt or zero-rated customer's invoice has no VAT to take out). Refunds without an invoice (money back on an order never invoiced) are cash only and do not touch the P&L.
- **Net revenue** = Sales − returns.
- **Cost of goods sold**: Σ `invoice.cogs_amount` of invoices issued in the month, minus the same for invoices voided in the month, minus Σ `unit_cost × qty` of `RESTOCK` refund lines paid in the month. `DAMAGED` returns keep their cost. Cost is frozen on the invoice at issue (`cogs_amount` = Σ `unit_cost × qty` of the order's lines with a cost, `missing_cost_lines` = lines without), so revising an order never changes an earlier month.
- **Cost of sales expenses**: approved `COST_OF_SALES` expenses by `spent_on`, net of VAT, minus those voided in the month.
- **Gross profit** = Net revenue − COGS − cost of sales expenses; **gross margin %**.
- **Operating expenses**: one line per `OPERATING` category (same rule), plus **Advertising** = ad spend for the month.
- **Operating income** = Gross profit − operating expenses.
- **Other income**: owner `OTHER_INCOME` entries in the month (minus voided). **Other expenses**: `OTHER` categories.
- **Net income before tax** = Operating income + other income − other expenses.
- `ASSET_PURCHASE` and `TAX_REMITTANCE` expenses are excluded.
- Warnings: count of invoiced lines with null `unit_cost` (Σ `missing_cost_lines` of invoices issued in the month and not voided in it; excluded from COGS), count of `PENDING` expenses dated in the month, "month not closed".

### Cash flow (`GET /api/accounting/reports/cash-flow?from=&to=`)

- Opening cash = Σ over accounts of `opening_balance` (if `opening_date <= to`; an account opened inside the range shows its opening balance under opening cash) + movements dated before `from`, plus the Unassigned movements before `from`.
- Operating, investing, financing sections, one row per `line`, IN positive and OUT negative, from movements in the range. `TRANSFER` rows are excluded from the sections.
- Net change in cash; closing cash = opening + net change.
- Per-account table: opening, in, out, transfers in, transfers out, closing; includes an Unassigned row. Σ closing = closing cash.

### Account statement (`GET /api/accounting/accounts/{id}/statement?from=&to=`; `id = unassigned` allowed)

Opening balance, then movements in date order: date, description, source link (type + id), in, out, running balance; closing balance.

### Shared

- CSV export for each report at the same path with `.csv` (as `/api/reports/missing-2307.csv`).
- Every report response carries `closed: true` when every month in the range is closed; the UI shows a "Closed" badge.

## API (all under `/api/accounting`)

`expenses` (CRUD, `approve`, `reject`, `void`; SALES/WAREHOUSE see only their own), `expenses/{id}/receipt` and `expenses/{id}/form-2307` (multipart), `categories`, `accounts` (CRUD, archive, balances), `accounts/{id}/statement`, `movements/assign` (reassign Unassigned), `transfers` (create, void), `owner-entries` (create, void), `periods` (list, close, reopen), `reports/pnl`, `reports/cash-flow`. Account pickers read `GET /api/accounting/account-options` (active accounts; all staff roles, since every expense names its account).

Existing request DTOs gain `accountId`: payment verify (new `VerifyPaymentRequest`), `PaymentRequest` (required when an admin records), refund payout, supplier payment, ad spend (required when amount > 0).

## Roles

| Action | SALES / WAREHOUSE | ACCOUNTANT | ADMIN |
|---|---|---|---|
| Record expense, attach receipt | yes → PENDING | yes → APPROVED | yes → APPROVED |
| See expenses | own only | all | all |
| Approve / reject expense | no | no | yes |
| Void expense | no | yes | yes |
| Accounts, categories, transfers, owner entries | no | yes | yes |
| Reports and CSV | no | yes | yes |
| Reassign Unassigned movements | no | yes | yes |
| Close month | no | yes | yes |
| Reopen month | no | no | yes |

- `SecurityConfig`: `/api/accounting/**` limited to ADMIN/ACCOUNTANT except `expenses`, `expenses/**`, `categories` (GET) and `account-options`, which all staff roles reach (service enforces own-only and status rules). ACCOUNTANT otherwise reaches only `/api/me/**`, `/api/notifications/**` and `GET /api/supplier-options`.
- User admin rejects ACCOUNTANT combined with SALES or WAREHOUSE (as it rejects SALES with WAREHOUSE). ADMIN + ACCOUNTANT is allowed.
- `LoginService`: 2FA enrolment is enforced for ACCOUNTANT as for ADMIN.
- The accountant gets no sales/purchasing access; source links in statements open only for roles that already see that source.

## Frontend (crm-dashboard-ui)

New **Accounting** nav section (ADMIN, ACCOUNTANT; SALES/WAREHOUSE see only **My expenses**):

- **Expenses**: list with month, category, status, account filters; form with gross amount + VAT treatment → live net, input VAT, EWT, cash paid; supplier picker or free payee + TIN; receipt and 2307 upload.
- **Accounts**: balances; account statement with date range; Unassigned with multi-select reassign; record transfer and owner entry dialogs.
- **Reports**: P&L (month picker) and Cash flow (range picker), Closed badge, CSV download.
- **Periods**: months with status, close and reopen (reason).
- **Settings → Expense categories**.
- Account picker added to: payment verify dialog, refund payout form, supplier payment form, ad spend form.

## Testing

Backend ITs on Testcontainers, following `PaymentsIT` / `RefundsIT`:

- `CashPostingIT`: each source posts exactly once; supplier payment delete, expense/transfer/owner-entry void and ad spend edit write reversals dated today; closed month refuses a backdated source and rolls the source back; archived account and pre-opening date rejected.
- `ProfitAndLossIT`: fixture month with known numbers covering invoices issued and voided across months, returns (restock vs damaged), missing unit cost, each expense section, ad spend, other income; YTD and last month columns.
- `CashFlowIT`: closing = opening + in − out; Σ account closings = total; transfers change no total; Unassigned row.
- `ExpenseApprovalIT`: pending → approve/reject, own-only visibility, approval refused in a closed month, close refused with pending expenses.
- `AccountingSecurityIT`: every row of the roles table, ACCOUNTANT 2FA enforcement.
- Backfill: existing payments/refunds/supplier payments/ad spend appear as Unassigned with matching totals.
- One plain unit test for the expense VAT/EWT arithmetic.
- Regenerate the OpenAPI snapshot, run `npm run gen:api`, typecheck the frontend. `ModularityTest` is red on the baseline; compare against it.

## Delivery

`feature/accounting` branch in a worktree in both repos. After implementation, run `graphify update .` and refresh the Obsidian export in each.
