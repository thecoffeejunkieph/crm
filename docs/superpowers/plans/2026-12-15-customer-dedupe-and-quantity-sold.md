# Customer De-duplication, Merge and Quantity Sold Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Stop duplicate customers by email, let admins merge existing ones, and show units sold per product.

**Architecture:** A `CustomerEmails` component owns the email rule and every save path calls it. A `CustomerMerge` service moves rows with plain SQL in one transaction, and reuses the `CustomerReassigned` event to hand over open work. Quantity is added to the two existing insight queries. The frontend follows the regenerated API types.

**Tech Stack:** Spring Boot, JPA + JdbcTemplate, Flyway, Postgres, Testcontainers; React, TypeScript, TanStack Query, react-hook-form + zod, vitest.

**Spec:** `docs/superpowers/specs/2026-12-15-customer-dedupe-and-quantity-sold-design.md`

## Global Constraints

- Backend worktree `Codes/crm/crm-customer-dedupe`, frontend worktree `Codes/crm-dashboard-ui-customer-dedupe`. Both on `feature/customer-dedupe` from `origin/master`.
- Never edit, stash or commit anything in the main checkouts `crm/crm` and `crm-dashboard-ui`. They hold the user's uncommitted work.
- The migration is `V39__customer_dedupe.sql`.
- Placeholder email, exactly: `customer-<id>@placeholder.invalid`.
- Staff message: `Already a customer: <name>, handled by <rep>.` or `Already a customer: <name>, no rep assigned.`
- Portal message: `This email is already in use.`
- Merge endpoints are admin only.
- New request and response records need simple names that are unique across the whole API (springdoc merges same-named schemas).
- Every table wrapper with `overflow-x-auto` also has `relative`.
- Orient with `graphify query` before reading source.

### Commands

Gradle, from the backend worktree in Git Bash. Run it in the foreground with a timeout of at most 600000 ms:

```bash
export JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:/Users/Public/gtmp
./gradlew --no-daemon test --tests '*CustomersIT'
```

After any API change:

```bash
./gradlew --no-daemon test --tests '*OpenApiSnapshotTest' -DupdateSnapshot=true
```

Frontend types, from the frontend worktree:

```bash
OPENAPI_PATH=../crm/crm-customer-dedupe/openapi.json npm run gen:api
```

`ModularityTest` already fails on `master`. Compare its output with `master` instead of expecting green.

## Review Focus

1. **The kept customer's rep is no longer active.** The admin must choose a rep. The merge must not silently unassign the customer. (Task 6)
2. **The same email is saved at once as a customer and as another customer's contact.** Exactly one save succeeds. (Task 2)
3. **Chained merges: A into B, then B into C.** A's page links to C, not to the archived B. (Task 4)
4. **The Merge button is pressed twice.** The second request is refused and nothing moves twice. (Task 4)
5. **An exported customer file is imported again.** Customers without an email give a clear row error, not a failed upload. (Task 3)

## File Structure

| File | Responsibility |
|---|---|
| `insights/InsightsQueries.java`, `AdminInsights.java` | Dashboard quantity |
| `insights/ReportQueries.java`, `ReportService.java`, `ReportRow.java` | Report quantity |
| `db/migration/V39__customer_dedupe.sql` | Placeholder backfill, email index, `merged_into_id` |
| `customers/CustomerEmails.java` (new) | The email rule: lock, lookup, wording, placeholders |
| `customers/CustomerMerge.java` (new) | Preview and merge |
| `customers/CustomerMergeRequest.java`, `CustomerMergePreview.java`, `CustomerMergeCounts.java` (new) | API records |
| UI `features/customers/email.ts` (new) | Placeholder detection and display |
| UI `features/customers/MergeCustomerDialog.tsx` (new) | The merge screen |

Java paths are under `src/main/java/ph/thecoffeejunkie/crm/`, tests under `src/test/java/ph/thecoffeejunkie/crm/`.

---

### Task 1: Quantity sold (backend)

**Files:**
- Modify: `insights/AdminInsights.java`, `insights/InsightsQueries.java` (`topProducts`), `insights/ReportRow.java`, `insights/ReportQueries.java`, `insights/ReportService.java` (`products`), `openapi.json`
- Test: `insights/AdminInsightsIT.java`, `insights/ReportsIT.java`

