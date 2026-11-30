# Accounting Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Expenses, cash accounts and a monthly P&L and cash flow statement inside the CRM, as specified.

**Architecture:** New Spring Modulith module `ph.thecoffeejunkie.crm.accounting`. One `cash_movement` table holds every peso in or out of an account, written by a single `CashPosting` service from synchronous event listeners in the source's transaction. The P&L is computed on read with JDBC over invoices, order lines, refunds, expenses and ad spend (the way `insights/InsightsQueries` already does). The frontend adds an `accounting` feature folder and account pickers in four existing forms.

**Tech Stack:** Spring Boot, Spring Modulith, JPA + `NamedParameterJdbcTemplate`, Flyway, Postgres 17, Testcontainers ITs (`@IntegrationTest`); React + Vite + TanStack Query + Vitest; OpenAPI → `openapi-typescript`.

**Spec:** `docs/superpowers/specs/2026-11-30-accounting-design.md` (this worktree). Read it before every task: it holds the formulas and the role table that this plan refers to.

## Global Constraints

- Backend worktree: `C:/Users/The Coffee Junkie/Documents/Codes/crm/crm-accounting` on `feature/accounting`. Frontend worktree: `C:/Users/The Coffee Junkie/Documents/Codes/crm-dashboard-ui-accounting` on `feature/accounting` (created in Task 12). Never touch the main checkouts: they hold the user's uncommitted work.
- Gradle from Claude's shell: prefix every run with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:/Users/Public/gtmp` and pass `--no-daemon`. Example: `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:/Users/Public/gtmp ./gradlew --no-daemon test --tests '*CashPostingIT'`.
- Orient with `graphify query/explain` run from `C:/Users/The Coffee Junkie/Documents/Codes/crm/crm` (the worktree has no `graph.json`) before reading raw source.
- Money columns `numeric(14,2)`, rounding `HALF_UP` to 2 dp. VAT divisor `1.12`.
- Business dates are Manila dates (`SalesTime.MANILA`, `SalesTime.today(clock)`); months are `YearMonth`.
- Errors: `DomainException` with `ErrorCode.VALIDATION_FAILED` and `Map.of("errors", List.of(Map.of("field", f, "message", m)))`, as `SupplierService.addPayment` does; wrong state → `ErrorCode.INVALID_STATE`; missing → `ErrorCode.NOT_FOUND`.
- Every write is audited with `AuditLog.record(...)`; add `AuditAction` values as needed (no DB constraint on actions or notification types).
- Tests share one Postgres. Tag every row a test creates (the `inv.tag` pattern from `InventoryFixture`) and delete it in `@AfterEach`. Report tests seed into months of **2001** (one month per test) so other tests' data cannot leak into the totals.
- `ModularityTest` is already red on the baseline (approvals/notifications and fulfilment/inventory/sales cycles). After each backend task, confirm it lists no cycle involving `accounting`.
- `accounting` may depend on `sales`, `purchasing`, `insights` (their public event records only), `files`, `notifications`, `audit`, `shared`, `identity` (`Users`). Nothing may depend on `accounting`.

## Review Focus

1. **Double posting.** A double-clicked verify or a retried request must not post twice → unique index + `CashPosting` check; test `postingTheSameSourceTwiceIsRefused` (Task 3).
2. **Rounding on small VATABLE expenses with EWT.** Gross 100.00, 2% EWT → net 89.29, VAT 10.71, EWT 1.79, cash 98.21 → `ExpenseMathTest.smallVatableWithEwtRoundsEachStep` (Task 7).
3. **Invoice reissued in a later month.** A void in March of a February invoice lowers March, not February → `ProfitAndLossIT.voidInLaterMonthCountsInVoidMonth` (Task 10).
4. **Archived account that still holds money.** It must still show in the cash flow per-account table and its statement must open → `CashFlowIT.archivedAccountStillReported` (Task 11).
5. **A staff member reaching someone else's expense.** Read, edit, delete or upload on another user's expense → 404 → `ExpenseIT.staffCannotReachOthersExpenses` (Task 7).

---

### Task 1: Schema, role and backfill

**Files:**
- Create: `src/main/resources/db/migration/V33__accounting.sql`
- Create: `src/main/resources/db/migration/V34__accounting_backfill.sql`
- Modify: `src/main/java/ph/thecoffeejunkie/crm/shared/Role.java` (append `ACCOUNTANT`)
- Modify: every exhaustive `switch` over `Role` the compiler flags (`customers/CustomerScopes.java`, `deals/DealScopes.java`, `fulfilment/DeliveryService.java`, `attachments/AttachmentAccess.java`, …): `ACCOUNTANT` behaves like `WAREHOUSE` there (sees nothing).
- Test: `src/test/java/ph/thecoffeejunkie/crm/accounting/AccountingBackfillIT.java`

**Interfaces:**
- Produces: tables `cash_account`, `expense_category` (seeded), `expense`, `cash_transfer`, `owner_entry`, `cash_movement`, `accounting_period`; `Role.ACCOUNTANT`; `document_counter` row `EXPENSE`.

- [ ] **Step 1: Write the failing test** `AccountingBackfillIT.backfillPostsPastMoneyAsUnassigned`. Seed with `SalesFixture` / `PurchasingFixture`-style JDBC inserts (tagged): one VERIFIED payment (`cash_amount` 500.00, `withholding_amount` 10.00, `received_on` 2001-06-03), one PENDING payment, one PAID refund (`amount` 112.00, `paid_on` 2001-06-04), one supplier payment (`amount` 300.00, `paid_on` 2001-06-05), one `ad_spend` row (month 2001-06-01, amount 700.00). Then run the text of `V34__accounting_backfill.sql` (read from the classpath) via `jdbc.execute` twice, and assert:
  ```java
  assertThat(movement("CUSTOMER_PAYMENT", paymentId)).containsExactly(row(null, "2001-06-03", "IN", "500.00", "OPERATING", "CUSTOMER_RECEIPTS"));
  assertThat(movement("CUSTOMER_PAYMENT", pendingId)).isEmpty();
  assertThat(movement("REFUND", refundId)).containsExactly(row(null, "2001-06-04", "OUT", "112.00", "OPERATING", "REFUNDS"));
  assertThat(movement("SUPPLIER_PAYMENT", supplierPaymentId)).containsExactly(row(null, "2001-06-05", "OUT", "300.00", "OPERATING", "SUPPLIER_PAYMENTS"));
  assertThat(movement("AD_SPEND", adSpendId)).containsExactly(row(null, "2001-06-30", "OUT", "700.00", "OPERATING", "ADVERTISING"));
  ```
  (`movement` selects `account_id, occurred_on, direction, amount, activity, line` for a source; the second run must not duplicate.) Also `seedsCategoriesAndCounter`: the 16 spec categories exist with their sections, and `document_counter` has `EXPENSE`.
