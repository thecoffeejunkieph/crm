# Settings lists, order profit, day dashboard, pre-opening payments — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Unstick payments received before a cash account opened, add sales + gross profit (with a Day view) to the admin dashboard, show admins an order's profit and let them change terms after confirm, and make payment terms and shipping methods Settings lists.

**Architecture:** Backend Spring Boot modulith (`crm/crm-settings-lists`, branch `feature/settings-lists-profit`); frontend React/Vite (`crm-dashboard-ui-settings-lists`, same branch name). Both worktrees already exist, branched from `origin/master`, no upstream. The two lists live in the `settings` module (customers, sales, fulfilment and leads may all depend on it; it depends only on audit and shared). API contract flows backend `openapi.json` → frontend `src/api/schema.d.ts`.

**Tech Stack:** Java 21, Spring Boot, JPA, JdbcTemplate, Flyway, Testcontainers ITs; React, TanStack Query, react-hook-form + zod, ApexCharts, Vitest.

**Spec:** `docs/superpowers/specs/2026-12-04-settings-lists-profit-design.md` (read it with this plan; section numbers below refer to it).

## Global Constraints

- Gradle from Claude's shell: prefix every run with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:/Users/Public/gtmp` and pass `--no-daemon`; run in the foreground, never backgrounded.
- After any backend API change, in the same task: `./gradlew --no-daemon test --tests '*OpenApiSnapshotTest' -DupdateSnapshot=true` and commit `openapi.json`.
- Frontend regen: `OPENAPI_PATH=../crm/crm-settings-lists/openapi.json npm run gen:api` (from `crm-dashboard-ui-settings-lists`).
- Nested/response record names must be unique across the API (springdoc merges same-named nested records). Do not create a second `ShippingMethodRequest` — `fulfilment/ShippingMethodRequest` already exists.
- Cost-derived figures (unit cost, margin, profit) only in ADMIN-only responses.
- Manila (`Asia/Manila`) is the business timezone for every date bucket.
- Migrations: `V36__settings_lists.sql`, `V37__settings_lists_switch.sql`. If another branch lands V36/V37 first, renumber at merge.
- Audit and copy wording is fixed by the spec; use it verbatim.
- `ModularityTest` already fails on the baseline; compare against `origin/master` before blaming a task.
- After each task: `graphify update .` in the repo touched; at the end refresh the Obsidian export (`graphify-out/obsidian`) in both repos.

## Review Focus

1. **Seeded ids are referenced by defaults.** `payment_term` rows are inserted with explicit ids 1–4 and the sequence is advanced; column defaults use `1`. A fresh DB and a migrated DB must agree → migration IT asserts id 1 is "Due on Receipt".
2. **Archived term on an existing order.** Editing a draft whose term was archived since must not fail if the term is unchanged → test `editKeepsArchivedTermWhenUnchanged` in Task 3.
3. **Hour buckets across Manila midnight.** An order confirmed 23:30 Manila belongs to hour 23 of that day, not the next day's hour 0 → test `dayTrendBucketsByManilaHour` in Task 6.
4. **Order with zero goods** (only shipping, or total = shipping fee) must not divide by zero in profit → test `profitOfShippingOnlyOrderIsZero` in Task 4.
5. **Terms change on an order with no invoice yet** must not touch invoices and still audit → test `changeTermsWithoutInvoiceOnlyAudits` in Task 5.

---

## Backend (`C:\Users\The Coffee Junkie\Documents\Codes\crm\crm-settings-lists`)

### Task 1: Money that moved before an account opened is not posted (spec §1)

**Files:**
- Modify: `src/main/java/ph/thecoffeejunkie/crm/accounting/SourcePostingListeners.java`
- Modify: `src/main/java/ph/thecoffeejunkie/crm/audit/AuditAction.java` (add `CASH_NOT_POSTED`)
- Test: `src/test/java/ph/thecoffeejunkie/crm/sales/SalesPostingIT.java`, `src/test/java/ph/thecoffeejunkie/crm/accounting/PurchasingPostingIT.java`

**Interfaces:**
- Consumes: `PaymentVerified(orderId, paymentId, repId, verifiedAt, accountId, cashAmount, receivedOn, orderNumber)`, `RefundPaid(orderId, refundId, repId, amount, paidAt, accountId, paidOn, creditMemoNo)`, `SupplierPaymentRecorded(paymentId, supplierId, supplierCode, accountId, amount, paidOn)`, `AuditLog.record(AuditAction, String entityType, Long entityId, String summary, AuditChanges)`.
- Produces: `AuditAction.CASH_NOT_POSTED`.

