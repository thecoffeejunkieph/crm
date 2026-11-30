# Graph Report - crm-accounting  (2026-11-30)

## Corpus Check
- 839 files · ~371,320 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 18 file(s) not represented in the graph (top: .properties 6, (none) 4, .example 2)

## Summary
- 6977 nodes · 26996 edges · 265 communities (185 shown, 80 thin omitted)
- Extraction: 79% EXTRACTED · 21% INFERRED · 0% AMBIGUOUS · INFERRED: 5550 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `87a14d7f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CurrentActor
- org.springframework.web.bind.annotation.GetMapping
- org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
- org.springframework.transaction.annotation.Transactional
- Scope
- org.junit.jupiter.api.Test
- org.springframework.jdbc.core.JdbcTemplate
- AuditAction
- FollowUpRule
- Customers
- PurchaseOrderService
- jakarta.persistence.Entity
- .at
- InsightsQueries
- jakarta.servlet.http.HttpServletRequest
- .amount
- OrderService
- org.springframework.data.jpa.repository.JpaRepository
- CustomerStatusMailsIT
- .lead
- NotificationType
- java.time.YearMonth
- PdfRenderer
- DealsFixture
- .as
- Inventory
- LogRedactorTest
- .transition
- TwoFactorIT
- PortalAuthIT
- ReportRange
- DeliveryOrdersIT
- .receive
- Role
- PortalOrderService
- Task 2: Insights module, month parsing and sales targets
- RefundsIT
- DeliveryService
- ProductUnit
- ServiceCallLoggingIT
- OrderResponse
- org.springframework.context.annotation.Bean
- org.springframework.transaction.support.TransactionTemplate
- NotificationStreamsIT
- org.junit.jupiter.api.AfterEach
- .staff
- FollowUpService
- TransferService
- UserAdminIT
- PaymentStatus
- .run
- org.springframework.stereotype.Component
- ProblemDetailAdviceTest
- PaymentsIT
- .payout
- org.springframework.data.redis.core.StringRedisTemplate
- .toResponse
- TaxClass
- .record
- Catalog
- TotpService
- .create
- org.springframework.context.event.EventListener
- .customer
- .csrf
- ApprovalDecided
- ProductCategories
- LeadService
- TransfersIT
- .pdf
- OrderAction
- .issue
- UserAdminService
- .as
- Sheets
- LeadSources
- RateLimitFilterIT
- Task 1: Branch, dependencies, legacy removal, test harness
- ApprovalsIT
- SecurityMatrixTest
- PortalOrdersIT
- AccountingFixture
- SettingKey
- SendPurchaseOrderIT
- .product
- lombok.extern.slf4j.Slf4j
- .json
- AppUser
- V5__inventory_fulfilment.sql
- LoginIT
- AdjustmentsIT
- .followUp
- sales_order
- AttachmentService
- CacheConfig
- SettingsIT
- StockReadsIT
- AdSpendIT
- CatalogIT
- Review Focus
- Redesign #3 — Inventory & Fulfilment
- ProblemDetailAdvice
- .contains
- SupplierCreditIT
- .post
- IntegrationTest.java
- Part B — Frontend (`crm-dashboard-ui`)
- StorageServiceIT
- SupplierService
- app_user
- WarehousesIT
- SessionManagementIT
- QuoteRulesIT
- ProfitAndLossIT
- AttachmentsFixture
- CashFlowIT
- CategoryTargetsIT
- SuppliersIT
- Purchasing: supplier downpayment terms, PO document, resend
- AccountsIT
- ProfitAndLossQueries
- OpenApiSnapshotTest
- Task 13: Customers module (first scoped slice)
- FollowUpsIT
- CreditMemoIT
- Retail POS — Design
- Redesign #2 — Sales lifecycle
- UI polish bundle — design (2026-11-17)
- IdempotencyFilterIT
- .diff
- FollowUpEditIT
- TargetMilestonesIT
- ApprovalResponse
- PurchaseOrdersIT
- ReceivePurchaseOrderIT
- .detect
- NotificationStreams
- SourceType
- CustomerAddress
- SupplierResponse
- ApprovalType
- CustomerStatusMails
- Review Focus
- CashLine
- SettingKey.java
- PasswordResetIT
- .customers
- FollowUpReassignIT
- DealWonIT
- .from
- ExpenseIT
- Redesign #1 — Foundation
- ReportsIT
- SuggestionsIT
- Automatic follow-ups — design (2026-11-17)
- AttachmentAccess
- AttachmentsIT
- LeadSourcesIT
- BaselineSchemaIT
- SalesSchemaIT
- InventorySchemaIT
- PurchaseOrderDocumentIT
- ExpenseApprovalIT
- Purchasing: suppliers, credit limits, purchase orders, reorder suggestions
- Accounting: expenses, cash accounts, P&L, cash flow
- V33__accounting.sql
- LeadStatus
- AccountingSecurityIT
- CashEntriesIT
- SalesPostingIT
- PurchasingPostingIT
- AdPerformanceService
- V30__purchasing.sql
- Notifications Implementation Plan
- DealStalledRuleIT
- ReorderReminderIT
- LeadSourceBackfillIT
- lead
- MinioHealthIndicator
- Frontend (`crm-dashboard-ui`)
- AccountingBackfillIT
- Attachments (M-08) — design
- FollowUpQueries
- CustomerSourceIT
- transform.sql
- .address
- Leads (F-120) — design
- .idsForWarehouse
- package.json
- RestockRhythmTest
- TodayQueries
- WarehouseRepository
- FakeRule
- PaymentOverdueRuleIT
- ProductReorderFieldsIT
- 3. Order lifecycle
- .check
- MovementType
- follow_up
- migrate.py
- Part B — Frontend (`crm-dashboard-ui`)
- Part A — Backend (`crm`)
- Task 5: Duplicate warning
- Portal quote requests and reorder — design (2026-11-22)
- Per-category sales targets — design
- CategorySection
- CreateApprovalRequest
- .activeIdsWithRole
- RefundStatus
- deal
- Production cutover (P5-2)
- 9. Frontend (`crm-dashboard-ui`)
- Reports (F-172)
- Customer self-service profile — design (2026-11-22)
- CrmApplication
- EncryptionSecretsCheckTest
- ExpenseStatus
- .account
- V26__product_category.sql
- LeadConvertRequest
- Statements of account, AR aging and overdue reminders — design (2026-11-22)
- AccountKind
- PortalQuoteRequestsIT
- gradlew
- DocsDisabledTest
- OrderFingerprint
- customer_address
- SessionTransportIT
- ApprovalPushAfterCommitIT
- SalesTime
- attachment
- user_role
- 01-roles.sh
- Purchasing Terms and PO Document Implementation Plan
- LeadAssignRequest
- V12__follow_up_reminder_run.sql

## God Nodes (most connected - your core abstractions)
1. `Role` - 233 edges
2. `IntegrationTest` - 228 edges
3. `Scope` - 173 edges
4. `AuditAction` - 163 edges
5. `CurrentActor` - 162 edges
6. `AuditLog` - 156 edges
7. `ErrorCode` - 134 edges
8. `Customers` - 123 edges
9. `DomainException` - 119 edges
10. `PageQuery` - 99 edges

## Surprising Connections (you probably didn't know these)
- `Portal accept and decline` --references--> `ApprovalDecided`  [INFERRED]
  docs/superpowers/specs/2026-10-14-sales-lifecycle-design.md → src/main/java/ph/thecoffeejunkie/crm/approvals/ApprovalDecided.java
- `API` --references--> `AuditAction`  [INFERRED]
  docs/superpowers/specs/2026-11-05-leads-design.md → src/main/java/ph/thecoffeejunkie/crm/audit/AuditAction.java
- `API (portal, CUSTOMER only, scoped to the contact's company)` --references--> `ContactRequest`  [INFERRED]
  docs/superpowers/specs/2026-11-22-customer-self-service-design.md → src/main/java/ph/thecoffeejunkie/crm/customers/ContactRequest.java
- `4. Rules (each is one class in `followups/rules/`, implementing `AutoRule`)` --references--> `AutoRule`  [INFERRED]
  docs/superpowers/specs/2026-11-17-auto-follow-ups-design.md → src/main/java/ph/thecoffeejunkie/crm/followups/AutoRule.java
- `6. API` --references--> `FollowUpResponse`  [INFERRED]
  docs/superpowers/specs/2026-11-17-auto-follow-ups-design.md → src/main/java/ph/thecoffeejunkie/crm/followups/FollowUpResponse.java

## Import Cycles
- None detected.

## Communities (265 total, 80 thin omitted)

### Community 0 - "CurrentActor"
Cohesion: 0.03
Nodes (86): io.minio.MinioClient, java.util.regex.Pattern, org.springframework.boot.context.event.ApplicationReadyEvent, org.springframework.context.ApplicationEventPublisher, org.springframework.security.crypto.password.PasswordEncoder, org.springframework.stereotype.Service, org.springframework.transaction.PlatformTransactionManager, Approvals (+78 more)

### Community 1 - "org.springframework.web.bind.annotation.GetMapping"
Cohesion: 0.04
Nodes (47): org.springframework.http.HttpHeaders, org.springframework.http.HttpStatus, org.springframework.http.MediaType, org.springframework.http.ResponseEntity, org.springframework.security.access.prepost.PreAuthorize, org.springframework.security.web.csrf.CsrfToken, org.springframework.validation.annotation.Validated, org.springframework.web.bind.annotation.DeleteMapping (+39 more)

### Community 2 - "org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate"
Cohesion: 0.03
Nodes (35): Task 13: Frontend worktree, API types, Accounts screens, Expense lifecycle, org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate, AccountFlow, AccountingPeriod, AccountingPeriodRepository, AccountOption, AccountRequest (+27 more)

### Community 3 - "org.springframework.transaction.annotation.Transactional"
Cohesion: 0.05
Nodes (22): Global Constraints, UI Polish Bundle Implementation Plan, java.sql.ResultSet, org.springframework.data.domain.Sort, org.springframework.data.jpa.domain.Specification, org.springframework.transaction.annotation.Transactional, AuditChanges, AuditEventResponse (+14 more)

### Community 4 - "Scope"
Cohesion: 0.04
Nodes (33): Task 6: UI — api, list, drawer, nav, API, Candidate, ContactMatches, Match, Deal, DealController, ResponseEntity (+25 more)

### Community 5 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (19): Task 12: Revise confirmed orders, Task 6: Orders — create, edit, read, list, scope, history, Task 8: Confirm and the approval checks, Review Focus, Task 1: Backend sort infrastructure (`SortRequest`) applied to Orders and Customers, Task 2: Order search by customer name, Task 4: Frontend sorting (DataTable `sortKey`, `SortableHeader`, `useSortedRows`), Task 5: Image viewer (+11 more)

### Community 6 - "org.springframework.jdbc.core.JdbcTemplate"
Cohesion: 0.10
Nodes (18): com.fasterxml.jackson.databind.ObjectMapper, org.junit.jupiter.api.BeforeEach, org.springframework.cache.CacheManager, org.springframework.jdbc.core.JdbcTemplate, org.springframework.test.web.servlet.MockMvc, org.springframework.test.web.servlet.request.RequestPostProcessor, org.springframework.test.web.servlet.ResultActions, PeriodsIT (+10 more)

### Community 7 - "AuditAction"
Cohesion: 0.02
Nodes (96): AuditAction, ACCOUNT_LOCKED, AD_SPEND_SET, APPROVAL_CANCELLED, APPROVAL_DECIDED, APPROVAL_REQUESTED, ARCHIVED, ASSIGNMENT_CHANGED (+88 more)

### Community 8 - "FollowUpRule"
Cohesion: 0.05
Nodes (32): AutoRule, Candidate, FollowUpRule, DEAL_STALLED, FIRST_ORDER, PAYMENT_OVERDUE, QUOTE_CHASE, QUOTE_DECLINED (+24 more)

### Community 9 - "Customers"
Cohesion: 0.06
Nodes (17): ContactRequest, ContactResponse, Customer, CustomerAddresses, CustomerContact, CustomerContactRepository, CustomerRepository, CustomerRequest (+9 more)

### Community 10 - "PurchaseOrderService"
Cohesion: 0.06
Nodes (26): Global Constraints, CreditCheck, DraftFromSuggestionsRequest, PoReceiveLine, PoReceiveRequest, PoLineRequest, PoRequest, PoResendResponse (+18 more)

### Community 11 - "jakarta.persistence.Entity"
Cohesion: 0.05
Nodes (29): DealOrder.Key, Global Constraints, Refunds Implementation Plan, jakarta.persistence.Entity, jakarta.persistence.IdClass, jakarta.persistence.PreUpdate, jakarta.persistence.Table, org.hibernate.annotations.Immutable (+21 more)

### Community 12 - ".at"
Cohesion: 0.10
Nodes (11): Task 3: Sales rep dashboard, Task 4: Owner dashboard, Task 3: Product report with pro-rata split, Task 7: Dashboard style C and "See more", Review Focus, Task 2: Category progress on the rep dashboard (backend), Task 5: Admin editor for category targets (frontend), Task 6: Category progress card on the sales dashboard (frontend) (+3 more)

### Community 13 - "InsightsQueries"
Cohesion: 0.06
Nodes (34): Frontend (`crm-dashboard-ui`), Task 10: End-to-end smoke, Task 6: API module and target card, Task 7: Insights page for sales and warehouse, routing and nav, Task 8: Owner dashboard page, Task 9: Sales targets admin page, Task 5: Insights and reports net of refunds, API, in module `insights` (+26 more)

### Community 14 - "jakarta.servlet.http.HttpServletRequest"
Cohesion: 0.06
Nodes (27): Task 23: Customers screens, 4. Redaction — `shared/LogRedactor`, jakarta.servlet.FilterChain, jakarta.servlet.http.HttpServletRequest, jakarta.servlet.http.HttpServletResponse, org.springframework.beans.factory.annotation.Autowired, org.springframework.security.core.Authentication, org.springframework.security.web.context.HttpSessionSecurityContextRepository (+19 more)

### Community 15 - ".amount"
Cohesion: 0.04
Nodes (47): 1. Data model, 2. Lifecycle, 3. Money and payment status, 4. Insights, reports, dashboard, 5. Notifications, 6. Credit memo, 7. Frontend (`crm-dashboard-ui`), 8. Testing (+39 more)

### Community 16 - "OrderService"
Cohesion: 0.09
Nodes (12): Task 17: Order workspace — header, lines, totals, approvals, Task 1: Snapshots at confirm and the V10 migration, `PosService.checkout` — one `@Transactional`, The credited rep is the existing `sales_order.rep_id`, AutoConfirmListener, DeclineRequest, LineRequest, OrderRequest (+4 more)

### Community 17 - "org.springframework.data.jpa.repository.JpaRepository"
Cohesion: 0.06
Nodes (18): org.springframework.data.jpa.repository.JpaRepository, org.springframework.data.jpa.repository.JpaSpecificationExecutor, org.springframework.data.jpa.repository.Lock, org.springframework.data.jpa.repository.Modifying, org.springframework.data.jpa.repository.Query, CashTransferRepository, ExpenseRepository, OwnerEntryRepository (+10 more)

### Community 18 - "CustomerStatusMailsIT"
Cohesion: 0.09
Nodes (10): Task 7: PDF rendering, quote PDF and Send quote, Review Focus, Task 3: `CustomerStatusMails`: confirmed, payment received, payment rejected, Task 4: Dispatched and delivered emails, Task 4: Email the PO to the supplier on send, plus resend, jakarta.mail.internet.MimeMessage, PurchaseOrderMailIT, CustomerStatusMailsIT (+2 more)

### Community 19 - ".lead"
Cohesion: 0.08
Nodes (5): LeadConvertIT, LeadDuplicatesIT, LeadEditIT, LeadsFixture, LeadsIT

### Community 20 - "NotificationType"
Cohesion: 0.05
Nodes (37): Task 2: Stored notifications — entity, migration, `NotificationService`, Task 11: Notifications (carried over, re-keyed to users), Task 1: Notifications core — types, self-skip, multi-user send, unread filter, org.springframework.data.domain.Page, org.springframework.data.domain.Pageable, Notification, NotificationRepository, NotificationResponse (+29 more)

### Community 21 - "java.time.YearMonth"
Cohesion: 0.07
Nodes (20): Task 3: Ad performance page (`crm-dashboard-ui`), java.time.YearMonth, ExpenseFilter, AdSpendRequest, AdSpendRow, AdSpendSaved, CategoryTargetRequest, CategoryTargetRow (+12 more)

### Community 22 - "PdfRenderer"
Cohesion: 0.05
Nodes (21): com.microsoft.playwright.Browser, com.microsoft.playwright.Page, com.microsoft.playwright.Playwright, API (all under `/api/accounting`), jakarta.annotation.PreDestroy, CustomerSalesProfile, DocumentController, LabelController (+13 more)

### Community 23 - "DealsFixture"
Cohesion: 0.08
Nodes (7): Task 1: Table, create, list, get, summary, Task 3: Linking orders, DealEditIT, DealLinkIT, DealReassignIT, DealsFixture, DealsIT

### Community 24 - ".as"
Cohesion: 0.10
Nodes (3): Task 14: Missing-2307 report, customer order/invoice lists, final sweep, CustomerSelfServiceIT, ReportsIT

### Community 25 - "Inventory"
Cohesion: 0.09
Nodes (14): 3. Stock rules, Allocator, Reservation lifecycle (called from `OrderService`), Allocator, Inventory, Key, OrderStock, ReserveLine (+6 more)

### Community 26 - "LogRedactorTest"
Cohesion: 0.06
Nodes (23): Global Constraints, Logging Across the App Implementation Plan, Review Focus, Task 1: LogRedactor, Task 4: Files, levels and the loggers endpoint, Task 5: Secrets never logged, Task 6: UI — Ref on errors, dev console, java.lang.reflect.Method (+15 more)

### Community 27 - ".transition"
Cohesion: 0.12
Nodes (6): Task 11: Release, fulfil, cancel, Task 7: Sales integration, Task 5: Order lifecycle notifications, org.springframework.test.web.servlet.RequestBuilder, OrderStockIT, ReleaseCancelIT

### Community 28 - "TwoFactorIT"
Cohesion: 0.11
Nodes (8): Task 10: Identity — TOTP 2FA and recovery codes, jakarta.servlet.http.Cookie, javax.crypto.SecretKey, org.springframework.test.web.servlet.MvcResult, RecoveryCodesResponse, Totp, TotpTest, TwoFactorIT

### Community 29 - "PortalAuthIT"
Cohesion: 0.08
Nodes (13): Task 14: Portal identity (`portal` module), 3. Approvals on record pages, Backend, Frontend, org.springframework.session.FindByIndexNameSessionRepository, org.springframework.session.Session, Override, RedisSessionAdmin (+5 more)

### Community 30 - "ReportRange"
Cohesion: 0.10
Nodes (19): Task 1: Range parsing and error code, parse(), ReportBy, CUSTOMER, MONTH, PRODUCT, REP, Named (+11 more)

### Community 31 - "DeliveryOrdersIT"
Cohesion: 0.11
Nodes (12): Task 6: Delivery orders, Task 1: Events: `PaymentRejected`, `DeliveryDispatched`, `OrderDelivered.deliveryOrderId`, 2. Events, 3. Components, 4. Error handling, 5. Testing, Customer status emails — design (2026-11-18), Decisions (+4 more)

### Community 32 - ".receive"
Cohesion: 0.17
Nodes (6): Task 2: Ledger, reservations and the Allocator, Task 4: Low / out of stock and order short on reservation, LineStock, AllocatorIT, Line, ReservationsIT

### Community 33 - "Role"
Cohesion: 0.13
Nodes (13): org.springframework.security.authentication.UsernamePasswordAuthenticationToken, org.springframework.security.core.AuthenticatedPrincipal, org.springframework.security.core.authority.SimpleGrantedAuthority, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder, UserSummary, Role, ACCOUNTANT, ADMIN (+5 more)

### Community 34 - "PortalOrderService"
Cohesion: 0.08
Nodes (10): FileController, PaymentController, PaymentRepository, PaymentResponse, PaymentService, PortalOrderService, PortalProduct, PortalRefundResponse (+2 more)

### Community 35 - "Task 2: Insights module, month parsing and sales targets"
Cohesion: 0.08
Nodes (10): Backend (`crm/crm`), Dashboards (#4) Implementation Plan, Global Constraints, Review Focus, Task 2: Insights module, month parsing and sales targets, Task 4: Copy from last month includes category targets, InsightsMonth, CommissionTest (+2 more)

### Community 36 - "RefundsIT"
Cohesion: 0.15
Nodes (7): Review Focus, Task 2: Request, approve, reject, cancel, Task 3: Payout — stock, credit memo number, notification, Task 6: Order responses, security matrix, API snapshot, Task 7: Frontend, Environment, RefundsIT

### Community 37 - "DeliveryService"
Cohesion: 0.08
Nodes (21): DeliveryOrder, DeliveryOrderController, DeliveryOrderRepository, DeliveryLineResponse, DeliveryOrderResponse, DeliveryService, DeliveryStatus, CANCELLED (+13 more)

### Community 38 - "ProductUnit"
Cohesion: 0.05
Nodes (34): com.fasterxml.jackson.annotation.JsonInclude, ProductUnit, BOX, G, KG, L, M, ML (+26 more)

### Community 39 - "ServiceCallLoggingIT"
Cohesion: 0.08
Nodes (17): Task 2: Request line and business-step line, Task 3: Service calls and background IDs, Testing, org.junit.jupiter.api.extension.ExtendWith, org.springframework.boot.logging.LoggingSystem, org.springframework.boot.test.system.CapturedOutput, org.springframework.boot.test.system.OutputCaptureExtension, org.springframework.context.annotation.Import (+9 more)

### Community 40 - "OrderResponse"
Cohesion: 0.06
Nodes (23): Cost snapshot, Data model — `V10__insights.sql`, Decisions, Figures, Frontend — `crm-dashboard-ui`, Goal, Redesign #4 — Dashboards, Testing (+15 more)

### Community 41 - "org.springframework.context.annotation.Bean"
Cohesion: 0.09
Nodes (24): Task 3: REST + SSE endpoints, Global Constraints, Reports (F-172) Implementation Plan, org.springframework.boot.web.servlet.FilterRegistrationBean, org.springframework.context.annotation.Bean, org.springframework.context.annotation.Configuration, org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity, org.springframework.security.config.annotation.web.builders.HttpSecurity (+16 more)

### Community 42 - "org.springframework.transaction.support.TransactionTemplate"
Cohesion: 0.09
Nodes (14): Task 8: Scan resolver, QR labels, ledger check, org.springframework.context.ApplicationContext, org.springframework.core.env.Environment, org.springframework.test.context.event.ApplicationEvents, org.springframework.test.context.event.RecordApplicationEvents, org.springframework.transaction.support.TransactionTemplate, ReorderReminderSchedule, LabelsIT (+6 more)

### Community 43 - "NotificationStreamsIT"
Cohesion: 0.10
Nodes (14): Events (decided), Global Constraints, In-App Notifications Implementation Plan, Review Focus, Task 1: Live delivery — `NotificationStreams` + Redis fan-out, org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory, org.springframework.data.redis.connection.RedisConnectionFactory, org.springframework.data.redis.listener.RedisMessageListenerContainer (+6 more)

### Community 45 - ".staff"
Cohesion: 0.07
Nodes (20): Activity, FINANCING, INVESTING, OPERATING, TRANSFER, CashEntryResponse, CashTransferRequest, OwnerEntryKind (+12 more)

### Community 46 - "FollowUpService"
Cohesion: 0.10
Nodes (16): FollowUp, Bucket, DONE, OVERDUE, TODAY, UPCOMING, FollowUpDay, parse() (+8 more)

### Community 47 - "TransferService"
Cohesion: 0.12
Nodes (15): ReceiveLineRequest, ReceiveRequest, StockTransfer, StockTransferRepository, TransferController, TransferLineRequest, TransferRequest, TransferLineResponse (+7 more)

### Community 48 - "UserAdminIT"
Cohesion: 0.15
Nodes (5): Task 9: Identity — tokens, mail, invites, user admin, password reset, bootstrap, AcceptInviteRequest, ResetPasswordRequest, ResultActions, UserAdminIT

### Community 49 - "PaymentStatus"
Cohesion: 0.05
Nodes (33): Backend (`crm/crm`), Task 1: Sales channel and POS warehouse setting, Task 3: POS product list, Task 4: Checkout, Backend (`crm`), Decisions, Elsewhere, Endpoints — `PosController`, `ADMIN` and `SALES` (+25 more)

### Community 50 - ".run"
Cohesion: 0.16
Nodes (10): Task 3: Customer rules (RESTOCK, WIN_BACK, FIRST_ORDER) and the order-confirmed close, AutoFollowUps, FirstOrderRuleIT, FollowUpsFixture, ApplicationEventPublisher, PlatformTransactionManager, RestockRuleIT, ApplicationEventPublisher (+2 more)

### Community 51 - "org.springframework.stereotype.Component"
Cohesion: 0.11
Nodes (12): jakarta.annotation.PostConstruct, org.slf4j.Logger, org.springframework.core.task.TaskExecutor, org.springframework.stereotype.Component, org.thymeleaf.TemplateEngine, IdentityMailer, PortalMailer, PurchasingMailer (+4 more)

### Community 52 - "ProblemDetailAdviceTest"
Cohesion: 0.07
Nodes (24): Task 2: Shared kernel — errors, request id, principals, paging, Attachments (M-08) Implementation Plan, Global Constraints, Global Constraints, Per-Category Sales Targets Implementation Plan, 1. Request line — `shared/AccessLogFilter`, 2. Business step line — `AuditLog.record`, 3. Service calls — `shared/ServiceCallLogging` (+16 more)

### Community 53 - "PaymentsIT"
Cohesion: 0.18
Nodes (5): Task 10: Payments — record, verify, reject, 2307, Task 2: Upload proof after recording a payment, Task 2: Payment notifications and `PaymentVerified` event, org.springframework.mock.web.MockMultipartFile, PaymentsIT

### Community 54 - ".payout"
Cohesion: 0.07
Nodes (13): RefundDisposition, DAMAGED, RESTOCK, RefundKind, GOODS_RETURN, MONEY_ONLY, RefundLineRequest, RefundPayoutRequest (+5 more)

### Community 55 - "org.springframework.data.redis.core.StringRedisTemplate"
Cohesion: 0.13
Nodes (15): AssertTrue, jakarta.mail.Multipart, jakarta.mail.Session, java.lang.annotation.Retention, java.lang.annotation.Target, org.springframework.data.redis.core.StringRedisTemplate, org.springframework.mail.javamail.JavaMailSender, org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor (+7 more)

### Community 56 - ".toResponse"
Cohesion: 0.10
Nodes (11): Task 18: Workspace tabs — invoice, payments, revisions, history, 5. API, Balances, Result, PortalDeliveryStatus, DELIVERED, OUT_FOR_DELIVERY, PREPARING (+3 more)

### Community 57 - "TaxClass"
Cohesion: 0.11
Nodes (15): Task 5: Pure sales rules, TaxClass, VAT_EXEMPT, VATABLE, ZERO_RATED, TaxTreatment, REGULAR, VAT_EXEMPT (+7 more)

### Community 58 - ".record"
Cohesion: 0.11
Nodes (9): 4. Backend changes, RequiredApproval, Invoice, InvoiceResponse, InvoiceStatus, ISSUED, VOID, ReissueRequest (+1 more)

### Community 59 - "Catalog"
Cohesion: 0.13
Nodes (6): jakarta.validation.Validator, Catalog, Product, ProductRequest, ProductResponse, ProductSheets

### Community 60 - "TotpService"
Cohesion: 0.10
Nodes (7): Base32, QrCodes, RecoveryCode, RecoveryCodeRepository, TotpService, TotpSetupResponse, Base32Test

### Community 61 - ".create"
Cohesion: 0.09
Nodes (8): AdjustmentRequest, AvailabilityResponse, ReceiptLineRequest, ReceiptRequest, ReceiptLineResponse, ReceiptResponse, WarehouseRequest, WarehouseResponse

### Community 62 - "org.springframework.context.event.EventListener"
Cohesion: 0.07
Nodes (24): Follow-ups (F-141) Implementation Plan, Global Constraints, Deals (F-130) Implementation Plan, Global Constraints, Review Focus, Task 2: Edit and stages (except Won), Task 5: Follow the customer on reassignment, Task 7: UI — deal page (+16 more)

### Community 63 - ".customer"
Cohesion: 0.21
Nodes (3): Task 2: Engine (`AutoFollowUps`, `AutoRule`, `RestockRhythm`), org.springframework.cache.annotation.CacheEvict, AutoFollowUpsIT

### Community 65 - "ApprovalDecided"
Cohesion: 0.10
Nodes (13): org.springframework.transaction.event.TransactionalEventListener, ApprovalDecided, ApprovalStatus, APPROVED, CANCELLED, PENDING, REJECTED, DealDeleted (+5 more)

### Community 66 - "ProductCategories"
Cohesion: 0.14
Nodes (7): CatalogPermissions, ProductCategories, ProductCategory, ProductCategoryController, ProductCategoryRepository, ProductCategoryRequest, ProductCategoryResponse

### Community 67 - "LeadService"
Cohesion: 0.18
Nodes (5): Lead, LeadRequest, LeadResponse, LeadScopes, LeadService

### Community 68 - "TransfersIT"
Cohesion: 0.18
Nodes (4): Task 5: Transfers and cover shortage, CoverShortage, CoverShortageTest, TransfersIT

### Community 69 - ".pdf"
Cohesion: 0.10
Nodes (11): Task 1: Table, entity and the Manila day, org.springframework.boot.autoconfigure.condition.ConditionalOnProperty, org.springframework.scheduling.annotation.Scheduled, AutoFollowUpsSchedule, FollowUpReminder, FollowUpReminderSchedule, AgingBuckets, OverdueReminders (+3 more)

### Community 70 - "OrderAction"
Cohesion: 0.08
Nodes (26): org.junit.jupiter.params.provider.Arguments, org.junit.jupiter.params.provider.MethodSource, OrderAction, ACCEPT, CANCEL, CONFIRM, COVER_SHORTAGE, DECLINE (+18 more)

### Community 71 - ".issue"
Cohesion: 0.12
Nodes (11): jakarta.persistence.EntityManager, BootstrapAdmin, Subject, TokenPurpose, INVITE, PASSWORD_RESET, PAYMENT_PROOF, PORTAL_LOGIN (+3 more)

### Community 72 - "UserAdminService"
Cohesion: 0.09
Nodes (8): java.security.SecureRandom, lombok.RequiredArgsConstructor, OneTimeTokens, PasswordResetService, SessionAdmin, UserAdminService, PortalAuthService, EncryptionService

### Community 74 - "Sheets"
Cohesion: 0.13
Nodes (5): ImportResult, RowError, Sheets, Req, SheetsTest

### Community 75 - "LeadSources"
Cohesion: 0.16
Nodes (6): LeadSource, LeadSourceController, LeadSourceRepository, LeadSourceRequest, LeadSourceResponse, LeadSources

### Community 76 - "RateLimitFilterIT"
Cohesion: 0.16
Nodes (11): Global Constraints, Redis Phase Implementation Plan, Task 2: Rate limiting (R-03), org.junit.jupiter.params.provider.CsvSource, org.springframework.mock.web.MockFilterChain, org.springframework.mock.web.MockHttpServletResponse, RateLimiter, Override (+3 more)

### Community 77 - "Task 1: Branch, dependencies, legacy removal, test harness"
Cohesion: 0.08
Nodes (21): Backend (`crm`), Frontend (`crm-dashboard-ui`), Global Constraints, Retail POS Implementation Plan, Review Focus, Task 10: Payment, success view and printed receipt, Task 1: Schema, enums and response fields, Task 2: `InventoryService.sellForPos` (+13 more)

### Community 78 - "ApprovalsIT"
Cohesion: 0.19
Nodes (3): Task 12: Approvals module, ApprovalsIT, ApplicationEvents

### Community 79 - "SecurityMatrixTest"
Cohesion: 0.08
Nodes (21): Task 15: Rate limits, idempotency, OpenAPI snapshot, security matrix, Automatic Follow-ups Implementation Plan, Global Constraints, API — `/api/follow-ups`, Data — Flyway `V11__follow_ups.sql`, Decisions (from the user), Follow-ups (F-141) — design, Goal (+13 more)

### Community 80 - "PortalOrdersIT"
Cohesion: 0.21
Nodes (3): Task 13: Portal orders, accept/decline, portal payments, auto-confirm, AutoConfirmIT, PortalOrdersIT

### Community 81 - "AccountingFixture"
Cohesion: 0.17
Nodes (3): Task 9: Balances, account statement, reassigning Unassigned, AccountingFixture, AccountStatementIT

### Community 82 - "SettingKey"
Cohesion: 0.07
Nodes (29): SettingKey, APPROVAL_DISCOUNT_PERCENT_MAX, APPROVAL_WRITE_OFF_VALUE_MAX, COMPANY_ADDRESS, COMPANY_NAME, COMPANY_TIN, FOLLOW_UPS_AUTO_DEAL_STALLED_ENABLED, FOLLOW_UPS_AUTO_FIRST_ORDER_ENABLED (+21 more)

### Community 83 - "SendPurchaseOrderIT"
Cohesion: 0.23
Nodes (3): Task 5: Send with credit check and approval, Task 2: Send requires the downpayment, SendPurchaseOrderIT

### Community 85 - "lombok.extern.slf4j.Slf4j"
Cohesion: 0.14
Nodes (12): Task 3: Single-flight locks on customer links and staff accept (R-04), Task 4: Run the quotation expiry job on one instance (R-05), lombok.extern.slf4j.Slf4j, org.springframework.data.redis.core.script.RedisScript, LoginThrottle, Result, ALREADY_LOCKED, COUNTED (+4 more)

### Community 86 - ".json"
Cohesion: 0.20
Nodes (7): Part A — Backend (`crm`), Redesign #2 Sales Lifecycle — Implementation Plan, Review Focus, Task 9: Invoices — issue, gapless numbers, void and reissue, PDF, Backend (`crm/crm`), Task 6: Approvals — subject links, list filters, contract snapshot, InvoicesIT

### Community 87 - "AppUser"
Cohesion: 0.13
Nodes (7): AppUser, InviteIssued, InviteUserRequest, UpdateMeRequest, MeResponse, UpdateUserRequest, UserResponse

### Community 88 - "V5__inventory_fulfilment.sql"
Cohesion: 0.12
Nodes (24): warehouse, warehouse_code_uq, warehouse_one_default, delivery_order_line_delivery_order_idx, stock_transfer_line_transfer_idx, stock_receipt_po_idx, delivery_order, delivery_order_line (+16 more)

### Community 89 - "LoginIT"
Cohesion: 0.20
Nodes (4): Task 6: Identity — security config, sessions, login, logout, me, javax.sql.DataSource, org.springframework.session.data.redis.RedisIndexedSessionRepository, LoginIT

### Community 90 - "AdjustmentsIT"
Cohesion: 0.22
Nodes (4): Task 4: Adjustments with write-off approval, Task 1: Schema, enums and `Inventory.receiveReturn`, ReturnLine, AdjustmentsIT

### Community 91 - ".followUp"
Cohesion: 0.18
Nodes (6): Task 5: Morning bell, Review Focus, Task 6: Overdue notification, Task 7: API — rule, closedReason, source filter, Task 8: Frontend, FollowUpReminderIT

### Community 92 - "sales_order"
Cohesion: 0.14
Nodes (23): order_revision, payment_status_verified_idx, sales_order_rep_idx, sales_target, money_movement, refund, refund_line, refund_line_refund_idx (+15 more)

### Community 93 - "AttachmentService"
Cohesion: 0.18
Nodes (9): Attachment, AttachmentRepository, AttachmentResponse, AttachmentService, Checked, SubjectType, CUSTOMER, INVOICE (+1 more)

### Community 94 - "CacheConfig"
Cohesion: 0.12
Nodes (15): Task 5: Dashboard caching (R-06), API — module `insights`, Caching, `GET /api/insights/admin` — role ADMIN, `GET /api/insights/sales` — role SALES, always the signed-in user (no `repId` parameter), `GET /api/insights/warehouse` — roles WAREHOUSE, ADMIN, Targets — role ADMIN, org.springframework.cache.annotation.CachingConfigurer (+7 more)

### Community 96 - "StockReadsIT"
Cohesion: 0.18
Nodes (3): Task 3: Stock reads, availability and receipts, ReceiptsIT, StockReadsIT

### Community 99 - "Review Focus"
Cohesion: 0.14
Nodes (13): Review Focus, Task 14: Expenses screens, Task 15: Reports and periods screens, Task 16: Account pickers in existing forms, Task 17: Graph refresh and final check, Amounts, ExpenseMath, VatTreatment (+5 more)

### Community 100 - "Redesign #3 — Inventory & Fulfilment"
Cohesion: 0.08
Nodes (23): 1. Modules, 2. Data (Flyway, Postgres), 4. Flows, 6. Access, 7. Audit and notifications, 8. Frontend, 9. Testing, Adjustment (+15 more)

### Community 101 - "ProblemDetailAdvice"
Cohesion: 0.22
Nodes (12): jakarta.validation.ConstraintViolationException, org.springframework.dao.OptimisticLockingFailureException, org.springframework.http.HttpStatusCode, org.springframework.http.ProblemDetail, org.springframework.security.access.AccessDeniedException, org.springframework.web.bind.annotation.ExceptionHandler, org.springframework.web.bind.annotation.RestControllerAdvice, org.springframework.web.bind.MethodArgumentNotValidException (+4 more)

### Community 102 - ".contains"
Cohesion: 0.34
Nodes (3): Review Focus, Task 2: Ad performance report, AdPerformanceIT

### Community 103 - "SupplierCreditIT"
Cohesion: 0.25
Nodes (4): Task 4: Credit math, payments, statement, Task 1: Downpayment percent and PO-linked payments, ResultActions, SupplierCreditIT

### Community 104 - ".post"
Cohesion: 0.25
Nodes (3): Task 3: Periods and the posting service, CashPostingIT, SuppressWarnings

### Community 105 - "IntegrationTest.java"
Cohesion: 0.16
Nodes (15): org.springframework.boot.test.context.SpringBootTest, org.springframework.boot.test.context.TestConfiguration, org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc, org.springframework.context.ApplicationContextInitializer, org.springframework.context.ConfigurableApplicationContext, org.springframework.test.context.ActiveProfiles, org.springframework.test.context.ContextConfiguration, org.testcontainers.containers.PostgreSQLContainer (+7 more)

### Community 106 - "Part B — Frontend (`crm-dashboard-ui`)"
Cohesion: 0.09
Nodes (20): Explicitly deferred (not in this plan), Part B — Frontend (`crm-dashboard-ui`), Task 17: Branch, dependencies, structure, API client, auth state, Task 18: Component kit, Task 19: App shell, Task 20: Auth screens, Task 21: Profile & security, user and warehouse admin, Task 22: Settings, activity log, inbox, approval dialog (+12 more)

### Community 107 - "StorageServiceIT"
Cohesion: 0.13
Nodes (11): Review Focus, Task 1: StorageService — detect, put, presign for download, Task 2: Table, entity and access, Task 3: Upload, list, download, archive, Task 4: UI — FilesSection, Task 5: Place it, and e2e, Task 2: `StorageService.read` and `Fulfilment.mailView`, org.junit.jupiter.api.BeforeAll (+3 more)

### Community 108 - "SupplierService"
Cohesion: 0.14
Nodes (6): CreditQuery, SupplierOption, SupplierOptionController, SupplierService, SupplierStatementEntry, SupplierStatementResponse

### Community 109 - "app_user"
Cohesion: 0.17
Nodes (21): app_setting, app_user, app_user_email_uq, approval_one_pending, approval_request, approval_subject_idx, audit_actor_idx, audit_at_idx (+13 more)

### Community 110 - "WarehousesIT"
Cohesion: 0.23
Nodes (6): Global Constraints, Part A — Backend (`crm`), Redesign #1 Foundation — Implementation Plan, Review Focus, Task 7: Warehouses module, WarehousesIT

### Community 115 - "CashFlowIT"
Cohesion: 0.26
Nodes (3): com.fasterxml.jackson.databind.JsonNode, Task 11: Cash flow report + account statement CSV, CashFlowIT

### Community 117 - "SuppliersIT"
Cohesion: 0.18
Nodes (4): Task 1: Schema, Supplier CRUD, security wiring, PurchasingFixture, ResultActions, SuppliersIT

### Community 118 - "Purchasing: supplier downpayment terms, PO document, resend"
Cohesion: 0.11
Nodes (14): Accounting Implementation Plan, Global Constraints, Data model (`V31__purchasing_terms.sql`), Decisions, Frontend (`crm-dashboard-ui`), Goal, Out of scope, PO document (+6 more)

### Community 120 - "ProfitAndLossQueries"
Cohesion: 0.16
Nodes (5): Csv, PnlLine, ProfitAndLoss, Warnings, ProfitAndLossQueries

### Community 121 - "OpenApiSnapshotTest"
Cohesion: 0.12
Nodes (14): Task 4: Fire the events, Global Constraints, Leads (F-120) Implementation Plan, Review Focus, Task 10: e2e, Task 2: Lead sources API, Task 3: Leads module — create, list, get, counts, Task 4: Edit, status, assign (+6 more)

### Community 122 - "Task 13: Customers module (first scoped slice)"
Cohesion: 0.26
Nodes (3): Task 13: Customers module (first scoped slice), CustomerPermissions, CustomerScopingIT

### Community 124 - "CreditMemoIT"
Cohesion: 0.18
Nodes (4): Task 4: Credit memo PDF, CreditMemoIT, Environment, PdfRendererTest

### Community 125 - "Retail POS — Design"
Cohesion: 0.11
Nodes (18): Backend (`crm`), Backend tests, Checkout flow, Components — `src/components/pos/`, Decisions, Emailed, Endpoints — new `PosController` at `/api/v1/pos`, `@PreAuthorize("hasAnyAuthority('ADMIN','SALES')")`, Frontend checks (+10 more)

### Community 126 - "Redesign #2 — Sales lifecycle"
Cohesion: 0.11
Nodes (18): 4. Money, invoices and payments, 5. Access and API, 6. Screens (`crm-dashboard-ui`), 7. Testing, Audit and notifications, Authorization, Context, Decisions (+10 more)

### Community 127 - "UI polish bundle — design (2026-11-17)"
Cohesion: 0.11
Nodes (18): 1. Sorting on every table, 2. Order search by customer name, 3. Image viewer, 4. Notification date and time, 5. Dashboard style C, Backend, Component, Decisions (from the user) (+10 more)

### Community 128 - "IdempotencyFilterIT"
Cohesion: 0.23
Nodes (7): Review Focus, Task 0: Commit the MinIO work, Task 1: Redis wiring and token revocation (R-01, R-02, R-09 part), Task 6: Idempotency-Key on creates (R-07), Task 7: Full suite, live smoke test, tracker, CountingController, IdempotencyFilterIT

### Community 129 - ".diff"
Cohesion: 0.19
Nodes (3): Task 4: Audit module, AuditChangesTest, AuditLogIT

### Community 130 - "FollowUpEditIT"
Cohesion: 0.28
Nodes (3): Task 3: Edit, done and reopen, FollowUpEditIT, PlatformTransactionManager

### Community 131 - "TargetMilestonesIT"
Cohesion: 0.42
Nodes (3): Task 3: Target milestones, Task 3: Category milestone notifications, TargetMilestonesIT

### Community 132 - "ApprovalResponse"
Cohesion: 0.20
Nodes (6): Global Constraints, Purchasing Implementation Plan, ApprovalRequest, ApprovalResponse, Link, DecisionRequest

### Community 135 - ".detect"
Cohesion: 0.13
Nodes (3): java.util.zip.ZipOutputStream, Detected, StorageDetectTest

### Community 136 - "NotificationStreams"
Cohesion: 0.22
Nodes (7): org.springframework.data.redis.connection.Message, org.springframework.data.redis.connection.MessageListener, org.springframework.web.servlet.mvc.method.annotation.SseEmitter, Override, NotificationStreams, StreamController, SseEventBuilder

### Community 137 - "SourceType"
Cohesion: 0.12
Nodes (13): CashMovementRepository, Direction, IN, OUT, opposite(), SourceType, AD_SPEND, CUSTOMER_PAYMENT (+5 more)

### Community 138 - "CustomerAddress"
Cohesion: 0.22
Nodes (4): AddressRequest, AddressResponse, CustomerAddress, CustomerAddressRepository

### Community 139 - "SupplierResponse"
Cohesion: 0.21
Nodes (3): SupplierCredit, SupplierRequest, SupplierResponse

### Community 140 - "ApprovalType"
Cohesion: 0.15
Nodes (10): Task 2: Approvals — several requirements at once, system requests, decision event, ApprovalType, BELOW_COST, CREDIT_LIMIT, DISCOUNT, INVOICE_VOID, PO_OVER_CREDIT, REFUND (+2 more)

### Community 141 - "CustomerStatusMails"
Cohesion: 0.18
Nodes (9): Customer Status Emails Implementation Plan, Global Constraints, 1. Emails, DeliveryDispatched, DeliveryMailView, Line, CustomerStatusMails, Mail (+1 more)

### Community 142 - "Review Focus"
Cohesion: 0.17
Nodes (10): Review Focus, Task 10 (frontend): Suppliers pages, Task 11 (frontend): Purchase order pages, Task 12 (frontend): Reorder suggestions, product fields, notification link, Task 9: API contract and module check, Row, SuggestionQuery, SuggestionGroup (+2 more)

### Community 143 - "CashLine"
Cohesion: 0.12
Nodes (15): CashFlowRow, CashLine, ADVERTISING, ASSET_PURCHASES, CUSTOMER_RECEIPTS, EXPENSES, LOAN_REPAYMENTS, LOANS_IN (+7 more)

### Community 144 - "SettingKey.java"
Cohesion: 0.25
Nodes (12): bankAccounts(), bool(), field(), invalid(), number(), of(), positiveIdOrNull(), text() (+4 more)

### Community 146 - ".customers"
Cohesion: 0.13
Nodes (13): Global Constraints, Task 1: Migration, lead sources on customers, Ad Performance Implementation Plan, Global Constraints, 1. Backend module layout, 3. Identity & sessions, Flows, Portal identity (+5 more)

### Community 147 - "FollowUpReassignIT"
Cohesion: 0.27
Nodes (6): Review Focus, Task 4: Follow the customer on reassignment, Task 6: UI — api, page, route, nav badge, Task 7: UI — add/edit drawer and rail sections, Task 8: Dashboard stat, bell link and e2e, FollowUpReassignIT

### Community 149 - ".from"
Cohesion: 0.18
Nodes (7): Task 1: Schema, settings keys and FollowUp fields, Account statement (`GET /api/accounting/accounts/{id}/statement?from=&to=`; `id = unassigned` allowed), Cash flow (`GET /api/accounting/reports/cash-flow?from=&to=`), P&L (`GET /api/accounting/reports/pnl?month=YYYY-MM`), Reports, Shared, SuppressWarnings

### Community 151 - "Redesign #1 — Foundation"
Cohesion: 0.12
Nodes (15): 10. Testing, 11. Deployment changes, 2. Data conventions (Postgres), 4. Authorization & scoping, 5. Approvals, 6. Audit, 7. Customers & warehouses (first vertical slice), Context (+7 more)

### Community 152 - "ReportsIT"
Cohesion: 0.33
Nodes (5): Review Focus, Task 2: Month, rep and customer reports plus endpoint, Task 4: Reports page, Task 5: End-to-end smoke, ReportsIT

### Community 154 - "Automatic follow-ups — design (2026-11-17)"
Cohesion: 0.13
Nodes (14): 1. Data — `V24__auto_follow_ups.sql`, 2. Settings (`SettingKey`, admin-editable, validated like existing keys), 3. Daily scan — `followups/AutoFollowUps`, 4. Rules (each is one class in `followups/rules/`, implementing `AutoRule`), 5. Overdue notification, 6. API, 7. Frontend (`crm-dashboard-ui`), 8. Testing (+6 more)

### Community 155 - "AttachmentAccess"
Cohesion: 0.28
Nodes (4): AttachmentAccess, InvoiceRef, InvoiceRow, OrderRow

### Community 158 - "BaselineSchemaIT"
Cohesion: 0.25
Nodes (3): Task 3: Baseline schema and database roles, SuggestionMathTest, BaselineSchemaIT

### Community 161 - "PurchaseOrderDocumentIT"
Cohesion: 0.33
Nodes (5): Review Focus, Task 3: PO document as PDF and PNG, Task 5: Frontend supplier edit, downpayment field and linked payments, Task 6: Frontend PO page document actions and downpayment gate, PurchaseOrderDocumentIT

### Community 163 - "Purchasing: suppliers, credit limits, purchase orders, reorder suggestions"
Cohesion: 0.15
Nodes (12): Daily reminder, Decisions, Errors, Frontend (`crm-dashboard-ui`), Goal, Out of scope, Permissions, PO lifecycle (+4 more)

### Community 164 - "Accounting: expenses, cash accounts, P&L, cash flow"
Cohesion: 0.15
Nodes (12): Accounting: expenses, cash accounts, P&L, cash flow, Cash flow lines and activities, Data model (`V33__accounting.sql`), Decisions, Delivery, Expense amounts (computed on save, stored), Frontend (crm-dashboard-ui), Goal (+4 more)

### Community 165 - "V33__accounting.sql"
Cohesion: 0.28
Nodes (12): accounting_period, cash_account, cash_movement, cash_movement_account_date_idx, cash_movement_live_uq, cash_transfer, expense, expense_category (+4 more)

### Community 166 - "LeadStatus"
Cohesion: 0.17
Nodes (9): Task 7: UI — api, Lead sources page, customer form source, LeadCounts, LeadStatus, CONTACTED, CONVERTED, LOST, NEW, QUALIFIED (+1 more)

### Community 167 - "AccountingSecurityIT"
Cohesion: 0.38
Nodes (3): Task 12: ACCOUNTANT access, 2FA, user admin; security matrix; API snapshot, AccountingSecurityIT, Person

### Community 169 - "SalesPostingIT"
Cohesion: 0.41
Nodes (3): Task 5: Customer payments and refunds post to an account, CacheManager, SalesPostingIT

### Community 171 - "AdPerformanceService"
Cohesion: 0.29
Nodes (5): AdMonth, AdPerformance, AdRow, AdPerformanceService, AdCohortRow

### Community 172 - "V30__purchasing.sql"
Cohesion: 0.27
Nodes (10): purchase_order, purchase_order_line, purchase_order_line_po_idx, purchase_order_line_product_idx, purchase_order_supplier_status_idx, reorder_reminder_state, supplier, supplier_payment (+2 more)

### Community 174 - "Notifications Implementation Plan"
Cohesion: 0.18
Nodes (10): Frontend (`crm-dashboard-ui`), Global Constraints, Notification copy (exact), Notifications Implementation Plan, Review Focus, Task 10: Remove Inbox, Task 11: Graph refresh and final check, Task 7: Regenerate API and notification links (+2 more)

### Community 177 - "LeadSourceBackfillIT"
Cohesion: 0.35
Nodes (3): org.flywaydb.core.Flyway, org.springframework.jdbc.datasource.DriverManagerDataSource, LeadSourceBackfillIT

### Community 178 - "lead"
Cohesion: 0.31
Nodes (9): lead, lead_customer_idx, lead_email_idx, lead_phone_idx, lead_rep_status_idx, lead_source, lead_source_name_uq, lead_status_idx (+1 more)

### Community 179 - "MinioHealthIndicator"
Cohesion: 0.24
Nodes (6): Task 16: Deployment and CI, 8. Errors & observability, org.springframework.boot.health.contributor.Health, org.springframework.boot.health.contributor.HealthIndicator, Override, MinioHealthIndicator

### Community 180 - "Frontend (`crm-dashboard-ui`)"
Cohesion: 0.20
Nodes (9): Frontend (`crm-dashboard-ui`), Global Constraints, POS (#4) Implementation Plan, Review Focus, Task 5: API types and POS API module, Task 6: Cart maths, Task 7: POS page, Task 8: Proof upload, channel filter and badge (+1 more)

### Community 181 - "AccountingBackfillIT"
Cohesion: 0.31
Nodes (3): Task 1: Schema, role and backfill, dominant(), AccountingBackfillIT

### Community 182 - "Attachments (M-08) — design"
Cohesion: 0.20
Nodes (9): API — `/api/attachments`, Attachments (M-08) — design, Data — Flyway `V13__attachments.sql`, Decisions (from the user), Goal, Out of scope, Rules, Screens (crm-dashboard-ui) (+1 more)

### Community 183 - "FollowUpQueries"
Cohesion: 0.24
Nodes (3): Due, FollowUpQueries, Overdue

### Community 186 - "transform.sql"
Cohesion: 0.22
Nodes (4): l, o, pg_temp.sys(), pg_temp.uid()

### Community 187 - ".address"
Cohesion: 0.22
Nodes (8): 2. Data model, approvals, catalog, customers, sales, settings, Data model (`V30__purchasing.sql`), Money (computed, never stored)

### Community 188 - "Leads (F-120) — design"
Cohesion: 0.22
Nodes (8): API, Decisions (from the user), Goal, Leads (F-120) — design, Out of scope, Rules, Testing, UI (crm-dashboard-ui)

### Community 189 - ".idsForWarehouse"
Cohesion: 0.22
Nodes (7): 1. Notification catalogue, 2. Notifications page, bell, routing (frontend), 5. Testing, Goal, Notifications — design (2026-11-12), Rules, What already exists (unchanged)

### Community 190 - "package.json"
Cohesion: 0.22
Nodes (8): tailwindcss, @tailwindcss/cli, devDependencies, tailwindcss, @tailwindcss/cli, private, scripts, build

### Community 192 - "TodayQueries"
Cohesion: 0.39
Nodes (4): TodayQueries, Item, Section, TodayQueue

### Community 194 - "FakeRule"
Cohesion: 0.36
Nodes (3): FakeRule, Fakes, Override

### Community 197 - "3. Order lifecycle"
Cohesion: 0.25
Nodes (8): 3. Order lifecycle, Cancel, Confirm, Draft and quote, Fulfil, Portal accept and decline, Release, Revise

### Community 199 - "MovementType"
Cohesion: 0.25
Nodes (7): MovementType, ADJUSTMENT, DISPATCH, RECEIPT, RETURN, TRANSFER_IN, TRANSFER_OUT

### Community 200 - "follow_up"
Cohesion: 0.36
Nodes (6): follow_up, follow_up_customer_idx, follow_up_open_idx, follow_up_order_idx, auto_follow_up_run, follow_up_open_rule_idx

### Community 201 - "migrate.py"
Cohesion: 0.43
Nodes (6): copy_legacy(), env(), main(), One-time MySQL -> Postgres migration (P5-1). See deploy/migrate/CUTOVER.md.…, Records which referenced uploads exist on disk, so proofs can become…, stat_files()

### Community 202 - "Part B — Frontend (`crm-dashboard-ui`)"
Cohesion: 0.29
Nodes (7): Explicitly deferred (not in this plan), Part B — Frontend (`crm-dashboard-ui`), Task 15: Types, products screen, settings and customer fields, Task 16: Orders list and new order, Task 19: Customer sales tabs and the Missing 2307 report, Task 20: Portal order screens, Task 21: Sales end-to-end smoke

### Community 203 - "Part A — Backend (`crm`)"
Cohesion: 0.29
Nodes (5): Global Constraints, Part A — Backend (`crm`), Redesign #3 Inventory & Fulfilment — Implementation Plan, Review Focus, Override

### Community 205 - "Portal quote requests and reorder — design (2026-11-22)"
Cohesion: 0.29
Nodes (6): API, Decisions, Goal, Out of scope, Portal quote requests and reorder — design (2026-11-22), UI

### Community 206 - "Per-category sales targets — design"
Cohesion: 0.29
Nodes (6): API (ADMIN), Notifications, Out of scope, Per-category sales targets — design, Schema, What

### Community 207 - "CategorySection"
Cohesion: 0.29
Nodes (6): CategorySection, ASSET_PURCHASE, COST_OF_SALES, OPERATING, OTHER, TAX_REMITTANCE

### Community 209 - ".activeIdsWithRole"
Cohesion: 0.29
Nodes (3): Line, PortalQuoteRequest, PortalQuoteRequestResponse

### Community 210 - "RefundStatus"
Cohesion: 0.29
Nodes (6): RefundStatus, APPROVED, CANCELLED, PAID, REJECTED, REQUESTED

### Community 211 - "deal"
Cohesion: 0.52
Nodes (6): deal, deal_customer_idx, deal_order, deal_order_order_uq, deal_rep_stage_idx, deal_stage_idx

### Community 212 - "Production cutover (P5-2)"
Cohesion: 0.33
Nodes (5): Afterwards, Before the window, Production cutover (P5-2), Rollback, Steps

### Community 213 - "9. Frontend (`crm-dashboard-ui`)"
Cohesion: 0.33
Nodes (6): 9. Frontend (`crm-dashboard-ui`), Component kit (`src/ui`), Dependency changes, Foundation screens, Shell, Structure

### Community 214 - "Reports (F-172)"
Cohesion: 0.33
Nodes (5): Decisions, Frontend, in `crm-dashboard-ui`, Goal, Reports (F-172), Testing

### Community 215 - "Customer self-service profile — design (2026-11-22)"
Cohesion: 0.33
Nodes (5): API (portal, CUSTOMER only, scoped to the contact's company), Customer self-service profile — design (2026-11-22), Decisions, Goal, Out of scope

### Community 216 - "CrmApplication"
Cohesion: 0.53
Nodes (4): org.springframework.boot.autoconfigure.SpringBootApplication, org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration, org.springframework.scheduling.annotation.EnableScheduling, CrmApplication

### Community 218 - "ExpenseStatus"
Cohesion: 0.33
Nodes (5): ExpenseStatus, APPROVED, PENDING, REJECTED, VOID

### Community 220 - "V26__product_category.sql"
Cohesion: 0.40
Nodes (4): product_category, product_category_id_idx, product_category_name_uq, sales_category_target

### Community 221 - "LeadConvertRequest"
Cohesion: 0.60
Nodes (3): com.fasterxml.jackson.annotation.JsonIgnore, jakarta.validation.constraints.AssertTrue, LeadConvertRequest

### Community 222 - "Statements of account, AR aging and overdue reminders — design (2026-11-22)"
Cohesion: 0.40
Nodes (4): Decisions, Goal, Out of scope, Statements of account, AR aging and overdue reminders — design (2026-11-22)

### Community 223 - "AccountKind"
Cohesion: 0.40
Nodes (4): AccountKind, BANK, CASH, E_WALLET

### Community 225 - "gradlew"
Cohesion: 0.83
Nodes (3): gradlew script, die(), warn()

### Community 228 - "customer_address"
Cohesion: 0.83
Nodes (3): customer_address, customer_address_customer, customer_address_one_default

## Knowledge Gaps
- **695 isolated node(s):** `o`, `l`, `01-roles.sh script`, `CASH`, `BANK` (+690 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1059 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **80 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `DeliveryMailView` connect `CustomerStatusMails` to `OrderResponse`, `attachment`, `org.springframework.stereotype.Component`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Why does `app_user` connect `app_user` to `V33__accounting.sql`, `follow_up`, `attachment`, `user_role`, `V30__purchasing.sql`, `lead`, `deal`, `V26__product_category.sql`, `V5__inventory_fulfilment.sql`, `transform.sql`, `sales_order`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Why does `attachment` connect `attachment` to `app_user`, `CustomerStatusMails`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `Role` (e.g. with `Task 1: Schema, role and backfill` and `Data model (`V33__accounting.sql`)`) actually correct?**
  _`Role` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `o`, `l`, `01-roles.sh script` to the rest of the system?**
  _695 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CurrentActor` be split into smaller, more focused modules?**
  _Cohesion score 0.033628318584070796 - nodes in this community are weakly interconnected._
- **Should `org.springframework.web.bind.annotation.GetMapping` be split into smaller, more focused modules?**
  _Cohesion score 0.03773778393067733 - nodes in this community are weakly interconnected._