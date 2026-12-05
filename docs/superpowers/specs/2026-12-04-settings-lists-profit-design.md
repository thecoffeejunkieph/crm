# Settings lists, order profit, day dashboard, pre-opening payments — design

Date: 2026-12-04 · Branch: `feature/settings-lists-profit` (backend `crm/crm`, frontend `crm-dashboard-ui`), from `origin/master`.

## Intent

The owner wants four things from the CRM:

1. Payments recorded before accounting existed can be verified again (today they are stuck).
2. The admin dashboard shows gross profit next to sales, and can look at a single day.
3. An admin sees how much an order makes, and can change an order's payment terms at any point.
4. Payment terms and customers' shipping methods are lists the admin maintains in Settings, not fixed in code.

Success: an old payment verifies and settles its order without distorting cash balances; the dashboard answers "what did we sell and make today/this week, hour by hour or day by day"; reps never see cost-derived figures.

Order of delivery: section 1 (payments) first, it can ship alone; then 2, 3, 4.

## 1. Payments received before a cash account opened

**Problem.** Verifying a payment posts a cash movement into the chosen account through `CashPosting.post`, which rejects any date before the account's `openingDate` ("Cannot be before the account opened on …"). Every payment received before accounting was set up fails this.

**Rule.** Money that moved before an account opened is already in that account's opening balance. Posting it again would count it twice.

**Change.** In `accounting/SourcePostingListeners`, for the automatic source postings — `PaymentVerified`, `RefundPaid`, `SupplierPaymentRecorded` — when the event's date is before the chosen account's `openingDate`:

- post no cash movement and skip the period check;
- write an audit entry on the source record: `Received <date>, before <account> opened on <openingDate>: counted in its opening balance, not posted.` (wording adapted for refunds and supplier payments).

The account must still exist and be active; the source action (verify, pay refund, record supplier payment) completes as normal — order settled, rep notified, commission credited.

Unchanged: manual cash entries (`CashEntryService`) still reject dates before the opening date; postings on or after the opening date behave exactly as today, including the closed-month check. `SupplierPaymentDeleted` already reverses nothing when nothing was posted.

**Tests.** Integration: account opened 2026-10-01; verify a payment received 2026-09-12 → order paid, no `cash_movement` rows for it, audit line present. Same shape for a paid refund and a supplier payment. Existing test that a manual entry before opening is rejected stays green.

## 2. Admin dashboard: day filter, sales and gross profit chart

**Day unit.** `insights/Period.parse` accepts `day`: `from` = the date, `to` = next day (Manila). `previous()` for `day` = the day before. Same 24-month window and error as the other units. Only `GET /api/insights/admin` uses this parser.

**Trend.** `AdminInsights.collectedTrend: List<DayAmount>` is replaced by `trend: List<TrendPoint>` where `TrendPoint(LocalDateTime bucket, BigDecimal sales, BigDecimal profit)`.

- `sales` = sum of `LINE_NET` (after-discount line amount, ex-VAT) of lines on orders in `CONFIRMED|RELEASED|FULFILLED`, bucketed by `confirmed_at` in Manila — the `SOLD_IN_MONTH` basis already used by top products.
- `profit` = sum of `LINE_NET - unit_cost * qty` over lines with a `unit_cost` — the Gross margin tile's basis. Not reduced by returns (same as the tile).
- Buckets: hour for `day`, day for `week`/`month`, month for `year`; empty buckets included as zero, oldest first (`generate_series`).

The Collected stat tile keeps its sparkline, fed by a separate `collectedSpark: List<BigDecimal>` from the existing collected-per-bucket query (extended to hours for `day`).

Cost-derived figures stay confined to the admin response.

**Frontend.** `PeriodPicker` gains a Day tab (date input, ‹ › steppers, same limits). `AdminDashboard` section "Sales and gross profit by hour/day/month" renders two bars per bucket with a legend; hour labels `9 AM`, day and month labels as today.

**Tests.** `Period` unit tests for `day` parse/previous/limits. `AdminInsightsIT`: two orders confirmed in different hours of one day, one line without cost → hourly buckets carry the right sales and profit, 24 buckets total. Frontend: picker test for Day, dashboard test renders both series.

## 3. Orders: profit (admins only) and payment terms at any time

### Profit

`GET /api/orders/{id}/profit`, `ADMIN` only, kept out of `OrderResponse` so non-admins never receive cost data.

Response `OrderProfit(BigDecimal sales, BigDecimal cost, BigDecimal profit, BigDecimal marginPct, int linesWithoutCost, boolean estimate)`:

- `sales` = goods after discounts, ex-VAT, excluding shipping (the dashboard's `LINE_NET` basis), all lines;
- `cost` = Σ `qty × unitCost` over lines with a cost; `profit` = Σ (`LINE_NET − qty × unitCost`) over those same lines, so an uncosted line never shows as pure profit; `marginPct` = `profit` / costed lines' sales, null when no line has a cost;
- confirmed/released/fulfilled orders use the line's `unitCost` snapshot; draft/quoted use the current catalog cost and set `estimate = true`;
- returns are not subtracted.

Frontend: a "Profit" card in the order workspace sidebar, rendered only for admins; shows "Estimate" for drafts/quotes, "N lines have no cost" when applicable, and "before returns".

### Payment terms after confirm

Draft and quoted orders: unchanged, terms stay part of the normal order edit (`OrderRequest.paymentTermId`).

Confirmed, released, fulfilled: new `OrderAction.CHANGE_TERMS` allowed in those three statuses (not cancelled). Endpoint `PUT /api/orders/{id}/payment-terms`, `ADMIN` only, body `{paymentTermId, version, reason}` with `reason` required.

- The term must be active.
- If the order has an active invoice: `dueDate = issue date (Manila) + term.days`, and the invoice's `customerSnapshot.paymentTerms` label is updated, so the PDF, statements, aging and overdue follow.
- Audit: `Payment terms <old> → <new>: <reason>`.
- No approval impact (the approval fingerprint is checked only at confirm).

Frontend: pencil on the terms row of the order workspace (admins, after confirm) opens a dialog with the term picker and a reason field.

**Tests.** `OrderProfitIT`: admin gets figures; sales rep gets 403; draft is `estimate`. `ChangeTermsIT`: confirmed order with invoice → due date recomputed, audit written; cancelled → rejected; archived term → rejected; non-admin → 403.

## 4. Settings lists: payment terms and shipping methods

Modelled on `customers/LeadSource` (entity, controller, archive/restore).

**Tables** (next migration after `V35`):

- `payment_term(id, name unique, days integer >= 0, archived_at, version)` seeded: Due on Receipt/0, Net 15/15, Net 30/30, Net 60/60.
- `shipping_method(id, name unique, archived_at, version)` seeded: Lalamove, CAPEX, AP Cargo, Moreta Shipping Lines, Drop&Go, Self Pickup.

**Data migration.** `customer.payment_terms` → `customer.payment_term_id` (not null, FK); `sales_order.payment_terms` → `sales_order.payment_term_id` (not null, FK); `customer.preferred_shipping` → `customer.shipping_method_id` (nullable FK); `delivery_order.shipping_method` → `delivery_order.shipping_method_id` (nullable FK). Each old code maps to its seeded row; old columns and their CHECK constraints are dropped. Enums `PaymentTerms` and `ShippingMethod` are deleted.

**Rules.** Archive, never delete. Archived entries are hidden from pickers but keep showing on records that use them. Editing a term's days affects only invoices issued afterwards (issued invoices store their due date); a terms change on a confirmed order goes through section 3.

**API.**

- `GET /api/payment-terms`, `GET /api/shipping-methods` — any staff user, `?includeArchived=true` for Settings.
- `POST`, `PUT /{id}`, `POST /{id}/archive`, `POST /{id}/restore` — `ADMIN` only.
- Requests carry `paymentTermId` / `shippingMethodId` instead of the enum fields (customers, leads conversion, orders, delivery orders, `ShippingMethodRequest`). Responses add `paymentTermId`, `paymentTermName`, `paymentTermDays`, `shippingMethodId`, `shippingMethodName`. Name these records uniquely (springdoc nested-record collisions).
- A new customer without a term gets the first active term by id (Due on Receipt after seeding); an order without a term takes the customer's, as today.

**Customer import sheet.** Matches term and shipping method by name, case-insensitive; blank term → default term; unknown name → row error naming the value.

**Documents and mail.** Invoice PDF, delivery documents and customer status mails read the names from the tables.

**Frontend.** Settings gets "Payment terms" (name, days) and "Shipping methods" (name) pages styled like Lead sources. The `PAYMENT_TERMS` and shipping constants are replaced by queries; customer drawer, customer page, customers table, order workspace, delivery pages, and any portal screen that shows terms or shipping use them. `customerSchema` takes ids instead of the enum.

**Tests.** Migration IT: seeded rows exist, existing customers/orders/deliveries map to the right ids. Controller IT: admin CRUD, archive hides from default list, non-admin write → 403, duplicate name → 409. Existing customer, order, invoice, import and delivery ITs updated to ids.

## Out of scope

- Supplier `paymentTermsDays` stays a plain number of days.
- Net profit (after expenses) on the dashboard; returns in order profit or the trend.
- Reps changing terms after confirm.

## Process notes

- After backend API changes: `gradlew test --tests '*OpenApiSnapshotTest' -DupdateSnapshot=true`, then `npm run gen:api` in the frontend.
- Refresh graphify (`graphify update .`) and the Obsidian export in both repos after code changes.
- `ModularityTest` already fails on the baseline; compare against the base commit before blaming a change.