- [ ] **Step 1: Write failing tests**

In `SalesPostingIT` add a helper `long lateAccount()` inserting a `cash_account` named `"BDO-" + nanoTime` with `opening_date` `2001-03-01` (same columns as `SalesFixture.account()`), and:

```java
@Test
void verifyBeforeAccountOpenedSettlesWithoutPosting() throws Exception {
    account = lateAccount();
    long p = pending("336.00", "0.00", "2001-02-10");
    verify(p).andExpect(status().isOk());
    assertThat(movements("CUSTOMER_PAYMENT")).isEmpty();
    assertThat(jdbc.queryForObject("select settled_amount from sales_order where id = ?", BigDecimal.class, order))
            .isEqualByComparingTo("336.00");
    assertThat(jdbc.queryForObject("select summary from audit_log where action = 'CASH_NOT_POSTED' "
            + "and entity_type = 'ORDER' and entity_id = ?", String.class, order))
            .startsWith("Received 2001-02-10, before ").endsWith(" opened on 2001-03-01: counted in its opening balance, not posted.");
}

@Test
void verifyOnOpeningDayStillPosts() throws Exception {
    account = lateAccount();
    verify(pending("336.00", "0.00", "2001-03-01")).andExpect(status().isOk());
    assertThat(movements("CUSTOMER_PAYMENT")).hasSize(1);
}
```

Add `refundPaidBeforeAccountOpenedIsNotPosted` (copy `refundPayoutPostsOut`, pay out with `paidOn` before the late account's opening date; expect no `REFUND` movement, one `CASH_NOT_POSTED` audit on the order). In `PurchasingPostingIT` add `supplierPaymentBeforeAccountOpenedIsNotPosted` (copy `supplierPaymentPostsAndDeleteReverses`' recording step; expect no `SUPPLIER_PAYMENT` movement, audit with `entity_type = 'SUPPLIER_PAYMENT'`, and that deleting the payment afterwards returns 2xx with still no movements).

- [ ] **Step 2: Run and see them fail**

Run: `./gradlew --no-daemon test --tests '*SalesPostingIT' --tests '*PurchasingPostingIT'`
Expected: the new tests FAIL with 422 "Cannot be before the account opened on 2001-03-01."

- [ ] **Step 3: Implement**

In `SourcePostingListeners` inject `CashAccountRepository` and `AuditLog`. Add
`private boolean countedInOpening(long accountId, LocalDate on, String entityType, long entityId, String verb)` — returns true (after writing `audit.record(AuditAction.CASH_NOT_POSTED, entityType, entityId, summary, null)`) only when the account exists, is not archived, and `on.isBefore(openingDate)`; otherwise false so `posting.post` runs and keeps today's errors. Summary: `"<verb> <on>, before <account name> opened on <openingDate>: counted in its opening balance, not posted."` with verb `Received` (payment), `Paid` (refund, supplier payment). Call it first in the three listeners: payment → (`"ORDER"`, `orderId`), refund → (`"ORDER"`, `orderId`), supplier payment → (`"SUPPLIER_PAYMENT"`, `paymentId`). The zero-cash early return in the payment listener stays first. Ad spend listeners are unchanged.

- [ ] **Step 4: Run and see them pass**

Run: `./gradlew --no-daemon test --tests '*SalesPostingIT' --tests '*PurchasingPostingIT' --tests '*CashPostingIT' --tests '*CashEntriesIT'`
Expected: PASS (manual entries before opening still rejected in `CashEntriesIT`).

- [ ] **Step 5: Commit**

`git commit -m "fix(accounting): money moved before an account opened counts in its opening balance, not posted"`

### Task 2: Payment terms and shipping methods as Settings lists (spec §4, tables + API)

**Files:**
- Create: `src/main/resources/db/migration/V36__settings_lists.sql`
- Create in `src/main/java/ph/thecoffeejunkie/crm/settings/`: `PaymentTerm.java`, `PaymentTermRepository.java`, `PaymentTerms.java`, `PaymentTermController.java`, `PaymentTermRequest.java`, `PaymentTermResponse.java`, `ShippingMethod.java`, `ShippingMethodRepository.java`, `ShippingMethods.java`, `ShippingMethodController.java`, `ShippingMethodSaveRequest.java`, `ShippingMethodResponse.java`
- Modify: `src/main/java/ph/thecoffeejunkie/crm/shared/ErrorCode.java`, `audit/AuditAction.java`
- Test: `src/test/java/ph/thecoffeejunkie/crm/settings/SettingsListsIT.java`