- [ ] **Step 2: Run it** → FAIL (relation `cash_movement` does not exist).
- [ ] **Step 3: Write `V33__accounting.sql`** exactly as the spec's data model: tables, CHECKs for every enum column, `CHECK (from_account_id <> to_account_id)` on transfers, `CHECK (extract(day FROM month) = 1)` on `accounting_period`, the partial unique index `cash_movement_live_uq ON cash_movement (source_type, source_id, direction) WHERE reverses_id IS NULL AND reversed_by IS NULL`, index on `(account_id, occurred_on)`, seeded categories, `INSERT INTO document_counter VALUES ('EXPENSE', 1)`, and `ALTER TABLE user_role DROP CONSTRAINT user_role_role_check, ADD CONSTRAINT user_role_role_check CHECK (role IN ('ADMIN','SALES','WAREHOUSE','ACCOUNTANT'))`.
- [ ] **Step 4: Write `V34__accounting_backfill.sql`**: four `INSERT … SELECT … WHERE NOT EXISTS (live movement for that source and direction)` statements, `account_id` NULL, `created_by` NULL, `description` like `'Payment for ' || o.number`, `'Refund ' || credit_memo_no`, `'Payment to ' || s.code`, `'Ad spend ' || ls.name`. Ad spend date = `(month + interval '1 month - 1 day')::date`; skip ad spend rows with `amount = 0`.
- [ ] **Step 5: Append `ACCOUNTANT` to `Role`** (last, so `dominant` keeps ADMIN > SALES > WAREHOUSE) and add the `ACCOUNTANT` arms the compiler asks for.
- [ ] **Step 6: Run** `*AccountingBackfillIT` and `*ContextLoadsIT` → PASS.
- [ ] **Step 7: Commit** `feat(accounting): schema, ACCOUNTANT role, backfill of past cash`.

### Task 2: Accounts, categories, module skeleton, security gate

**Files:**
- Create in `src/main/java/ph/thecoffeejunkie/crm/accounting/`: `package-info.java`, `AccountKind.java`, `CashAccount.java`, `CashAccountRepository.java`, `AccountRequest.java`, `AccountResponse.java`, `AccountOption.java`, `AccountService.java`, `AccountController.java`, `CategorySection.java`, `ExpenseCategory.java`, `ExpenseCategoryRepository.java`, `CategoryRequest.java`, `CategoryResponse.java`, `CategoryController.java` (service logic inline in `AccountService` is fine if it stays small), `Books.java`
- Modify: `identity/SecurityConfig.java`
- Test: `src/test/java/ph/thecoffeejunkie/crm/accounting/AccountsIT.java`, `src/test/java/ph/thecoffeejunkie/crm/accounting/AccountingFixture.java`

**Interfaces:**
- Produces:
  - `Books.requireBooks(Scope s)`: throws `FORBIDDEN` unless `s.has(ADMIN) || s.has(ACCOUNTANT)`; `Books.isBooks(Scope)`.
  - `AccountRequest(@NotBlank @Size(max=80) String name, @NotNull AccountKind kind, @NotNull @Digits(integer=12,fraction=2) BigDecimal openingBalance, @NotNull LocalDate openingDate)`.
  - `AccountResponse(long id, String name, AccountKind kind, BigDecimal openingBalance, LocalDate openingDate, BigDecimal balance, boolean archived, long version)`; `balance` = opening + Σ movements to date (Task 9 fills it; return opening until then).
  - `AccountOption(long id, String name, AccountKind kind)`.
  - Endpoints: `GET/POST /api/accounting/accounts`, `PUT /api/accounting/accounts/{id}`, `POST /api/accounting/accounts/{id}/archive`, `GET /api/accounting/account-options`, `GET/POST /api/accounting/categories`, `PUT /api/accounting/categories/{id}`, `POST /api/accounting/categories/{id}/archive`.
  - `AccountingFixture(JdbcTemplate, MockMvc)`: `tag`, `user(String, Role...) → long`, `as(long, Role...) → RequestPostProcessor`, `account(String name, String opening, LocalDate openingDate) → long`, `category(String name, CategorySection) → long`, `cleanUp()`. Later tasks add helpers here.

- [ ] **Step 1: Write failing tests** in `AccountsIT`:
  - `adminCreatesAndListsAccounts`: POST `{"name":"<tag>BDO","kind":"BANK","openingBalance":10000,"openingDate":"2001-01-01"}` → 201; GET lists it with `balance` 10000.00.
  - `duplicateNameIsRefused` → 400, field `name`.
  - `openingCannotChangeOnceMovementsExist`: insert a `cash_movement` on the account via JDBC, PUT a later `openingDate` → 400 field `openingDate`; PUT another `openingBalance` → 400 field `openingBalance`.
  - `accountOptionsListActiveOnlyForAllStaff`: archived account absent; SALES and WAREHOUSE get 200.
  - `categoriesReadableByStaffWritableByBooks`: SALES GET 200, SALES POST 403, ACCOUNTANT POST 201.
  - `accountsAreBooksOnly`: SALES and WAREHOUSE GET `/api/accounting/accounts` → 403.
- [ ] **Step 2: Run** `*AccountsIT` → FAIL (404s).
- [ ] **Step 3: Implement** entities, services, controllers. In `SecurityConfig`, before the `/api/**` catch-all: `GET /api/accounting/account-options`, `GET /api/accounting/categories`, `/api/accounting/expenses`, `/api/accounting/expenses/**` → `hasAnyRole("ADMIN","SALES","WAREHOUSE","ACCOUNTANT")`; `/api/accounting/**` → `hasAnyRole("ADMIN","ACCOUNTANT")`. `package-info.java` documents the module in one line.
- [ ] **Step 4: Run** `*AccountsIT` → PASS.
- [ ] **Step 5: Commit** `feat(accounting): cash accounts and expense categories`.

### Task 3: Periods and the posting service

