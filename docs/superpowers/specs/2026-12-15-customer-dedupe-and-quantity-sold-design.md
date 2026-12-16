# Customer de-duplication, merge, and quantity sold

Date: 2026-12-15. Branch: `feature/customer-dedupe` in both repos, from `origin/master`.

## Intent

Several sales executives add customers, and the same customer ends up in the system more than once. The goal is one
record per real customer: stop new duplicates when they are added, and give admins a way to merge existing ones so all
orders sit under one customer. Separately, the owner wants to see units sold per product, and the Today card moved out
of the way.

Success means:

- A customer or contact cannot be saved with an email that belongs to another active customer.
- The rep who is blocked learns which customer it is and who handles it.
- An admin can merge two customers, and every order, balance and report then shows one customer.
- Units sold per product appear on the dashboard and in the product report.

### Decisions made with the user

- A blocked rep sees the existing customer's name and rep, but cannot open the record.
- After a merge, the kept customer's rep takes over. The other rep loses access to the moved orders but keeps the sales
  credit. The admin can choose the rep during the merge.
- Merging moves the records. It has no undo.

## 1. Quantity sold

**Rule, for both places:** units on order lines whose order is `CONFIRMED`, `RELEASED` or `FULFILLED` and was confirmed
in the period, minus units on refund lines whose refund was paid in the period. The number can be negative when a
period has more returns than sales.

**Dashboard.** `AdminInsights.ProductRow` gains `qty`, and the Top products row reads "1,250 sold · ₱900.00 margin".
The ranking stays by revenue. The user's main checkouts hold an uncommitted version of exactly this change. Reproduce
it on the branch and leave those checkouts alone.

**Product report.** `ReportRow` gains `soldQty`, filled only for product rows and null on "Shipping". The product tab
gets a sortable "Sold" column for admins and reps. The existing rep filter applies, through the order's `rep_id`.

- The report's money is payments received, while units follow confirmed orders. A product sold but not yet paid for
  therefore gets a row with ₱0 collected. A row is dropped only when both values are zero.
- The product tab shows its empty state only when it has no rows. Today it is hidden whenever there are no payments.
- The note under the table explains the two rules.

## 2. Today card

`TodayCard` moves to the bottom of `AdminDashboard` and `SalesDashboard`. It stays outside the loading branch, so it
still appears if the figures fail to load. `WarehouseDashboard` does not use it and is unchanged.

## 3. Required, unique email

### The check

One method in `Customers` guards every path. Given a normalised email (trimmed, lower case) and the customer being
saved, it looks for another active customer that has the email as its business email or on an active contact.

| Path | Behaviour |
|---|---|
| Create customer (form) | Email required and checked |
| Lead conversion to a new customer | Email required and checked, also when the lead has none |
| CSV import | A blank, taken or repeated-in-file email is a row error, on the dry run too |
| Edit customer | Checked only when the email changes |
| Add or edit contact (staff) | Checked when new or changed |
| Add or edit contact (portal) | Same check, generic message |

- A contact may share its own customer's business email.
- Two active contacts still cannot share an email, even within one customer. The existing unique index stays.
- Archived customers and contacts do not count.
- Customers that already share a real email keep working until merged, because an unchanged email is not rechecked.
- The lead form's duplicate warning also starts matching contact emails, so it agrees with this check.

### Messages

The error is `DUPLICATE` (409) with a field error on `email`.

- Staff: "Already a customer: Acme Café, handled by Sam Reyes." With no rep: "Already a customer: Acme Café, no rep
  assigned." If several match, the oldest is named.
- Portal: "This email is already in use." It never names another customer.

### Simultaneous saves

Existing duplicates rule out a unique index. Before checking, the save takes a transaction-scoped Postgres advisory
lock on the email, so a second save waits and then sees the first.

### Placeholder emails

Migration `V39` sets `customer-<id>@placeholder.invalid` on every customer with a null or blank email, archived ones
included. `.invalid` is a reserved domain that can never receive mail.

- The server rejects a placeholder address on any save, unless it is the customer's own current one.
- The app shows "No email yet" in place of a placeholder. CSV and XLSX exports leave it blank.
- The edit form shows an empty email field with the hint "No email yet". Leaving it empty keeps the placeholder, so a
  rep can change a phone number without knowing the email.
- Nothing sends mail to a customer's business email today. Mail goes to contacts, and contacts never get placeholders.

The column stays nullable. The application enforces the rule on every path; a `NOT NULL` constraint would mainly
affect test fixtures that insert rows directly.

## 4. Merge customers

### Screen

An admin opens the customer to keep and chooses **⋯ → Merge duplicate**.