**Interfaces:**
- Produces (public, used by Tasks 3–5):
  - `public record PaymentTermResponse(long id, String name, int days, boolean archived, long version)`
  - `public record ShippingMethodResponse(long id, String name, boolean archived, long version)`
  - `PaymentTerms`: `List<PaymentTermResponse> list(boolean includeArchived)`, `PaymentTermResponse get(long id)` (NOT_FOUND if missing), `PaymentTermResponse requireActive(long id)` (`PAYMENT_TERM_ARCHIVED` 422 if archived), `Map<Long, PaymentTermResponse> byIds(Collection<Long>)`, `long defaultId()` (lowest active id), `Optional<Long> idByName(String)` (case-insensitive, trimmed, active or archived)
  - `ShippingMethods`: `list`, `get`, `requireActive(long id)` (`SHIPPING_METHOD_ARCHIVED`), `String name(Long id)` (null for null), `Map<Long, String> names(Collection<Long>)`, `Optional<Long> idByName(String)`
  - Requests: `PaymentTermRequest(@NotBlank @Size(max = 40) String name, @NotNull @PositiveOrZero @Max(365) Integer days, Long version)`, `ShippingMethodSaveRequest(@NotBlank @Size(max = 40) String name, Long version)`; both trim the name in the compact constructor.
  - Endpoints: `/api/payment-terms`, `/api/shipping-methods` — `GET` (`hasAnyRole('ADMIN','SALES','WAREHOUSE','ACCOUNTANT')`, `includeArchived` honoured for ADMIN only), `POST` (201), `PUT /{id}`, `POST /{id}/archive`, `POST /{id}/restore` (ADMIN).
  - `ErrorCode.PAYMENT_TERM_EXISTS`, `SHIPPING_METHOD_EXISTS` (409), `PAYMENT_TERM_ARCHIVED`, `SHIPPING_METHOD_ARCHIVED` (422).
  - Audit actions `PAYMENT_TERM_SAVED`, `SHIPPING_METHOD_SAVED` (archive/restore reuse `ARCHIVED`/`UPDATED`).

Mirror `customers/LeadSource*` (entity with `@Version`, `archived_at`, STALE_VERSION on version mismatch, duplicate-name check by `lower(name)`).

- [ ] **Step 1: Write the migration**

`V36__settings_lists.sql`: create `payment_term(id bigint generated by default as identity primary key, name varchar(40) not null, days integer not null check (days between 0 and 365), archived_at timestamptz, version bigint not null default 0)` with a unique index on `lower(name)`; `shipping_method` the same without `days`. Seed with explicit ids: payment terms `(1,'Due on Receipt',0),(2,'Net 15',15),(3,'Net 30',30),(4,'Net 60',60)`; shipping methods `(1,'Lalamove'),(2,'CAPEX'),(3,'AP Cargo'),(4,'Moreta Shipping Lines'),(5,'Drop&Go'),(6,'Self Pickup')`. Then `select setval(pg_get_serial_sequence('payment_term','id'), 4)` and `…('shipping_method','id'), 6)`.

- [ ] **Step 2: Write failing `SettingsListsIT`**

Tests (admin/sales/warehouse users via the usual fixture `user(...)` + `as(...)` pattern):
- `seededTermsAndMethods`: GET `/api/payment-terms` as SALES → contains `{id:1,name:"Due on Receipt",days:0}` … `{id:4,"Net 60",60}`; GET `/api/shipping-methods` as WAREHOUSE → 6 names in id order.
- `adminAddsRenamesArchivesRestoresTerm`: POST `{name:"Net 45",days:45}` → 201; PUT with new name/days and version → 200; archive → GET default list excludes it, `includeArchived=true` as ADMIN includes it; restore → back.
- `duplicateNameIs409`: POST `{name:" net 30 ",days:30}` → 409 `PAYMENT_TERM_EXISTS`; same for shipping `"lalamove"` → `SHIPPING_METHOD_EXISTS`.
- `nonAdminCannotWrite`: SALES POST → 403.
- `daysOutOfRangeIs400`: `days:-1` and `days:366` → 400.
- `staleVersionIs409`.
Clean up rows with id > 4 / > 6 after each test.