**Files:**
- Create: `accounting/Direction.java`, `Activity.java`, `CashLine.java`, `SourceType.java`, `CashMovement.java`, `CashMovementRepository.java`, `Posting.java`, `CashPosting.java`, `AccountingPeriod.java`, `AccountingPeriodRepository.java`, `Periods.java`, `PeriodResponse.java`, `ReopenRequest.java`, `PeriodController.java`
- Test: `accounting/CashPostingIT.java`, `accounting/PeriodsIT.java`

**Interfaces:**
- Produces:
  - Enums mirror the spec's CHECK values (`CashLine`: `CUSTOMER_RECEIPTS, SUPPLIER_PAYMENTS, REFUNDS, EXPENSES, TAXES, ADVERTISING, OTHER_INCOME, ASSET_PURCHASES, OWNER_CAPITAL, OWNER_DRAWINGS, LOANS_IN, LOAN_REPAYMENTS, TRANSFER`).
  - `record Posting(Long accountId, LocalDate on, String dateField, Direction direction, BigDecimal amount, Activity activity, CashLine line, SourceType sourceType, long sourceId, String description)`.
  - `CashPosting.post(Posting p) → long` (movement id). Validates in this order: `accountId` null → field `accountId` "Pick the account the money went through."; account missing/archived → field `accountId`; `p.on()` before `opening_date` → field `dateField`; month closed → field `dateField` "<Month yyyy> is closed."; a live posting exists → `INVALID_STATE` "Already posted."
  - `CashPosting.reverse(SourceType t, long sourceId) → int` (count reversed): for each live movement of the source, insert the opposite direction dated `SalesTime.today(clock)` with `reverses_id`, and set `reversed_by` on the original. Refused (field `date`) if today's month is closed. 0 when nothing is live.
  - `Periods.isClosed(YearMonth) → boolean`, `Periods.requireOpen(LocalDate d, String field)`, `Periods.close(Scope, YearMonth) → PeriodResponse`, `Periods.reopen(Scope, YearMonth, String reason) → PeriodResponse`, `Periods.list(int year) → List<PeriodResponse>`.
  - `PeriodResponse(YearMonth month, boolean closed, Instant closedAt, String closedBy, Instant reopenedAt, String reopenReason)`.
  - Endpoints: `GET /api/accounting/periods?year=`, `POST /api/accounting/periods/{yyyy-MM}/close`, `POST /api/accounting/periods/{yyyy-MM}/reopen` body `{"reason":"…"}` (ADMIN only, service-checked).

- [ ] **Step 1: Write failing tests.** `CashPostingIT` (calls `CashPosting` directly inside a `TransactionTemplate`):
  - `postsAMovement`: post IN 500.00 on 2001-02-03 → one row with those values.
  - `postingTheSameSourceTwiceIsRefused` → second post throws `DomainException` with `INVALID_STATE`; still one row.
  - `missingOrArchivedAccountIsRefused` (field `accountId`), `beforeOpeningDateIsRefused` (field `receivedOn` when `dateField` is `receivedOn`).
  - `closedMonthIsRefused`: close 2001-03, post on 2001-03-10 → field `dateField`, message `March 2001 is closed.`.
  - `reverseWritesOppositeRowDatedToday`: post OUT 300.00, `reverse` → returns 1; new row IN 300.00 dated Manila today with `reverses_id` = original; original `reversed_by` set; a new post for the same source is then allowed.
  - `reverseWithNothingLiveIsANoop` → returns 0.

  `PeriodsIT`: `accountantClosesAdminReopensWithReason` (ACCOUNTANT reopen → 403; ADMIN reopen without reason → 400 field `reason`; with reason → `closed:false`, audited); `listShowsTwelveMonths` for `year=2001`.
- [ ] **Step 2: Run** both → FAIL.
- [ ] **Step 3: Implement** the classes. `CashPosting` is `@Service`, methods `@Transactional(propagation = MANDATORY)` so it always joins the source's transaction. Month name format `MMMM yyyy`, `Locale.ENGLISH`.
- [ ] **Step 4: Run** both → PASS.
- [ ] **Step 5: Commit** `feat(accounting): cash postings and month close`.

### Task 4: Transfers and owner entries

**Files:**
- Create: `accounting/CashTransfer.java`, `OwnerEntry.java`, `OwnerEntryKind.java`, `TransferRequest.java`, `OwnerEntryRequest.java`, `VoidRequest.java`, `CashEntryResponse.java`, `CashEntryService.java`, `CashEntryController.java` (plus repositories)
- Test: `accounting/CashEntriesIT.java`

**Interfaces:**
- Consumes: `CashPosting.post/reverse` (Task 3).
- Produces:
  - `TransferRequest(@NotNull Long fromAccountId, @NotNull Long toAccountId, @NotNull @Positive @Digits(integer=12,fraction=2) BigDecimal amount, @NotNull LocalDate transferredOn, @Size(max=100) String reference, @Size(max=1000) String notes)`.
  - `OwnerEntryRequest(@NotNull OwnerEntryKind kind, @NotNull Long accountId, @NotNull @Positive @Digits(integer=12,fraction=2) BigDecimal amount, @NotNull LocalDate entryDate, @Size(max=1000) String notes)`.
  - `VoidRequest(@NotBlank @Size(max=500) String reason)`.
  - Endpoints: `POST /api/accounting/transfers`, `POST /api/accounting/transfers/{id}/void`, `POST /api/accounting/owner-entries`, `POST /api/accounting/owner-entries/{id}/void`.
  - A transfer posts OUT (from) then IN (to), both `TRANSFER`/`TRANSFER`, same `source_id`. Owner entries map per the spec's cash flow table.

- [ ] **Step 1: Write failing tests**: `transferMovesMoneyBetweenAccounts` (two rows, opposite directions); `transferToSameAccountIsRefused` (400 field `toAccountId`); `ownerEntriesMapToFinancingAndOtherIncome` (CAPITAL_IN → IN FINANCING OWNER_CAPITAL; DRAWING → OUT FINANCING OWNER_DRAWINGS; LOAN_IN → IN FINANCING LOANS_IN; LOAN_REPAYMENT → OUT FINANCING LOAN_REPAYMENTS; OTHER_INCOME → IN OPERATING OTHER_INCOME); `voidReversesBothTransferRows` (reverse returns 2, `voided_on` set, second void → 400 `INVALID_STATE`); `salesCannotRecordTransfers` → 403.
- [ ] **Step 2: Run** `*CashEntriesIT` → FAIL.
- [ ] **Step 3: Implement.** Transfer description `Transfer <from> → <to>`; owner entry description is the kind's label plus notes.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(accounting): transfers and owner entries`.