**Interfaces:**
- Produces: `AdminInsights.ProductRow(long productId, String name, BigDecimal revenue, BigDecimal margin, BigDecimal qty)`; `ReportRow` with `BigDecimal soldQty` added as the last component.

- [ ] **Step 1: Write the failing dashboard assertions.** In `topProductsByRevenue` add `$.topProducts[0].qty` = 2. In `topProductsSubtractReturnedLine` add `$.topProducts[0].qty` = 1.

- [ ] **Step 2: Write the failing report tests** in `ReportsIT`. Use `f.set(order, "confirmed_at", Timestamp)` to place orders in November 2026 and query `by=product&from=2026-11-01&to=2026-11-30`:

```java
// soldQtyIsNetOfReturns: line of qty 5 confirmed in range, one refundLine (qty 1) on a refund paid in range
.andExpect(jsonPath("$.rows[?(@.id==" + p + ")].soldQty").value(contains(4.0)))
// soldButUnpaidProductIsListed: confirmed order, no payment
.andExpect(jsonPath("$.rows[?(@.id==" + p + ")].soldQty").value(contains(3.0)))
.andExpect(jsonPath("$.rows[?(@.id==" + p + ")].collected").value(contains(0.0)))
// quoteIsNotSold: status QUOTED, so there is no row for the product
.andExpect(jsonPath("$.rows[?(@.id==" + p + ")]").isEmpty())
// paidInRangeButConfirmedEarlier: collected > 0 and soldQty 0
// soldQtyFollowsRepFilter: repA's report has repA's units only; repB's product is absent
// shippingRowHasNoQty: the row named "Shipping" has soldQty null
```

- [ ] **Step 3: Run** `--tests '*AdminInsightsIT' --tests '*ReportsIT'`. Expected: the new assertions fail on the missing fields.

- [ ] **Step 4: Implement the dashboard quantity.** In `topProducts`, sum `l.qty` in the sales subquery and `rl.qty` in the refund subquery, and select `coalesce(s.qty, 0) - coalesce(b.qty, 0) qty`.

- [ ] **Step 5: Implement the report quantity.** Add to `ReportQueries`:

```java
record ProductSold(long id, String name, BigDecimal qty) {}
/** Units on orders confirmed in range, less units on refunds paid in range; same rule as the dashboard. */
List<ProductSold> soldByProduct(ReportRange r, RepFilter f)
```

Sold orders have status `CONFIRMED`, `RELEASED` or `FULFILLED`, and `confirmed_at` in `[start, end)`. Refunds have status `PAID`, and `paid_at` in the range. `f.sql()` applies to both halves. In `ReportService.products`, join the two lists by product id. Drop a row only when money and quantity are both zero. Sort by collected descending, then name.

- [ ] **Step 6: Run the same tests.** Expected: PASS.

- [ ] **Step 7: Update the OpenAPI snapshot and commit:** `feat(insights): units sold on top products and the product report`

---

### Task 2: Email rule on customers and contacts

**Files:**
- Create: `src/main/resources/db/migration/V39__customer_dedupe.sql`, `customers/CustomerEmails.java`
- Modify: `customers/CustomerRequest.java`, `customers/Customers.java`, `openapi.json`
- Test: create `customers/CustomerEmailIT.java`, `customers/CustomerDedupeBackfillIT.java`. Update request bodies in `CustomersIT`, `CustomerSourceIT`, `PortalAuthIT`, `SettingsListsSwitchIT`, `LeadConvertIT`

**Interfaces:**
- Produces:

```java
@Component class CustomerEmails {
    static final String PLACEHOLDER_DOMAIN = "@placeholder.invalid";
    static String normalise(String email);          // trim + lower case
    static boolean isPlaceholder(String email);     // null-safe
    /** Why this email cannot be used for customer selfId (null = new), in staff wording; empty when free. */
    Optional<String> problem(String email, Long selfId);
    /** Locks the email for this transaction, then throws if it cannot be used. */
    void require(String email, Long selfId, boolean portal);
}
```

- [ ] **Step 1: Write the migration.**