- [ ] **Step 3: Run, expect FAIL** — `./gradlew --no-daemon test --tests '*SettingsListsIT'` (404s).

- [ ] **Step 4: Implement entities, services, controllers, error codes** per Interfaces.

- [ ] **Step 5: Run, expect PASS**, then update the OpenAPI snapshot (Global Constraints) and `--tests '*SecurityMatrixTest'` (add the new endpoints to its matrix if it enumerates endpoints).

- [ ] **Step 6: Commit** — `feat(settings): payment terms and shipping methods lists`

### Task 3: Customers, orders and deliveries use the lists (spec §4, switch)

**Files:**
- Create: `src/main/resources/db/migration/V37__settings_lists_switch.sql`
- Delete: `customers/PaymentTerms.java`, `shared/ShippingMethod.java`
- Modify (main): `customers/Customer.java`, `CustomerRequest.java`, `CustomerResponse.java`, `CustomerSalesProfile.java`, `CustomerSheets.java`, `Customers.java`; `leads/LeadService.java`; `sales/SalesOrder.java`, `OrderRequest.java`, `OrderResponse.java`, `OrderService.java`, `OrderFingerprint.java`, `InvoiceService.java`, `QuoteDocument.java`, `PortalOrderResponse.java`, `PortalOrderService.java`, `CustomerStatusMails.java`; `fulfilment/DeliveryOrder.java`, `DeliveryOrderController.java`, `DeliveryOrderResponse.java`, `DeliveryRequest.java`, `DeliveryService.java`, `ShippingMethodRequest.java`, `DeliveryMailView.java`, `DocumentController.java`
- Modify (tests): every fixture/IT listed by `grep -rln "DUE_ON_RECEIPT\|NET_15\|NET_30\|NET_60\|payment_terms\|preferredShipping\|preferred_shipping\|shipping_method\b\|LALAMOVE\|SELF_PICKUP" src/test` (≈22 files incl. `SalesFixture`, `InsightsFixture`, `OrdersIT`, `CustomersIT`, `OrderFingerprintTest`, `SalesSchemaIT`)
- Test: `src/test/java/ph/thecoffeejunkie/crm/settings/SettingsListsSwitchIT.java`