### Task 5: Customer payments and refunds post to an account

**Files:**
- Modify: `sales/PaymentVerified.java`, `sales/RefundPaid.java`, `sales/PaymentRequest.java`, `sales/RefundPayoutRequest.java`, `sales/PaymentController.java`, `sales/PaymentService.java`, `sales/RefundService.java`, and every existing test that builds these records or calls verify/payout (`PaymentsIT`, `RefundsIT`, listeners in `insights`/`deals` that read the events: field additions only)
- Create: `sales/VerifyPaymentRequest.java`, `accounting/SourcePostingListeners.java`
- Test: `accounting/SalesPostingIT.java`

**Interfaces:**
- Produces:
  - `PaymentVerified(long orderId, long paymentId, Long repId, Instant verifiedAt, long accountId, BigDecimal cashAmount, LocalDate receivedOn, String orderNumber)`.
  - `RefundPaid(long orderId, long refundId, Long repId, BigDecimal amount, Instant paidAt, long accountId, LocalDate paidOn, String creditMemoNo)`.
  - `VerifyPaymentRequest(@NotNull Long version, @NotNull Long accountId)`; `POST /api/payments/{id}/verify` takes it; `PaymentService.verify(Scope s, long paymentId, long version, long accountId)`.
  - `PaymentRequest` gains trailing `Long accountId`; `record` throws field `accountId` "Pick the account the money went into." when the caller is admin and it is null. Portal submissions ignore it.
  - `RefundPayoutRequest` gains `@NotNull Long accountId`.
  - `SourcePostingListeners` (`@Component`, plain `@EventListener`s): `on(PaymentVerified)` posts IN `cashAmount` on `receivedOn`, `dateField` `receivedOn`, `CUSTOMER_PAYMENT`, description `Payment for <orderNumber>` (skip when `cashAmount` is zero: all-withholding payments move no cash); `on(RefundPaid)` posts OUT on `paidOn`, `dateField` `paidOn`, `REFUND`, `Refund <creditMemoNo>`.

- [ ] **Step 1: Write failing tests** in `SalesPostingIT` (reuse `SalesFixture` setup from `PaymentsIT`):
  - `verifyPostsCashIntoChosenAccount`: pending payment cash 336.00 + withholding 6.00, verify with `accountId` → movement IN 336.00 on `received_on`.
  - `adminRecordedPaymentPostsToo` and `adminRecordWithoutAccountIsRefused` (400 field `accountId`, no payment row).
  - `verifyIntoClosedMonthRollsBack`: received 2001-04-10, close 2001-04, verify → 400 field `receivedOn`; payment still `PENDING`; order balance unchanged.
  - `refundPayoutPostsOut`: payout with `accountId` → OUT movement of the refund amount on `paidOn`.
- [ ] **Step 2: Run** → FAIL (compile errors first, then assertions).
- [ ] **Step 3: Implement**; update existing call sites and tests so `*PaymentsIT`, `*RefundsIT`, `*PortalPayment*IT` still pass (give them a fixture account).
- [ ] **Step 4: Run** `*SalesPostingIT`, `*PaymentsIT`, `*RefundsIT`, `ModularityTest` (no new `accounting` cycle) → PASS.
- [ ] **Step 5: Commit** `feat(accounting): post verified payments and paid refunds`.

### Task 6: Supplier payments and ad spend post to an account

**Files:**
- Modify: `purchasing/SupplierPaymentRequest.java`, `purchasing/SupplierService.java`, `insights/AdSpendRequest.java`, `insights/AdSpendService.java`, `accounting/SourcePostingListeners.java`, existing `SupplierCreditIT` / ad spend tests (supply `accountId`)
- Create: `purchasing/SupplierPaymentRecorded.java`, `purchasing/SupplierPaymentDeleted.java`, `insights/AdSpendSaved.java`, `insights/AdSpendCleared.java`
- Test: `accounting/PurchasingPostingIT.java`

**Interfaces:**
- Produces:
  - `public record SupplierPaymentRecorded(long paymentId, long supplierId, String supplierCode, long accountId, BigDecimal amount, LocalDate paidOn)`; `public record SupplierPaymentDeleted(long paymentId)`.
  - `public record AdSpendSaved(long adSpendId, YearMonth month, String sourceName, BigDecimal amount, Long accountId)`; `public record AdSpendCleared(long adSpendId)`.
  - `SupplierPaymentRequest` gains `@NotNull Long accountId`. `AdSpendRequest(amount, Long accountId)`; `AdSpendService.set` throws field `accountId` when amount > 0 and it is null; the upsert uses `returning id`, `clear` uses `delete … returning id`.
  - Listeners: supplier recorded → OUT on `paidOn`, `dateField` `paidOn`, `Payment to <supplierCode>`; deleted → `reverse`. Ad spend saved → `reverse` then, if amount > 0, OUT on `month.atEndOfMonth()`, `dateField` `month`, `Ad spend <sourceName> <MMM yyyy>`; cleared → `reverse`.

- [ ] **Step 1: Write failing tests**: `supplierPaymentPostsAndDeleteReverses`; `supplierPaymentWithoutAccountIsRefused` (400 field `accountId`); `adSpendEditReversesThenReposts` (700 then 900 → live movement 900.00 dated month end, one reversed row); `adSpendZeroLeavesNothingLive`; `adSpendClearReverses`.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `*PurchasingPostingIT`, `*SupplierCreditIT`, `*SuppliersIT`, `*AdPerformance*IT`, `ModularityTest` → PASS (no new cycle).
- [ ] **Step 5: Commit** `feat(accounting): post supplier payments and ad spend`.

### Task 7: Expenses: amounts, recording, own-only access, receipts

**Files:**
- Create: `accounting/VatTreatment.java`, `ExpenseStatus.java`, `ExpenseMath.java`, `Expense.java`, `ExpenseRepository.java`, `ExpenseRequest.java`, `ExpenseResponse.java`, `ExpenseFilter.java`, `ExpenseService.java`, `ExpenseController.java`
- Modify: `notifications/NotificationType.java` (`EXPENSE_SUBMITTED`, `EXPENSE_REJECTED`)
- Test: `accounting/ExpenseMathTest.java` (plain JUnit), `accounting/ExpenseIT.java`