1. Search for and pick the duplicate, using the existing customer search. The kept customer is not offered.
2. Review both customers side by side, the number of records of each type that will move, and the rep. The rep defaults
   to the kept customer's and can be changed to any active sales user. If the duplicate has a different rep, a warning
   says that rep will lose access to the moved orders.
3. Confirm. The button names both customers, and the text says this cannot be undone.

The duplicate's page then shows "Merged into Acme Café" with a link.

### API

- `GET /api/customers/{id}/merge-preview?duplicateId=` returns both customers' details and the counts.
- `POST /api/customers/{id}/merge` takes `duplicateId`, `repId`, and both customers' versions. It returns the kept
  customer.

Both are admin only. The merge is refused when the two are the same customer, either is archived, the rep is not an
active sales user, or either version is stale. Request and response records need schema names that are unique across
the API.

### What happens, in one transaction

Both customer rows are locked in id order first.

| Data | Result |
|---|---|
| Orders | Moved. Invoices, payments, refunds and deliveries follow their order. `rep_id` is unchanged. |
| Contacts | Moved, archived ones included |
| Delivery addresses | Moved. The kept customer's default wins; the duplicate's is used only if the kept has none. |
| Deals | Moved. Open ones go to the chosen rep. |
| Follow-ups | Moved. Open ones held by either customer's previous rep go to the chosen rep. |
| Leads | Moved |
| Customer files | Moved |
| History | Stays with the duplicate. Both customers get a merge entry. |
| Duplicate | Archived, with the new column `customer.merged_into_id` set (`V39`) |

If the chosen rep is nobody, open deals and follow-ups keep their current owner.

**Versions.** Every moved row with a `version` column has it increased. Someone who had an order open during the merge
then gets the usual "changed by someone else" error, instead of saving it back under the duplicate.

**Details.** The kept customer's values win. These blanks are filled from the duplicate: business name, TIN, address,
phone, email (a placeholder counts as blank), social media, source, delivery method and original lead. Notes are
joined, with the duplicate's under a "Merged from …" line. Type, payment terms, tax treatment and credit limit always
stay the kept customer's. A blank credit limit means a cash customer, so it is not filled.

**Duplicate's email.** If it is real, differs from the kept email and is not on any active contact, it becomes a
contact on the kept customer, with portal access and invoices off. The duplicate check therefore still catches it.

**Approvals.** An order's approval is tied to its customer, so moving an order invalidates it. Pending approvals on
moved orders and their invoices are cancelled. Unfinished orders are checked again, against the combined balance, at
the next confirm or release.

**Portal.** Sessions of moved contacts end after commit, because a session carries the customer id. They sign in again
and see all the merged orders.

**Dashboards** are cached for 60 seconds, so top customers can lag a merge by up to a minute.

### Where the code lives

A new `CustomerMerge` class in the `customers` package does the moves with plain SQL, as the follow-up and insight
modules already do across tables. This avoids new dependencies from `customers` on the sales, deals and lead modules.

### Known limit

An order that a rep is creating for the duplicate at the very moment of a merge can land on the archived duplicate. An
admin can still see it there. This is accepted as rare.

## Testing

Backend integration tests:

- Quantity: net of returns on the dashboard and report, sold but unpaid products, and the rep filter.
- Email: each path in the table above, against both business and contact emails, in mixed case; own-customer sharing;
  archived customers ignored; an unchanged shared email still saves; portal wording; two simultaneous saves.
- Placeholders: the backfill, rejection on create, unchanged on edit, and blank in exports.
- Merge: every record type moves; blanks, notes and the extra contact; rep access before and after with `rep_id`
  unchanged; stale order save rejected; approvals cancelled; sessions ended; each refusal.
- **Coverage guard:** a test reads the database's foreign keys to `customer` and fails if the merge does not handle
  one. A future table cannot be forgotten silently.
- The endpoint security matrix covers both new endpoints.

Frontend tests: the Sold column, Today card position, required email and its error, placeholder display and edit, and
the merge dialog. Finish with a check of the running app at desktop and phone widths.

## Delivery notes

- After API changes, regenerate `openapi.json` and the frontend types, and refresh graphify and its Obsidian export in
  both repos.
- `master` is at `V38`. The unmerged `feature/price-list` branch already needs its `V36` and `V37` renumbered, and must
  now go after `V39`.
- When this merges, the user's uncommitted quantity edits become redundant. Their `application.properties` contains a
  plain-text SMTP password, which must not be committed. This work does not touch that file.

## Out of scope

Undoing a merge, merging more than two customers at once, a list of suspected duplicates, matching on phone or name,
and bulk collection of missing emails.