```sql
-- One customer per email (spec 2026-12-15). Existing duplicates rule out a unique index; CustomerEmails enforces it.
UPDATE customer SET email = 'customer-' || id || '@placeholder.invalid' WHERE email IS NULL OR trim(email) = '';
CREATE INDEX customer_email_idx ON customer (lower(email));
ALTER TABLE customer ADD COLUMN merged_into_id bigint REFERENCES customer(id);
CREATE INDEX customer_merged_into_idx ON customer (merged_into_id);
```

- [ ] **Step 2: Write `CustomerDedupeBackfillIT`,** following the scratch-database pattern in `LeadSourceBackfillIT`. Migrate to 38 and insert customers with emails null, `' '`, `'a@b.ph'`, and one archived with null. Migrate to the latest. Expect placeholders `customer-<id>@placeholder.invalid` on the first, second and fourth, and `a@b.ph` unchanged.

- [ ] **Step 3: Write `CustomerEmailIT`.** Create through the API as admin or rep, reusing the helper style of `CustomersIT`. Each test asserts the status, and for duplicates `$.code` = `DUPLICATE`, `$.errors[0].field` = `email` and the exact `$.errors[0].message`:

| Test | Setup and action | Expected |
|---|---|---|
| `emailIsRequired` | create with a missing or blank email | 400, error on `email` |
| `duplicateBusinessEmailNamesCustomerAndRep` | rep B creates with rep A's customer email in capitals | 409, `Already a customer: <name>, handled by <rep A's name>.` |
| `duplicateOfUnassignedCustomer` | admin-created, unassigned | 409, `Already a customer: <name>, no rep assigned.` |
| `duplicateOfContactEmail` | email is on another customer's active contact | 409, staff message |
| `contactEmailOfAnotherCustomerRefused` | add a contact with another customer's business email | 409, staff message |
| `contactMayShareOwnCustomersEmail` | add a contact with its own customer's email | 200 |
| `archivedCustomersDoNotCount` | archive the first, create again | 200 |
| `archivedContactsDoNotCount` | archive the contact, create with its email | 200 |
| `sharedEmailStillSavesWhenUnchanged` | two SQL-seeded customers share an email; edit one's phone | 200 |
| `changingToATakenEmailRefused` | edit to another customer's email | 409 |
| `placeholderRefusedOnCreate` | `x@placeholder.invalid` on a customer, then on a contact | 400, `Enter a real email address.` |
| `ownPlaceholderKeptOnEdit` | SQL-seeded placeholder sent back with a new phone | 200, phone changed |
| `portalContactGetsGenericMessage` | portal contact adds an email used by another customer, as business email and as contact email | 409, `This email is already in use.`; body contains neither the other customer's nor the rep's name |
| `simultaneousCreatesLetOneThrough` | two threads create with one email | one 200, one 409 |
| `simultaneousCustomerAndContactLetOneThrough` | one thread creates a customer, the other adds that email as another customer's contact | one 200, one 409 |

- [ ] **Step 4: Run** `--tests '*CustomerEmailIT' --tests '*CustomerDedupeBackfillIT'`. Expected: the backfill passes and the email tests fail.

- [ ] **Step 5: Implement `CustomerEmails`** with `JdbcTemplate` and `Users`.
  - The lock is `select pg_advisory_xact_lock(hashtextextended(?, 0))` on the normalised email.
  - The lookup takes the lowest-id active customer other than `selfId` whose `lower(email)` matches, or who has an active contact with that email.
  - A placeholder gives `VALIDATION_FAILED`. A taken email gives `DUPLICATE`. Both carry `errors: [{field: "email", message}]`.

- [ ] **Step 6: Call it from `Customers`.**
  - `CustomerRequest.email` becomes `@NotBlank @Email`.
  - `create` and `createForLead`: `require(email, null, false)`.
  - `update`: call `require` only when the normalised email differs from the stored one.
  - `addContact` and `updateContact`: call `require(email, customerId, portal)` before `requireEmailFree`, and on update only when the email changes. Pass `portal` as a parameter from the public staff and portal methods.
  - For portal callers, `requireEmailFree` and the unique-index fallback also use the portal message.
  - `matchContact`: the email condition also matches an active contact's email.

- [ ] **Step 7: Give every existing test request body a unique email,** built from the test's own `tag` and customer name. This includes an email column in the CSVs of `importMatchesNamesIgnoringCase`. Do not loosen any existing assertion.

- [ ] **Step 8: Run** `--tests 'ph.thecoffeejunkie.crm.customers.*' --tests '*PortalAuthIT' --tests '*SettingsListsSwitchIT' --tests 'ph.thecoffeejunkie.crm.leads.*'`. Expected: PASS.

- [ ] **Step 9: Update the OpenAPI snapshot and commit:** `feat(customers): email is required and unique across customers and contacts`

---

### Task 3: CSV import, export and lead conversion

**Files:**
- Modify: `customers/CustomerSheets.java`
- Test: create `customers/CustomerSheetsIT.java`. Modify `leads/LeadConvertIT.java`, `leads/LeadDuplicatesIT.java`

**Interfaces:**
- Consumes: `CustomerEmails.problem`, `isPlaceholder`, `normalise`.

- [ ] **Step 1: Write the failing tests.** Run each import case with `dryRun=true` and `dryRun=false`. Both must report `created` 0 and create no customer.

| Test | Expected |
|---|---|
| `blankEmailIsARowError` | `errors[0].row` 2, message starts with `email` |
| `takenEmailIsARowError` | the staff message from Task 2 |
| `emailRepeatedInFileIsARowError` | `A@x.ph` then `a@x.ph`: one error on row 3, `This email is repeated in the file.` |
| `exportLeavesPlaceholdersBlank` | the CSV does not contain `placeholder.invalid` |
| `exportedPlaceholderRowReimportsAsRowError` | importing that export gives 200 with an `email` row error for the blank one |

In `LeadConvertIT` add `convertWithoutEmailRefused` (400, lead stays open) and `convertWithTakenEmailRefused` (409 with the staff message, lead stays open). In `LeadDuplicatesIT` add `matchesCustomerContactEmail`.

- [ ] **Step 2: Run** the three test classes. Expected: the repeated-email, dry-run and export cases fail. The lead cases may already pass from Task 2; keep them as guards.

- [ ] **Step 3: Implement.** The `check` argument of `Sheets.importCsv` returns the repeated-in-file error, using a `HashSet` local to the call, or else `problem(email, null)`. The export writes null for a placeholder.

- [ ] **Step 4: Run the same tests.** Expected: PASS.

- [ ] **Step 5: Commit:** `feat(customers): email checks in import, blank placeholders in export`

---

### Task 4: Merge (backend)

**Files:**
- Create: `customers/CustomerMerge.java`, `customers/CustomerMergeRequest.java`, `customers/CustomerMergePreview.java`, `customers/CustomerMergeCounts.java`
- Modify: `customers/Customer.java` (`Long mergedIntoId`), `customers/CustomerResponse.java`, `customers/Customers.java` (make `toResponse(Customer)` and `revokeAfterCommit` package-private), `customers/CustomerController.java`, `customers/CustomerPermissions.java` (`canMerge()`: ADMIN), `audit/AuditAction.java` (`CUSTOMER_MERGED`), `SecurityMatrixTest.java`, `openapi.json`
- Test: create `customers/CustomerMergeIT.java`

**Interfaces:**
- Consumes: `CustomerEmails.isPlaceholder`, event `CustomerReassigned(long customerId, Long fromRepId, Long toRepId)`.
- Produces:

```java
/** repId null = leave the kept customer without a rep. */
public record CustomerMergeRequest(@NotNull Long duplicateId, Long repId, @NotNull Long version, @NotNull Long duplicateVersion) {}
record CustomerMergeCounts(long orders, long contacts, long addresses, long deals, long followUps, long leads, long files) {}
record CustomerMergePreview(CustomerResponse kept, CustomerResponse duplicate, CustomerMergeCounts counts) {}
// CustomerResponse gains, last: Long mergedIntoId, String mergedIntoName
// GET  /api/customers/{id}/merge-preview?duplicateId=  -> CustomerMergePreview
// POST /api/customers/{id}/merge                       -> CustomerResponse (the kept customer)
/** Every foreign key to customer, as "table.column". */
static final Set<String> HANDLED = Set.of("sales_order.customer_id", "customer_contact.customer_id",
        "customer_address.customer_id", "deal.customer_id", "follow_up.customer_id", "lead.customer_id",
        "customer.merged_into_id");