**Interfaces:**
- Consumes: `CashPosting.post` (Task 3), `DocumentCounters.format("EXP", "EXPENSE")`, `StorageService.store/presignedUrl` (as `PaymentService.attachProof`).
- Produces:
  - `ExpenseMath.compute(BigDecimal gross, VatTreatment t, BigDecimal ewtPct) → ExpenseMath.Amounts(BigDecimal net, BigDecimal inputVat, BigDecimal ewt, BigDecimal cashPaid)` per the spec's "Expense amounts".
  - `ExpenseRequest(@NotNull LocalDate spentOn, @NotNull Long categoryId, @Size(max=500) String description, @NotNull Long accountId, @NotNull PaymentMethod method, Long supplierId, @Size(max=200) String payeeName, @Size(max=32) String payeeTin, @Size(max=50) String orNumber, @NotNull VatTreatment vatTreatment, @NotNull @Positive @Digits(integer=12,fraction=2) BigDecimal grossAmount, @DecimalMin("0") @DecimalMax("100") BigDecimal ewtPct, Long version)`.
  - `ExpenseResponse(long id, String number, LocalDate spentOn, long categoryId, String categoryName, CategorySection section, String description, long accountId, String accountName, PaymentMethod method, Long supplierId, String payeeName, String payeeTin, String orNumber, VatTreatment vatTreatment, BigDecimal grossAmount, BigDecimal netAmount, BigDecimal inputVat, BigDecimal ewtPct, BigDecimal ewtAmount, BigDecimal cashPaid, ExpenseStatus status, String receiptUrl, String form2307Url, String rejectReason, String voidReason, LocalDate voidedOn, long recordedBy, String recordedByName, long version)`.
  - Endpoints: `GET /api/accounting/expenses` (`month`, `categoryId`, `status`, `accountId`, paging as `PageQuery`), `GET/PUT/DELETE /api/accounting/expenses/{id}`, `POST /api/accounting/expenses`, `PUT /api/accounting/expenses/{id}/receipt`, `PUT /api/accounting/expenses/{id}/form-2307` (multipart `file`, `StorageService.PROOF_TYPES`).
  - `ExpenseService.create(Scope, ExpenseRequest)`: books roles → `APPROVED` and posted at once (`EXPENSE` source, OUT `cashPaid` on `spentOn`, `dateField` `spentOn`, activity/line from the category section per spec); others → `PENDING`, `notifications.toRole(Role.ADMIN, EXPENSE_SUBMITTED, "EXPENSE", id, "Expense to approve", "<number> ₱<gross>")`. Archived category → field `categoryId`. Edit/delete allowed only while `PENDING` (recorder or ADMIN), else `INVALID_STATE`.

- [ ] **Step 1: Write `ExpenseMathTest`**:
  ```java
  assertAmounts(compute("1120.00", VATABLE, "2"), "1000.00", "120.00", "20.00", "1100.00");
  assertAmounts(compute("100.00", VATABLE, "2"), "89.29", "10.71", "1.79", "98.21"); // smallVatableWithEwtRoundsEachStep
  assertAmounts(compute("500.00", NON_VAT, "1"), "500.00", "0.00", "5.00", "495.00");
  assertAmounts(compute("250.00", EXEMPT, null), "250.00", "0.00", "0.00", "250.00");
  ```