**Interfaces:**
- Consumes: Task 2 `PaymentTerms`, `ShippingMethods`, `PaymentTermResponse`.
- Produces:
  - `Customer.paymentTermId: long`, `Customer.shippingMethodId: Long`; `SalesOrder.paymentTermId: long`; `DeliveryOrder.shippingMethodId: Long`.
  - `CustomerRequest`: `Long paymentTermId` (null → `PaymentTerms.defaultId()` on create, keep on update), `Long shippingMethodId`. `CustomerResponse` / `CustomerSalesProfile`: `long paymentTermId, String paymentTermName, int paymentTermDays, Long shippingMethodId, String shippingMethodName`.
  - `OrderRequest.paymentTermId: Long` (null = customer's). `OrderResponse` and `PortalOrderResponse`: `long paymentTermId, String paymentTermName, int paymentTermDays`.
  - `DeliveryRequest` / `ShippingMethodRequest`: `Long shippingMethodId`; `DeliveryOrderResponse`: `Long shippingMethodId, String shippingMethodName`.
  - `InvoiceService.issueFor`: `dueDate = today + term.days()`, snapshot `paymentTerms` = term name.

- [ ] **Step 1: Write the migration**

`V37__settings_lists_switch.sql`: add `customer.payment_term_id bigint not null default 1 references payment_term`, `sales_order.payment_term_id bigint not null default 1 references payment_term`, `customer.shipping_method_id bigint references shipping_method`, `delivery_order.shipping_method_id bigint references shipping_method`; fill them with `case` maps from the old codes (`DUE_ON_RECEIPT`→1, `NET_15`→2, `NET_30`→3, `NET_60`→4; `LALAMOVE`→1, `CAPEX`→2, `AP_CARGO`→3, `MORETA_SHIPPING_LINES`→4, `DROP_AND_GO`→5, `SELF_PICKUP`→6); drop `customer.payment_terms`, `sales_order.payment_terms`, `customer.preferred_shipping`, `delivery_order.shipping_method` (their CHECKs go with them). Indexes on the two `sales_order`/`customer` FK columns.

- [ ] **Step 2: Write failing `SettingsListsSwitchIT`**

- `customerCreatedWithoutTermGetsDefault`: POST customer without `paymentTermId` → response `paymentTermId 1`, `paymentTermName "Due on Receipt"`.
- `customerWithArchivedTermIsRefused`: archive a new term, POST customer with it → 422 `PAYMENT_TERM_ARCHIVED`; same for shipping → `SHIPPING_METHOD_ARCHIVED`.
- `orderTakesCustomersTermAndInvoiceDueFollowsDays`: customer on Net 30 (id 3), create + confirm order, issue invoice → `dueDate` = Manila today + 30, invoice snapshot `paymentTerms` = `"Net 30"`.
- `editKeepsArchivedTermWhenUnchanged` (Review Focus 2): draft on a term that is then archived; PUT the order with the same `paymentTermId` → 200; with a different archived id → 422.
- `renamedTermShowsNewNameOnOldRecords`: rename term 3 → customer response shows new name.
- `importMatchesNamesIgnoringCase`: import sheet row with `paymentTerms "net 30"` and shipping `"lalamove"` → ids 3 and 1; unknown `"Net 99"` → row error containing `Net 99`; blank → id 1.

- [ ] **Step 3: Run, expect FAIL / compile errors** — `./gradlew --no-daemon test --tests '*SettingsListsSwitchIT'`.

- [ ] **Step 4: Implement**

Replace every enum use with ids; responses read names/days through `PaymentTerms.byIds` / `ShippingMethods.names` for lists (no per-row queries). `requireActive` only when the submitted id differs from the stored one. `OrderFingerprint` appends `paymentTermId`. Audit `changes.field("paymentTermId", …)` / `("shippingMethodId", …)`. `CustomerSheets` header names stay `paymentTerms` and `preferredShipping`; export writes names, import uses `idByName` with the row error `"Unknown payment terms: <value>"` / `"Unknown shipping method: <value>"`. Quote PDF, invoice snapshot, delivery documents, delivery mail and status mails use names.

- [ ] **Step 5: Update test fixtures and ITs**, replacing enum strings with ids (SQL fixtures may simply omit `payment_term_id` and rely on default 1).

- [ ] **Step 6: Run the full suite** — `./gradlew --no-daemon test`. Expected: PASS except the known `ModularityTest` baseline failures (compare to `origin/master`; no new cycle involving `settings`).

- [ ] **Step 7: Update the OpenAPI snapshot, commit** — `feat: customers, orders and deliveries pick terms and shipping from Settings lists`

### Task 4: Order profit for admins (spec §3 Profit)

**Files:**
- Create: `src/main/java/ph/thecoffeejunkie/crm/sales/OrderProfit.java` (record), `OrderProfits.java` (service)
- Modify: `sales/OrderController.java`
- Test: `src/test/java/ph/thecoffeejunkie/crm/sales/OrderProfitIT.java`

**Interfaces:**
- Consumes: `OrderAccess.findVisible(long id, Scope s)`, `Catalog.info(Collection<Long>) -> Map<Long, ProductInfo>` (`ProductInfo.cost()`).
- Produces: `public record OrderProfit(BigDecimal sales, BigDecimal cost, BigDecimal profit, BigDecimal marginPct, int linesWithoutCost, boolean estimate)`; `GET /api/orders/{id}/profit` with `@PreAuthorize("hasRole('ADMIN')")`; `OrderProfit OrderProfits.of(Scope s, long orderId)`.

Line net (Java mirror of `InsightsQueries.LINE_NET`): `(netTotal ?? lineTotal) × netGoods / (total − shippingFee)`, where `netGoods = vatableSales + vatExemptSales + zeroRatedSales − (vat > 0 ? round(shippingFee / 1.12, 2) : shippingFee)`; zero when `total − shippingFee` is 0. All results scale 2 HALF_UP; `marginPct` = profit × 100 / costed-lines sales, scale 2, null when no costed line or costed sales is 0. `estimate` = status `DRAFT` or `QUOTED`, and then cost comes from `ProductInfo.cost()` instead of `unitCost`.

- [ ] **Step 1: Write failing `OrderProfitIT`** (SalesFixture; reuse `marginIsExVatAndWithoutShipping`'s numbers):
- `confirmedOrderProfitIsExVatWithoutShipping`: VATable 1,120 line, cost 600, shipping 112, confirmed → `sales 1000.00, cost 600.00, profit 400.00, marginPct 40.00, linesWithoutCost 0, estimate false`.
- `uncostedLineCountsInSalesNotProfit`: add a line without cost → `linesWithoutCost 1`, profit unchanged, sales includes it.
- `draftUsesCatalogCostAsEstimate`: draft, catalog cost 500 → `estimate true`, cost from catalog.
- `profitOfShippingOnlyOrderIsZero` (Review Focus 4): all zeros, `marginPct` null, no exception.
- `repGets403`: SALES user who owns the order → 403.

- [ ] **Step 2: Run, expect FAIL** — `--tests '*OrderProfitIT'`.
- [ ] **Step 3: Implement** per Interfaces.
- [ ] **Step 4: Run, expect PASS**; update OpenAPI snapshot; `--tests '*SecurityMatrixTest'`.
- [ ] **Step 5: Commit** — `feat(sales): order profit for admins`

### Task 5: Change payment terms after confirm (spec §3 Payment terms)

**Files:**
- Create: `src/main/java/ph/thecoffeejunkie/crm/sales/ChangeTermsRequest.java`
- Modify: `sales/OrderAction.java` (add `CHANGE_TERMS`), `OrderStateMachine.java` (allow in CONFIRMED, RELEASED, FULFILLED), `OrderService.java`, `OrderController.java`, `InvoiceService.java`, `audit/AuditAction.java` (add `PAYMENT_TERMS_CHANGED`)
- Test: `src/test/java/ph/thecoffeejunkie/crm/sales/ChangeTermsIT.java`

**Interfaces:**
- Consumes: Task 3 `SalesOrder.paymentTermId`, `PaymentTerms.requireActive/get`, `InvoiceService.active(SalesOrder)`.
- Produces: `record ChangeTermsRequest(@NotNull Long paymentTermId, @NotNull Long version, @NotBlank @Size(max = 500) String reason)`; `PUT /api/orders/{id}/payment-terms` ADMIN-only returning `OrderResponse`; `OrderService.changeTerms(Scope, long id, ChangeTermsRequest) -> OrderResponse`; `InvoiceService.retime(SalesOrder o, PaymentTermResponse term)` (package-private; sets active invoice `dueDate` = Manila date of `issuedAt` + `term.days()` and `customerSnapshot.paymentTerms` = `term.name()`).

Audit summary exactly: `"Payment terms " + old.name() + " → " + new.name() + ": " + reason`. Same term as current → 422 `INVALID_STATE` "Pick a different term.". Draft/quoted → 422 via the state machine (they use the normal edit).

- [ ] **Step 1: Write failing `ChangeTermsIT`**:
- `confirmedOrderWithInvoiceRetimesDueDate`: Net 15 order, invoice issued (set `issued_at` to 2001-02-01 Manila via jdbc), change to Net 30 → order `paymentTermId 3`; invoice `due_date 2001-03-03`; snapshot label `Net 30`; audit row `PAYMENT_TERMS_CHANGED` with summary `Payment terms Net 15 → Net 30: customer asked`.
- `changeTermsWithoutInvoiceOnlyAudits` (Review Focus 5).
- `cancelledOrderIsRefused`, `draftIsRefused` → 422.
- `archivedTermIsRefused` → 422 `PAYMENT_TERM_ARCHIVED`.
- `blankReasonIs400`, `repGets403`, `staleVersionIs409`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run, expect PASS**; also `--tests '*OrderStateMachine*' --tests '*OrdersIT'`; update OpenAPI snapshot.
- [ ] **Step 5: Commit** — `feat(sales): admins change payment terms after confirm`

### Task 6: Day period and sales/profit trend (spec §2)

**Files:**
- Modify: `insights/Period.java`, `InsightsQueries.java`, `InsightsService.java`, `AdminInsights.java`
- Test: create `src/test/java/ph/thecoffeejunkie/crm/insights/PeriodTest.java`; modify `AdminInsightsIT.java`

**Interfaces:**
- Produces:
  - `Period.parse` accepts `"day"` → `Period("day", d, d.plusDays(1))`; `previous()` for day = one day back. Error message becomes `"Pick a day, week, month or year within the last 24 months."`.
  - `record TrendPoint(LocalDateTime bucket, BigDecimal sales, BigDecimal profit) implements Serializable` nested in `AdminInsights`.
  - `AdminInsights`: replace `List<DayAmount> collectedTrend` with `List<TrendPoint> trend` and `List<BigDecimal> collectedSpark` (same position).
  - `InsightsQueries.trend(Period p) -> List<TrendPoint>`; `collectedTrend` becomes `List<BigDecimal> collectedSpark(Period p)` with hour buckets for `day`.

Bucket expression (Manila): `date_trunc('<unit>', ts at time zone 'Asia/Manila')` with unit `hour` (day), `day` (week, month), `month` (year); Java walks `p.from().atStartOfDay()` to `p.to().atStartOfDay()` in the same steps, filling zeros. `sales = sum(LINE_NET)`, `profit = sum(LINE_NET - l.unit_cost * l.qty) filter (where l.unit_cost is not null)`, both over `order_line l` + `SOLD_IN_MONTH`, scaled via `money(...)`. `AdminInsights.to` stays `p.to().minusDays(1)` (equals `from` for a day).

- [ ] **Step 1: Write failing tests**
- `PeriodTest`: `dayIsOneManilaDay` (`parse("day","2026-12-03")` → from 12-03 to 12-04), `dayPreviousIsYesterday`, `dayOutsideWindowIsRejected` (25 months back and tomorrow → `INSIGHTS_BAD_MONTH`), with a fixed `Clock` at 2026-12-04 Manila.
- `AdminInsightsIT`: replace `trendFollowsThePeriod` with `trendHasSalesAndProfitPerDay` (month view: length = days in month; the day an order was confirmed carries its `sales`/`profit`; year view: 12 points); add `dayTrendBucketsByManilaHour` (Review Focus 3: orders confirmed 09:15 and 23:30 Manila on one day, one line without cost → 24 points, `trend[9].sales`/`profit` and `trend[23]` correct, `trend[0]` zero, `collectedSpark.length()` 24); add `dayComparesWithYesterday` (`collectedPrev` = yesterday's collected).
- [ ] **Step 2: Run, expect FAIL** — `--tests '*PeriodTest' --tests '*AdminInsightsIT'`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run, expect PASS**; update OpenAPI snapshot.
- [ ] **Step 5: Commit** — `feat(insights): day view, sales and gross profit trend`

---

## Frontend (`C:\Users\The Coffee Junkie\Documents\Codes\crm-dashboard-ui-settings-lists`)

Every frontend task starts with `OPENAPI_PATH=../crm/crm-settings-lists/openapi.json npm run gen:api` and ends with `npx tsc -b`, `npm run lint`, `npm test`, commit, `graphify update .`.

### Task 7: Settings pages for the two lists

**Files:**
- Create: `src/features/admin/PaymentTermsPage.tsx`, `ShippingMethodsPage.tsx`, `src/features/admin/listsApi.ts`
- Modify: `src/features/admin/NameListPage.tsx` (optional `withDays` prop), `src/app/router.tsx`, `src/app/shell/nav.ts`, `nav.test.ts`
- Test: `src/features/admin/PaymentTermsPage.test.tsx`

**Interfaces:**
- Produces (`listsApi.ts`): `listKeys = {terms: ["payment-terms"], shipping: ["shipping-methods"]}`; `fetchPaymentTerms(includeArchived?)`, `savePaymentTerm(id|undefined, {name, days, version?})`, `archivePaymentTerm`, `restorePaymentTerm`, and the four shipping equivalents; hooks `usePaymentTerms()` / `useShippingMethods()` returning active lists (`staleTime: 5 min`); `termLabel(t?: {paymentTermName?: string}|null)`.
- `NameListPage` prop `withDays?: boolean`: adds a numeric "Days" input (0–365) beside name when adding/renaming, shows "· N days" after each name, and sends `days` in `save`.
- Routes `/admin/payment-terms`, `/admin/shipping-methods`; nav entries "Payment terms", "Shipping methods" next to "Lead sources", `roles: ["ADMIN"]`. Intros: "Terms you can give customers and orders. Archived terms stay on old records but can't be picked." / "How customers receive their orders. Archived methods stay on old records but can't be picked." Taken codes `PAYMENT_TERM_EXISTS`, `SHIPPING_METHOD_EXISTS`.

- [ ] Step 1: failing test `PaymentTermsPage.test.tsx` — renders seeded rows with "· 30 days"; adding "Net 45" with days 45 POSTs `{name:"Net 45",days:45}`; duplicate shows "That term already exists.".
- [ ] Step 2: run `npx vitest run src/features/admin/PaymentTermsPage.test.tsx` → FAIL.
- [ ] Step 3: implement. Step 4: run → PASS. Step 5: commit `feat(settings): payment terms and shipping methods pages`.

### Task 8: Pickers read the lists

**Files:**
- Modify: `src/features/customers/customerSchema.ts` (remove `PAYMENT_TERMS`, `SHIPPING_METHODS`, `shippingLabel`; `paymentTermId: z.string()`, `shippingMethodId: z.string().optional()`), `CustomerDrawer.tsx`, `CustomerPage.tsx`, `CustomersPage.tsx`, `src/features/sales/OrderWorkspace.tsx`, `LinesTab.tsx`, `ShipFromCard.tsx`, `src/features/fulfilment/DeliveryOrderPage.tsx`, and any other file `npx tsc -b` flags after regen (lead conversion, portal order view)
- Test: update `CustomerDrawer.test.tsx`, `OrderWorkspace.test.tsx`, `LinesTab.test.tsx` mocks to the id/name fields

**Interfaces:** Consumes Task 7 hooks. Pickers list active entries plus the record's current one when it is archived (labelled "(archived)"). Displays use `paymentTermName` / `shippingMethodName` from responses. Order edits send `paymentTermId: order.paymentTermId`.

- [ ] Step 1: update tests to expect selects populated from mocked `/payment-terms` and `/shipping-methods`, and a customer on an archived term showing "Net 90 (archived)".
- [ ] Step 2: run → FAIL. Step 3: implement. Step 4: `npx tsc -b && npm test` → PASS. Step 5: commit `feat: customer, order and delivery pickers use Settings lists`.

### Task 9: Order profit card and terms change

**Files:**
- Create: `src/features/sales/ProfitCard.tsx`, `ChangeTermsDialog.tsx`
- Modify: `src/features/sales/api.ts` (`fetchOrderProfit(id)`, `changeOrderTerms(id, body)`, key `orderKeys.profit(id)`), `OrderWorkspace.tsx`
- Test: `src/features/sales/ProfitCard.test.tsx`, `ChangeTermsDialog.test.tsx`

**Interfaces:** `ProfitCard({orderId})` renders only when `hasRole(me, "ADMIN")` (the query is not even sent otherwise); shows Sales, Cost, Profit, Margin %, badge "Estimate" when `estimate`, "N lines have no cost" when > 0, footnote "Before returns". `ChangeTermsDialog({order, onClose})`: term select (active terms, current excluded), required "Reason" textarea, submits `{paymentTermId, version, reason}`, invalidates the order and profit queries. Pencil on the terms row appears for admins when status ∈ CONFIRMED, RELEASED, FULFILLED.

- [ ] Step 1: failing tests — admin sees "Profit ₱400.00" and "40.00%"; sales user sees no card and no request to `/profit`; draft shows "Estimate"; dialog blocks submit without a reason and PUTs the body.
- [ ] Step 2: run → FAIL. Step 3: implement. Step 4: run → PASS. Step 5: commit `feat(sales): profit card and change terms dialog`.

### Task 10: Dashboard Day view and sales/profit chart

**Files:**
- Modify: `src/features/insights/PeriodPicker.tsx` (`PeriodUnit` adds `"day"`; UNITS `Day, Week, Month, Year`; `periodOptions("day")` = last 731 days newest first, labels like `Thu, Dec 3, 2026` + " (today)"), `PeriodPicker.test.ts`, `AmountBars.tsx` (optional `series2?: {name: string; points: number[]}` drawn as a second series with legend; colours brand + green token), `parts.tsx` (`Bars` passes it through), `AdminDashboard.tsx`, `AdminDashboard.test.tsx`, `api.ts`

**Interfaces:** Section title `Sales and gross profit by hour|day|month`; hour labels `h A` (e.g. `9 AM`), day/month labels unchanged (`trendLabel`). HeroStat spark uses `collectedSpark`. "vs yesterday" for the day unit's previous label.

- [ ] Step 1: failing tests — `periodOptions("day","2026-12-04")[0]` is `{value:"2026-12-04", label:"Fri, Dec 4, 2026 (today)"}` and has 731 entries; dashboard with a day payload renders the "Sales and gross profit by hour" heading, 24 categories, and "vs yesterday".
- [ ] Step 2: run → FAIL. Step 3: implement. Step 4: run → PASS. Step 5: commit `feat(insights): day view and sales vs gross profit chart`.

### Task 11: Finish

- [ ] Backend full suite `./gradlew --no-daemon test` (only baseline `ModularityTest` failures); frontend `npx tsc -b && npm run lint && npm test && npm run build`.
- [ ] `graphify update .` and refresh `graphify-out/obsidian` in both worktrees; commit `chore(graphify): refresh graph` in each.
- [ ] Hand back to the user for merge/PR (never push or merge unasked).