```

- [ ] **Step 1: Write the failing tests** in `CustomerMergeIT`. Seed with `SalesFixture` plus direct SQL for rows it lacks. Clear `merged_into_id` before its clean-up deletes customers.

| Test | Asserts |
|---|---|
| `previewCounts` | exact counts of active contacts, addresses and files, and of all orders, deals, follow-ups and leads; nothing changed |
| `movesEveryRecordType` | all seven types point to the kept customer, archived contacts included; attachments of subject `CUSTOMER` moved |
| `orderKeepsItsSalesCredit` | `sales_order.rep_id` unchanged |
| `keptRepSeesOrdersOtherRepDoesNot` | `GET /api/orders/{id}`: 200 for the chosen rep, 404 for the duplicate's rep |
| `openWorkGoesToChosenRep` | open deals and follow-ups reassigned; won deals and done follow-ups keep their owner |
| `choosingTheDuplicatesRep` | the kept customer is assigned to that rep and its own open work moves too |
| `fillsBlanksOnly` | a blank TIN, phone, source, shipping method and original lead are filled; a set address is kept |
| `neverTouchesTermsOrCreditLimit` | kept has a null limit, the duplicate 5000: stays null; type, payment terms and tax treatment unchanged |
| `joinsNotes` | `<kept notes>\n\nMerged from <duplicate name>:\n<duplicate notes>`; no extra line when the duplicate has none |
| `placeholderTakesDuplicatesRealEmail` | the kept customer gets the real email and no extra contact |
| `differentRealEmailBecomesAContact` | contact named after the duplicate, `portal_enabled` false, `receives_invoices` false; creating a customer with that email is then refused |
| `emailAlreadyOnAContactAddsNone` | the duplicate's contact carries its business email: one contact with it afterwards |
| `keptDefaultAddressWins` | one default, the kept customer's; with none on the kept, the duplicate's stays default |
| `staleOrderSaveIsRefused` | order version read before the merge, `PUT` after: 409 `STALE_VERSION`, `customer_id` is the kept customer |
| `pendingApprovalsAreCancelled` | pending requests on the moved order (`ORDER`, `ORDER_RELEASE`) and its `INVOICE` become `CANCELLED`; one on the kept customer's own order stays `PENDING` |
| `movedPortalContactIsSignedOut` | `SessionAdmin.revokeAll("contact:<id>")` called for the duplicate's contacts only (`@MockitoSpyBean`) |
| `duplicateIsArchivedAndLinked` | `archivedAt` set, `mergedIntoId` and `mergedIntoName` in the response; both histories have `CUSTOMER_MERGED` |
| `chainedMergeRelinks` | A into B, B into C: A's `mergedIntoId` is C |
| `secondIdenticalMergeRefused` | 422 `INVALID_STATE`, counts unchanged |
| `refusals` | same customer 422; archived kept or duplicate 422; admin-only user as `repId` 400 on `repId`; either version stale 409 `STALE_VERSION`; unknown id 404 |
| `failureMovesNothing` | a trigger created in the test makes the `lead` update fail: no order has moved |
| `everyForeignKeyToCustomerIsHandled` | foreign keys to `customer` from `information_schema` equal `CustomerMerge.HANDLED` |

Add both endpoints to `SecurityMatrixTest` as `A`.

- [ ] **Step 2: Run** `--tests '*CustomerMergeIT'`. Expected: compile failure, or 404s.

- [ ] **Step 3: Implement `CustomerMerge`:** `preview(Scope, long keptId, long duplicateId)` and `@Transactional merge(Scope, long keptId, CustomerMergeRequest)`. The order of work matters:

1. Refuse the same id. Lock both rows with `select id from customer where id in (?, ?) order by id for update`, then load both entities. Check existence, archived state, versions and rep, in that order.
2. If `repId` is not null, publish `CustomerReassigned(duplicateId, duplicate's rep, repId)`. If the kept customer's rep also changes, publish `CustomerReassigned(keptId, kept's rep, repId)`. Do this before moving rows, so each customer's open work follows its own previous rep. The listeners run in this transaction.
3. Collect the duplicate's active contact ids for step 7, and its order ids for step 5.
4. If the kept customer has an active default address, clear the duplicate's default. Then move the rows with SQL. Every `update` sets the customer column, and also `version = version + 1` and `updated_at = now()` where those columns exist. `attachment` has neither; match it on `subject_type = 'CUSTOMER'`. Point earlier `merged_into_id` links at the kept customer.
5. Set pending `approval_request` rows on the moved orders and their invoices to `CANCELLED`, with `version + 1`.
6. Fill the kept customer's blanks, join the notes, set the rep and handle the duplicate's email. Then set `archivedAt` and `mergedIntoId` on the duplicate. Save both with `saveAndFlush`.
7. Record `CUSTOMER_MERGED` on both customers, with the counts in the summary. Call `revokeAfterCommit` for each collected contact.

- [ ] **Step 4: Run** `--tests '*CustomerMergeIT' --tests '*SecurityMatrixTest' --tests '*CustomersIT'`. Expected: PASS.

- [ ] **Step 5: Run `ModularityTest`** and compare with `master`. Expected: no new violation that names `customers`.

- [ ] **Step 6: Update the OpenAPI snapshot and commit:** `feat(customers): merge a duplicate customer into another`

---

### Task 5: Dashboard and reports (frontend)

**Files:**
- Modify: `src/features/insights/AdminDashboard.tsx`, `SalesDashboard.tsx`, `src/features/reports/ReportsPage.tsx`, `src/api/schema.d.ts`
- Test: `src/features/insights/AdminDashboard.test.tsx`, `InsightsPage.test.tsx`, `src/features/reports/ReportsPage.test.tsx`

**Interfaces:**
- Consumes: `topProducts[].qty`, `ReportRow.soldQty`, `formatQty(v: string | number, unit?: string)` from `src/ui/numberFormat`.

- [ ] **Step 1: Create the worktree** from `crm-dashboard-ui`: `git worktree add --no-track -b feature/customer-dedupe ../crm-dashboard-ui-customer-dedupe origin/master`. Run `npm ci` in it, then generate the types.

- [ ] **Step 2: Write the failing tests.**

```tsx
// AdminDashboard.test.tsx; fixture product gets qty: 1250
expect(await screen.findByText("1,250 sold · ₱900.00 margin")).toBeTruthy();
// AdminDashboard.test.tsx and InsightsPage.test.tsx (as SALES); fetchToday mocked to {}
const today = await screen.findByRole("heading", {name: "Today"});
const other = await screen.findByRole("heading", {name: /^Top customers/});
expect(other.compareDocumentPosition(today) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
// ReportsPage.test.tsx, by=product, as ADMIN and as SALES; Beans soldQty: 12, Shipping undefined
expect(within(table).getByText("Sold")).toBeTruthy();
expect(within(table).getByText("12")).toBeTruthy();
// ReportsPage.test.tsx: PRODUCT with one sold row and zero payments shows the table, not the empty state
// ReportsPage.test.tsx: PRODUCT with no rows shows "No products sold or paid for in this period"
```

- [ ] **Step 3: Run** `npx vitest run src/features/insights src/features/reports`. Expected: the new tests fail.

- [ ] **Step 4: Implement.**
  - Both dashboards: `<div className="mt-4"><TodayCard .../></div>` becomes the last child, outside the loading branch.
  - Report: the "Sold" column sits after "Collected" for both roles, right aligned, formatted with `formatQty`, and "—" when null. Its total cell is blank, because units differ between products.
  - Skip the chart when no row has a collected amount above zero.
  - Note under the product table: "Sold counts units on orders confirmed in this period, less returns. Collected counts payments received, so the two can cover different orders."

- [ ] **Step 5: Run the same tests and `npx tsc -b`.** Expected: PASS.

- [ ] **Step 6: Commit:** `feat(insights): units sold, Today card at the bottom`

---

### Task 6: Email form and merge screen (frontend)

**Files:**
- Create: `src/features/customers/email.ts`, `src/features/customers/MergeCustomerDialog.tsx`
- Modify: `customerSchema.ts`, `CustomerDrawer.tsx`, `CustomerPage.tsx`, `CustomersPage.tsx`, `api.ts` (all in `src/features/customers/`)
- Test: create `MergeCustomerDialog.test.tsx`. Modify `customerSchema.test.ts`, `CustomerDrawer.test.tsx`, `CustomerPage.test.tsx`

**Interfaces:**
- Consumes: the Task 4 endpoints; `searchCustomers` from `../sales/api`; `fetchSalesReps`; `Combobox`, `Modal` and `Select` from `../../ui`.
- Produces:

```ts
// email.ts
export const isPlaceholder = (email?: string | null): boolean => !!email?.endsWith("@placeholder.invalid");
export const shownEmail = (email?: string | null): string | undefined; // undefined for a placeholder or blank
// api.ts
export const fetchMergePreview = (id: number, duplicateId: number): Promise<S["CustomerMergePreview"]>;
export const mergeCustomer = (id: number, body: S["CustomerMergeRequest"]): Promise<Customer>;
```

- [ ] **Step 1: Write the failing email tests.**
  - New customer, blank email: `Enter an email address.` and no POST.
  - A 409 whose `errors[0]` is on `email` shows its message under the field.
  - Editing a customer with a placeholder: the field is empty, the hint "No email yet" shows, and saving a new phone sends the placeholder back unchanged.
  - Editing a customer with a real email and clearing it: `Enter an email address.`
  - The customer page and list show "No email yet" for a placeholder and never the placeholder itself.

- [ ] **Step 2: Implement the email form.** The zod schema keeps `email` optional but valid. `CustomerDrawer` enforces "required" in `submit` with `setError`, since only it knows whether a placeholder is being kept. Mark the field required unless a placeholder is being kept. Add an email to existing drawer tests that save.

- [ ] **Step 3: Run** `npx vitest run src/features/customers src/features/leads`. Expected: PASS.

- [ ] **Step 4: Commit:** `feat(customers): required email with placeholder display`

- [ ] **Step 5: Write the failing merge tests.**
  - "Merge duplicate" is in the ⋯ menu for ADMIN, and absent for SALES and on archived customers.
  - The kept customer is not among the search results.
  - Picking a duplicate shows both names and the counts, for example "3 orders" and "1 contact". Types with a count of zero are left out.
  - The rep select starts on the kept customer's rep. With a different rep on the duplicate it shows: `Ana Cruz will no longer see the moved orders. They keep the sales credit.`
  - When the chosen rep is the duplicate's, the warning names the kept customer's rep instead and reads `… will no longer see this customer's orders. They keep the sales credit.`
  - The kept customer's rep is not among the active reps: the select shows "Choose a rep" and the merge button is disabled. Choosing the "No rep" option enables it and sends no `repId`.
  - Confirming posts `{duplicateId, repId, version, duplicateVersion}` from the preview. The button is disabled while the request runs.
  - A `STALE_VERSION` error keeps the dialog open and reloads the preview.
  - An archived, merged customer shows "Merged into Acme Café" linking to `/customers/<mergedIntoId>`.

- [ ] **Step 6: Implement `MergeCustomerDialog({customer, onClose})`.** Use the `Modal` and `Combobox` pattern of `ConvertLeadDialog`. The confirm button reads `Merge <duplicate> into <kept>`, above the line "This cannot be undone." On success, show the toast "Customers merged.", close, and invalidate every cached query, since orders, deals, follow-ups and dashboards all change.

- [ ] **Step 7: Run** the customers tests, `npx tsc -b` and `npm run lint`. Expected: PASS, with no new lint errors compared with `master`.

- [ ] **Step 8: Commit:** `feat(customers): merge duplicate customers`

---

### Task 7: Whole-feature verification

- [ ] **Step 1: Run the full suites:** `./gradlew --no-daemon test` as a background job in the controlling session, and `npm test` plus `npm run build` in the frontend. Expected: only failures that `master` also has. List any.

- [ ] **Step 2: Run the app locally** from both worktrees on free ports against the local dev database, after asking the user: starting the backend applies `V39` to that database, and their main checkout does not know that migration. If they decline, use a throwaway database.

- [ ] **Step 3: Check in the browser** at desktop width and 375 px, with test customers only: a duplicate add as a sales rep, editing a placeholder customer, a merge with two reps, the merged page, the Sold column and the Today card. No page scrolls sideways. Take screenshots.

- [ ] **Step 4: Refresh graphify and its Obsidian export** in both worktrees and commit `chore(graphify): refresh graph`.

- [ ] **Step 5: Report** the results, the two branches, and these notes for the user: `feature/price-list` must renumber its migrations after `V39`; their uncommitted quantity edits become redundant; the SMTP password must stay out of git.