- [ ] **Step 2: Write `ExpenseIT`**: `adminExpensePostsAtOnce` (status APPROVED, number matches `EXP-\d{4}-\d{5}`, movement OUT 1100.00 for gross 1120 VATABLE 2%); `assetPurchaseIsInvesting` (line `ASSET_PURCHASES`) and `taxRemittanceIsTaxes`; `staffExpenseWaitsAndNotifiesAdmins` (PENDING, no movement, admin notification row); `staffSeesOnlyOwn`; `staffCannotReachOthersExpenses` (GET/PUT/DELETE/receipt upload on another SALES user's expense → 404); `approvedExpenseCannotBeEdited` (400 `INVALID_STATE`); `receiptUploadReturnsUrl`; `closedMonthRefusesBooksExpense` (field `spentOn`, no row).
- [ ] **Step 3: Run** both → FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run** → PASS.
- [ ] **Step 6: Commit** `feat(accounting): record expenses with BIR details`.

### Task 8: Expense approve, reject, void; close guard

**Files:**
- Modify: `accounting/ExpenseService.java`, `accounting/ExpenseController.java`, `accounting/Periods.java`
- Create: `accounting/RejectExpenseRequest.java`
- Test: `accounting/ExpenseApprovalIT.java`

**Interfaces:**
- Consumes: `CashPosting.post/reverse`, `Periods.requireOpen`.
- Produces: `POST /api/accounting/expenses/{id}/approve` body `{"version":n}` (ADMIN), `POST …/reject` body `RejectExpenseRequest(@NotNull Long version, @NotBlank @Size(max=500) String reason)` (ADMIN), `POST …/void` body `VoidRequest` (books roles; sets `voided_on` = Manila today, `reverse`). `Periods.close` throws `INVALID_STATE` "N expenses dated in <Month yyyy> are waiting for approval." when any `PENDING` expense is dated in the month.

- [ ] **Step 1: Write failing tests**: `approvePostsAndRecordsApprover`; `rejectNotifiesRecorderAndPostsNothing` (`EXPENSE_REJECTED` notification to recorder); `accountantCannotApprove` → 403; `closeRefusedWhilePending` (pending expense dated 2001-05-10 → close 2001-05 → 400 with that message); `approvalRefusedInClosedMonth` (pending expense dated 2001-06-10, close 2001-05, move `spent_on` to 2001-05-10 via JDBC, approve → 400 field `spentOn`, status still PENDING, no movement); `voidReversesDatedToday` (movement reversal dated today, status VOID, second void → `INVALID_STATE`); `staleVersionRefused` → `STALE_VERSION`.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `*ExpenseApprovalIT`, `*PeriodsIT` → PASS.
- [ ] **Step 5: Commit** `feat(accounting): approve, reject and void expenses`.

### Task 9: Balances, account statement, reassigning Unassigned

**Files:**
- Create: `accounting/StatementQueries.java`, `AccountStatement.java`, `StatementLine.java`, `AssignRequest.java`
- Modify: `accounting/AccountService.java` (real `balance`), `accounting/AccountController.java`
- Test: `accounting/AccountStatementIT.java`

**Interfaces:**
- Produces:
  - `GET /api/accounting/accounts/{id}/statement?from=&to=` with `{id}` a number or `unassigned`; `AccountStatement(Long accountId, String accountName, LocalDate from, LocalDate to, boolean closed, BigDecimal opening, List<StatementLine> lines, BigDecimal closing)`; `StatementLine(long movementId, LocalDate date, String description, SourceType sourceType, long sourceId, BigDecimal in, BigDecimal out, BigDecimal balance)`. Opening = `opening_balance` (when `opening_date < from`; when `opening_date` is inside the range it is the first line, "Opening balance") + Σ movements before `from`. Unassigned opening = Σ unassigned movements before `from`. Lines ordered by `occurred_on, id`.
  - `POST /api/accounting/movements/assign` body `AssignRequest(@NotEmpty List<Long> movementIds, @NotNull Long accountId)` → `{assigned: n}`; only rows with `account_id IS NULL` in open months and on/after the account's opening date; anything else → 400 field `movementIds`; audited.

- [ ] **Step 1: Write failing tests**: `statementRunsBalanceFromOpening` (opening 10000 on 2001-01-01; IN 2000 on 2001-03-02, OUT 500 on 2001-03-05, range March → opening 10000, balances 12000 / 11500, closing 11500); `openingDateInsideRangeIsFirstLine`; `unassignedStatementAndAssign` (two unassigned 2001 movements assigned → they appear on the account's statement and `balance` includes them); `assignRefusesClosedMonthAndAssignedRows`; `balanceIncludesAllMovementsToDate`.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement** with `NamedParameterJdbcTemplate` (window `sum() over (order by occurred_on, id)` for the running balance).
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(accounting): balances, statements, reassign unassigned`.

### Task 10: Profit and Loss report + CSV

**Files:**
- Create: `accounting/ProfitAndLossQueries.java`, `ProfitAndLoss.java`, `PnlLine.java`, `PnlColumn.java`, `AccountingReportController.java`, `Csv.java` (tiny writer: header + rows, quotes fields containing `,"\n`)
- Test: `accounting/ProfitAndLossIT.java`

**Interfaces:**
- Produces:
  - `GET /api/accounting/reports/pnl?month=YYYY-MM` → `ProfitAndLoss(YearMonth month, boolean closed, List<PnlLine> lines, Warnings warnings)`; `PnlLine(String key, String label, String group, BigDecimal thisMonth, BigDecimal lastMonth, BigDecimal change, BigDecimal ytd)`; `Warnings(int missingCostLines, int pendingExpenses, boolean monthOpen)`.
  - Line keys, in order: `sales`, `returns`, `net_revenue`, `cogs`, `cos:<categoryId>` (one per COST_OF_SALES category with any amount), `gross_profit`, `gross_margin_pct` (percent, 1 dp; null when net revenue is 0), `opex:<categoryId>` (one per OPERATING category with any amount), `advertising`, `operating_income`, `other_income`, `other:<categoryId>`, `net_income`.
  - `ProfitAndLossQueries.forRange(LocalDate from, LocalDate toInclusive) → Map<String, BigDecimal>` (one query set per column; the three columns call it with this month, last month, and Jan 1 → month end).
  - `GET /api/accounting/reports/pnl.csv?month=` → `text/csv`, filename `pnl-YYYY-MM.csv`, columns `Line,This month,Last month,Change,Year to date` (as `ReportController.missing2307Csv`).
  - Formulas exactly as the spec's P&L section. Invoice dates: `issued_at` and `voided_at` converted with `AT TIME ZONE 'Asia/Manila'`. Cost: `order_line.unit_cost × order_line.qty` over the invoice's order (`invoice.order_id`); lines with null `unit_cost` count toward `missingCostLines` and add no cost.

- [ ] **Step 1: Write the failing test** `ProfitAndLossIT.marchNumbers`. Seed (APIs via `SalesFixture` where it is cheap; JDBC inserts for refunds and refund lines as `RefundsIT` does; then UPDATE dates into 2001):
  - Invoice X, 20 × 112.00 VATABLE, `unit_cost` 60.00, issued 2001-03-10. Invoice Z, 1 × 112.00 VATABLE, `unit_cost` NULL, issued 2001-03-11. Invoice Y, 5 × 112.00, `unit_cost` 60.00, issued 2001-02-20, voided 2001-03-05.
  - Refunds on X paid in March: MONEY_ONLY 112.00 `memo_tax_class` VATABLE; GOODS_RETURN 2 units RESTOCK line amount 224.00; GOODS_RETURN 1 unit DAMAGED line amount 112.00.
  - Approved expenses in March (account opening 2001-01-01): Freight-in (COST_OF_SALES) 112.00 VATABLE; Rent (OPERATING) 5000.00 NON_VAT; Equipment (ASSET_PURCHASE) 2000.00 NON_VAT; VAT payment (TAX_REMITTANCE) 3000.00 NON_VAT; a tagged OTHER category 50.00 NON_VAT. One PENDING SALES expense in March. Ad spend 2001-03 700.00. Owner OTHER_INCOME 30.00 on 2001-03-20.

  Assert `thisMonth` / `lastMonth` / `ytd`:
  ```
  sales            1600.00 / 500.00 / 2100.00
  returns           400.00 /   0.00 /  400.00
  net_revenue      1200.00 / 500.00 / 1700.00
  cogs              780.00 / 300.00 / 1080.00
  cos:<freight-in>  100.00 /   0.00 /  100.00
  gross_profit      320.00 / 200.00 /  520.00
  opex:<rent>      5000.00 /   0.00 / 5000.00
  advertising       700.00 /   0.00 /  700.00
  operating_income -5380.00 / 200.00 / -5180.00
  other_income       30.00 /   0.00 /   30.00
  other:<tagged>     50.00 /   0.00 /   50.00
  net_income      -5400.00 / 200.00 / -5200.00
  ```
  and `warnings` = `(1, 1, true)`; no line for Equipment or VAT payment.
- [ ] **Step 2: Add** `voidInLaterMonthCountsInVoidMonth` (February column of a `month=2001-02` request still shows sales 500.00; March shows −500.00 inside `sales`), `voidedExpenseCountsInVoidMonth` (tagged OPERATING category: approved in 2001-07, voided today → 2001-07 line unchanged, current month line = −net), `exemptInvoiceReturnKeepsFullAmount` (VAT-exempt customer, MONEY_ONLY 112.00 VATABLE memo → returns 112.00), `closedFlagFollowsPeriod`, `csvHasHeaderAndRows`, `salesCannotReadPnl` → 403.
- [ ] **Step 3: Run** → FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run** `*ProfitAndLossIT` → PASS.
- [ ] **Step 6: Commit** `feat(accounting): profit and loss report`.

### Task 11: Cash flow report + account statement CSV

**Files:**
- Create: `accounting/CashFlowQueries.java`, `CashFlow.java`, `CashFlowRow.java`, `AccountFlow.java`
- Modify: `accounting/AccountingReportController.java`
- Test: `accounting/CashFlowIT.java`

**Interfaces:**
- Produces:
  - `GET /api/accounting/reports/cash-flow?from=&to=` → `CashFlow(LocalDate from, LocalDate to, boolean closed, BigDecimal opening, List<CashFlowRow> operating, List<CashFlowRow> investing, List<CashFlowRow> financing, BigDecimal netChange, BigDecimal closing, List<AccountFlow> accounts)`; `CashFlowRow(CashLine line, String label, BigDecimal amount)` (IN positive, OUT negative, only lines with movements); `AccountFlow(Long accountId, String name, boolean archived, BigDecimal opening, BigDecimal in, BigDecimal out, BigDecimal transfersIn, BigDecimal transfersOut, BigDecimal closing)` including archived accounts with any balance or movement, and an Unassigned row (`accountId` null) when it has any.
  - `…/cash-flow.csv?from=&to=` (sections then the account table) and `GET /api/accounting/accounts/{id}/statement.csv?from=&to=`.

- [ ] **Step 1: Write failing tests** in `CashFlowIT` with tagged Bank (opening 10000, 2001-01-01) and Cash (opening 500, 2001-01-01), seeded through the real endpoints from Tasks 4–8: payment 1000 into Bank on 2001-02-10; in March: owner capital 5000 to Bank (03-02), payment 2240 into Bank (03-12), supplier payment 1500 from Bank (03-13), Rent 5000 NON_VAT from Bank, Equipment 2000 NON_VAT from Bank, transfer 300 Bank → Cash (03-20), drawing 200 from Cash (03-25). For `from=2001-03-01&to=2001-03-31` assert:
  - `marchStatement`: Bank row opening 11000.00, in 7240.00, out 8500.00, transfersOut 300.00, closing 9440.00; Cash row opening 500.00, transfersIn 300.00, out 200.00, closing 600.00; operating rows `CUSTOMER_RECEIPTS` 2240.00, `SUPPLIER_PAYMENTS` −1500.00, `EXPENSES` −5000.00; investing `ASSET_PURCHASES` −2000.00; financing `OWNER_CAPITAL` 5000.00, `OWNER_DRAWINGS` −200.00; no `TRANSFER` row in any section.
  - `totalsTieOut`: `closing == opening + netChange`, `netChange == Σ section amounts`, `closing == Σ accounts[].closing`.
  - `archivedAccountStillReported`: archive Cash (balance 600) → still in `accounts` with `archived: true`; its statement still returns 200.
  - `csvDownloads` for both CSV endpoints; `warehouseCannotRead` → 403.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `*CashFlowIT` → PASS.
- [ ] **Step 5: Commit** `feat(accounting): cash flow statement`.

### Task 12: ACCOUNTANT access, 2FA, user admin; security matrix; API snapshot

**Files:**
- Modify: `identity/SecurityConfig.java` (`ROLE_ACCOUNTANT` in the TOTP enrolment authorities; ACCOUNTANT allowed on `/api/me`, `/api/me/**`, `/api/notifications/**`, `GET /api/supplier-options`; not added to the `/api/**` catch-all), `identity/LoginService.java` (`ENROL_TOTP` for ADMIN **or** ACCOUNTANT), `identity/UserAdminService.java` (reject ACCOUNTANT with SALES or WAREHOUSE, field `roles`), `src/test/java/ph/thecoffeejunkie/crm/SecurityMatrixTest.java` (`Who.ACCOUNTANT`; a row for every accounting endpoint per the spec's role table; existing rows unchanged so ACCOUNTANT is denied there), `openapi.json` snapshot
- Test: `accounting/AccountingSecurityIT.java`

- [ ] **Step 1: Write failing tests**: `accountantMustEnrol2fa` (login → `next: ENROL_TOTP`); `accountantCannotCombineWithSalesOrWarehouse` (400 field `roles`; ADMIN + ACCOUNTANT accepted); `accountantCannotReachSalesOrPurchasing` (GET `/api/orders`, `/api/suppliers`, `/api/purchase-orders` → 403). Add the matrix rows.
- [ ] **Step 2: Run** `*AccountingSecurityIT`, `*SecurityMatrixTest` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the whole backend suite: `./gradlew --no-daemon test` → all green except the known `ModularityTest` baseline cycles (none involving `accounting`).
- [ ] **Step 5: Regenerate the snapshot**: `./gradlew --no-daemon test --tests '*OpenApiSnapshotTest' -DupdateSnapshot=true`; commit `openapi.json`.
- [ ] **Step 6: Commit** `feat(accounting): accountant role and access matrix`.

### Task 13: Frontend worktree, API types, Accounts screens

**Files (all under `C:/Users/The Coffee Junkie/Documents/Codes/crm-dashboard-ui-accounting`):**
- Setup: from the main frontend checkout run `git worktree add -b feature/accounting ../crm-dashboard-ui-accounting HEAD`, then `npm ci`, then `OPENAPI_PATH=../crm/crm-accounting/openapi.json npm run gen:api`.
- Create: `src/features/accounting/api.ts`, `AccountsPage.tsx`, `AccountStatementPage.tsx`, `TransferDialog.tsx`, `OwnerEntryDialog.tsx`, `AccountPicker.tsx`, tests `AccountsPage.test.tsx`, `AccountStatementPage.test.tsx`
- Modify: `src/app/auth/roles.ts` (`primaryRole` order `ADMIN, SALES, WAREHOUSE, ACCOUNTANT`), `src/app/shell/nav.ts` (group `Accounting`: Expenses `/accounting/expenses` roles ALL + ACCOUNTANT, labelled "My expenses" for SALES/WAREHOUSE; Accounts `/accounting/accounts`, Reports `/accounting/reports/pnl`, Periods `/accounting/periods` roles ADMIN + ACCOUNTANT), `src/app/router.tsx` (`RequireStaff roles={["ADMIN","ACCOUNTANT"]}` group; ACCOUNTANT's landing route `/accounting/reports/pnl`), `src/app/shell/nav.test.ts`

**Interfaces:**
- Produces in `api.ts`: types from `components["schemas"]` (`Account`, `AccountOption`, `AccountStatement`, `Expense`, `ExpenseInput`, `ProfitAndLoss`, `CashFlow`, `Period`), `accountingKeys` (same shape as `purchasingKeys`), and fetchers `fetchAccounts`, `fetchAccountOptions`, `saveAccount`, `archiveAccount`, `fetchStatement(id: number | "unassigned", from, to)`, `assignMovements`, `createTransfer`, `createOwnerEntry`, `voidTransfer`, `voidOwnerEntry`, `csvUrl(path, params)`.
- `AccountPicker({value, onChange, error})`: a `Select` over `fetchAccountOptions`, label "Account"; used by Tasks 14 and 16.

- [ ] **Step 1: Write failing tests** (mock `api.get/post` as `SupplierPage.test.tsx` does): `AccountsPage` shows each account with its balance (`₱11,500.00`) and an Unassigned row link; `AccountStatementPage` shows running balances and, on `unassigned`, multi-select + "Move to account" posts `{movementIds:[1,2], accountId:7}`; nav test: ACCOUNTANT sees the Accounting group and not Orders.
- [ ] **Step 2: Run** `npm test -- accounting nav` → FAIL.
- [ ] **Step 3: Implement** with the existing `ui` kit (`DataTable`, `Drawer`, `MoneyInput`, `DateInput`, `DateRangeInput`, `Select`, `StatusBadge`).
- [ ] **Step 4: Run** `npm test` and `npx tsc -b` → PASS.
- [ ] **Step 5: Commit** `feat(accounting): accounts and statements screens`.

### Task 14: Expenses screens

**Files:**
- Create: `src/features/accounting/ExpensesPage.tsx`, `ExpenseDrawer.tsx`, `expenseMath.ts`, tests `ExpensesPage.test.tsx`, `expenseMath.test.ts`
- Create: `src/features/accounting/CategoriesPage.tsx` at `/admin/expense-categories` (ADMIN + ACCOUNTANT), linked from the admin settings nav

**Interfaces:**
- Consumes: `AccountPicker` (Task 13), supplier options from `features/purchasing/api.ts`.
- Produces: `expenseMath.compute(gross: number, vat: VatTreatment, ewtPct?: number) → {net, inputVat, ewt, cashPaid}`. It is a live preview only (the server's amounts are authoritative) and must match `ExpenseMath`.

- [ ] **Step 1: Write failing tests**: `expenseMath.test.ts` with the four cases from `ExpenseMathTest`; `ExpensesPage`: books user sees Approve/Reject on PENDING rows and Void on APPROVED; SALES user sees only "My expenses" without approve/void; the drawer shows live net/VAT/EWT/cash for 1120 VATABLE 2% (`₱1,000.00`, `₱120.00`, `₱20.00`, `₱1,100.00`) and posts the request with `version`; rejecting asks for a reason.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement** (receipt and 2307 upload as in `PaymentDrawer`; supplier picker or free payee + TIN).
- [ ] **Step 4: Run** `npm test`, `npx tsc -b` → PASS.
- [ ] **Step 5: Commit** `feat(accounting): expenses screens`.

### Task 15: Reports and periods screens

**Files:**
- Create: `src/features/accounting/PnlPage.tsx`, `CashFlowPage.tsx`, `PeriodsPage.tsx`, tests `PnlPage.test.tsx`, `CashFlowPage.test.tsx`, `PeriodsPage.test.tsx`

- [ ] **Step 1: Write failing tests**: `PnlPage` renders lines in server order with the four columns, a "Closed" badge when `closed`, and the three warnings as text ("1 invoiced line has no saved cost", "1 expense waiting for approval", "This month isn't closed yet"); the CSV link points at `/api/accounting/reports/pnl.csv?month=2001-03`. `CashFlowPage` renders the three sections, net change, and the per-account table including "Unassigned". `PeriodsPage`: ACCOUNTANT sees Close but not Reopen; ADMIN Reopen requires a reason.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `npm test`, `npx tsc -b` → PASS.
- [ ] **Step 5: Commit** `feat(accounting): P&L, cash flow and periods screens`.

### Task 16: Account pickers in existing forms

**Files:**
- Modify: `src/features/sales/PaymentsTab.tsx` (Confirm opens a small dialog with `AccountPicker`; calls `verifyPayment(id, {version, accountId})`), `src/features/sales/PaymentDrawer.tsx` + `paymentSchema.ts` (account required when the user is ADMIN), `src/features/sales/RefundPayoutDrawer.tsx`, `src/features/purchasing/PaymentDialog.tsx`, `src/features/insights/AdPerformancePage.tsx` (account required when amount > 0), and their tests (`PaymentsTab.test.tsx`, `RefundsPanel.test.tsx`, `SupplierPage.test.tsx`, `paymentSchema.test.ts`)

- [ ] **Step 1: Update tests first**: each form sends `accountId` and blocks submit with "Pick an account" when it is empty (ad spend: only when amount > 0; payment drawer: only for ADMIN).
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `npm test`, `npx tsc -b`, `npm run lint` → PASS.
- [ ] **Step 5: Commit** `feat(accounting): account pickers on payment, refund, supplier payment and ad spend forms`.

### Task 17: Graph refresh and final check

- [ ] **Step 1:** In both worktrees run `graphify update .` and refresh the Obsidian export at `graphify-out/obsidian`; commit `chore(graphify): refresh graph`.
- [ ] **Step 2:** Backend `./gradlew --no-daemon test` (expected: green apart from the baseline `ModularityTest` cycles); frontend `npm test`, `npx tsc -b`, `npm run lint`, `npm run build`.
- [ ] **Step 3:** Leave both `feature/accounting` branches unmerged for the user.
