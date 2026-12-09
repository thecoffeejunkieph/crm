# Graph Report - crm-contact-search  (2026-12-09)

## Corpus Check
- 747 files · ~340,946 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 18 file(s) not represented in the graph (top: .properties 6, (none) 4, .example 2)

## Summary
- 6358 nodes · 24520 edges · 261 communities (188 shown, 73 thin omitted)
- Extraction: 80% EXTRACTED · 20% INFERRED · 0% AMBIGUOUS · INFERRED: 4943 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d29bf897`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.springframework.jdbc.core.JdbcTemplate
- CurrentActor
- org.springframework.stereotype.Component
- Scope
- org.springframework.transaction.annotation.Transactional
- org.springframework.web.bind.annotation.PostMapping
- AuditAction
- org.springframework.web.bind.annotation.RestController
- PageQuery
- OrderService
- org.junit.jupiter.api.Test
- Settings
- java.time.YearMonth
- .lead
- InsightsFixture
- DealsFixture
- org.junit.jupiter.api.AfterEach
- ReceivePurchaseOrderIT
- Inventory
- PurchaseOrderService
- .createdOrder
- .as
- ProductUnit
- ReportRange
- RefundService
- org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
- Role
- .receive
- FollowUpService
- PaymentService
- jakarta.persistence.Entity
- TaxClass
- RefundsIT
- DeliveryOrdersIT
- OrdersIT
- OrderStockIT
- TargetService
- org.springframework.context.annotation.Bean
- Task 2: Insights module, month parsing and sales targets
- .at
- SupplierService
- UserAdminIT
- Invoice
- org.springframework.data.jpa.repository.JpaRepository
- TwoFactorIT
- PaymentsIT
- TransferResponse
- LeadService
- AttachmentsIT
- StorageService
- jakarta.servlet.http.HttpServletRequest
- org.springframework.web.bind.annotation.GetMapping
- ServiceCallLoggingIT
- .customer
- PortalOrderService
- .csrf
- org.springframework.http.ResponseEntity
- ProductCategories
- .toUser
- RestockRuleIT
- .contains
- CategoryTargetsIT
- Redesign #2 — Sales lifecycle
- .of
- CustomerStatusMailsIT
- .issue
- TotpService
- OrderAction
- LoginIT
- .followUp
- .run
- org.springframework.data.jpa.repository.Query
- LogRedactorTest
- .staff
- Sheets
- CustomerAddresses
- PortalAuthIT
- PortalOrdersIT
- SettingKey
- SecurityMatrixTest
- SendPurchaseOrderIT
- jakarta.servlet.http.HttpServletResponse
- AttachmentService
- .product
- V5__inventory_fulfilment.sql
- TargetMilestonesIT
- org.springframework.data.redis.core.StringRedisTemplate
- NotificationController
- .customers
- StockReadsIT
- FollowUpsIT
- SettingsIT
- ModularityTest
- DeliveryService
- WarehouseResponse
- CatalogIT
- AdjustmentsIT
- ServiceCallLogging
- IntegrationTest.java
- Refunds — design (2026-11-16)
- NotificationStreams
- RuleSettings
- NotificationStreamsIT
- LoginThrottle
- SupplierCreditIT
- Redesign #1 — Foundation
- FollowUpRule
- CacheConfig
- WarehousesIT
- AdSpendIT
- app_user
- ApprovalsIT
- SessionManagementIT
- ApprovalType
- .json
- CreditMemoIT
- sales_order
- DealService
- Task 13: Customers module (first scoped slice)
- SuggestionQuery
- SuppliersIT
- RequestIdFilter
- UI polish bundle — design (2026-11-17)
- Deal
- DealResponse
- UserAdminService
- RedisTestSupport
- IdempotencyFilterIT
- FollowUpEditIT
- PurchaseOrdersIT
- TransfersIT
- OrderBrief
- SettingKey.java
- PasswordResetIT
- .diff
- CustomerReassigned
- DealWonIT
- lombok.extern.slf4j.Slf4j
- CreateApprovalRequest
- AttachmentAccess
- DealOrder
- Backend (`crm`)
- LeadStatus
- SuggestionsIT
- PurchaseOrderMailIT
- Automatic follow-ups — design (2026-11-17)
- Purchasing: suppliers, credit limits, purchase orders, reorder suggestions
- ShippingMethod
- LeadSources
- PaymentTerms
- SessionController
- LeadSourcesIT
- DistributedLock
- RateLimitFilterIT
- Task 10: Identity — TOTP 2FA and recovery codes
- SalesSchemaIT
- InventorySchemaIT
- DeliveryOrder
- CoverShortageTest
- Review Focus
- Backend (`crm/crm`)
- ReorderReminderIT
- .find
- MeController
- Task 12: Approvals module
- .properties
- ReportsIT
- PurchaseOrderDocumentIT
- AdPerformanceService
- V30__purchasing.sql
- Review Focus
- .from
- DealStalledRuleIT
- StorageDetectTest
- LeadSourceBackfillIT
- RetryingListenerContainer
- RedisSessionAdmin
- RestockRule.java
- PaymentOverdueRule
- lead
- LogLevelIT
- MinioHealthIndicator
- Frontend (`crm-dashboard-ui`)
- Attachments (M-08) — design
- Purchasing: supplier downpayment terms, PO document, resend
- CustomerSourceIT
- transform.sql
- Task 1: Branch, dependencies, legacy removal, test harness
- package.json
- Candidate
- FakeRule
- Review Focus
- ProductReorderFieldsIT
- LeadSource
- .check
- PoStatus
- follow_up
- migrate.py
- Redesign #4 — Dashboards
- Portal quote requests and reorder — design (2026-11-22)
- Per-category sales targets — design
- LogLevelController.java
- FirstOrderRule
- QuoteDeclinedRule
- WarehouseInsights
- .statement
- deal
- .convert
- Production cutover (P5-2)
- Reports (F-172)
- Customer self-service profile — design (2026-11-22)
- .hasOverdue
- org.springframework.core.env.Environment
- CrmApplication
- ApprovalStatus
- RefundBadge
- SalesPermissions
- refund
- V26__product_category.sql
- Task 4: Checkout
- Review Focus
- Staff Today queue — design (2026-11-23)
- .summary
- OrderLine
- OrderRevision
- gradlew
- DocsDisabledTest
- QrCodes
- .availability
- customer_address
- ApprovalPushAfterCommitIT
- SalesTime
- attachment
- user_role
- 01-roles.sh
- V12__follow_up_reminder_run.sql

## God Nodes (most connected - your core abstractions)
1. `Role` - 213 edges
2. `IntegrationTest` - 204 edges
3. `Scope` - 156 edges
4. `AuditAction` - 147 edges
5. `CurrentActor` - 141 edges
6. `AuditLog` - 138 edges
7. `ErrorCode` - 127 edges
8. `Customers` - 123 edges
9. `DomainException` - 108 edges
10. `PageQuery` - 94 edges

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

## Communities (261 total, 73 thin omitted)

### Community 0 - "org.springframework.jdbc.core.JdbcTemplate"
Cohesion: 0.07
Nodes (29): Task 8: Scan resolver, QR labels, ledger check, org.junit.jupiter.api.BeforeEach, org.springframework.cache.CacheManager, org.springframework.context.ApplicationContext, org.springframework.jdbc.core.JdbcTemplate, org.springframework.test.context.event.ApplicationEvents, org.springframework.test.context.event.RecordApplicationEvents, org.springframework.test.web.servlet.MockMvc (+21 more)

### Community 1 - "CurrentActor"
Cohesion: 0.05
Nodes (60): jakarta.validation.Validator, org.springframework.context.ApplicationEventPublisher, Approvals, Link, AuditLog, Logger, Pattern, Catalog (+52 more)

### Community 2 - "org.springframework.stereotype.Component"
Cohesion: 0.04
Nodes (37): org.slf4j.Logger, org.springframework.boot.autoconfigure.condition.ConditionalOnProperty, org.springframework.core.task.TaskExecutor, org.springframework.scheduling.annotation.Scheduled, org.springframework.security.crypto.password.PasswordEncoder, org.springframework.stereotype.Component, org.springframework.transaction.event.TransactionalEventListener, org.springframework.transaction.PlatformTransactionManager (+29 more)

### Community 3 - "Scope"
Cohesion: 0.04
Nodes (26): org.springframework.data.jpa.domain.Specification, Candidate, ContactMatches, Match, ContactRequest, ContactResponse, Customer, CustomerContact (+18 more)

### Community 4 - "org.springframework.transaction.annotation.Transactional"
Cohesion: 0.06
Nodes (52): java.util.regex.Pattern, org.springframework.boot.context.event.ApplicationReadyEvent, org.springframework.data.domain.Sort, org.springframework.stereotype.Service, org.springframework.transaction.annotation.Transactional, AuditChanges, ProductInfo, DomainException (+44 more)

### Community 5 - "org.springframework.web.bind.annotation.PostMapping"
Cohesion: 0.06
Nodes (16): org.springframework.security.access.prepost.PreAuthorize, org.springframework.web.bind.annotation.PostMapping, AssignmentRequest, CustomerController, LeadSourceController, LeadSourceResponse, FollowUpController, CustomerAccount (+8 more)

### Community 6 - "AuditAction"
Cohesion: 0.02
Nodes (87): AuditAction, ACCOUNT_LOCKED, AD_SPEND_SET, APPROVAL_CANCELLED, APPROVAL_DECIDED, APPROVAL_REQUESTED, ARCHIVED, ASSIGNMENT_CHANGED (+79 more)

### Community 7 - "org.springframework.web.bind.annotation.RestController"
Cohesion: 0.06
Nodes (24): org.springframework.http.HttpStatus, org.springframework.security.web.csrf.CsrfToken, org.springframework.validation.annotation.Validated, org.springframework.web.bind.annotation.DeleteMapping, org.springframework.web.bind.annotation.PutMapping, org.springframework.web.bind.annotation.RequestMapping, org.springframework.web.bind.annotation.ResponseStatus, org.springframework.web.bind.annotation.RestController (+16 more)

### Community 8 - "PageQuery"
Cohesion: 0.06
Nodes (19): Global Constraints, UI Polish Bundle Implementation Plan, Other backend changes, ActivityController, AuditEventResponse, CustomerSummary, MovementResponse, CustomerInvoiceRow (+11 more)

### Community 9 - "OrderService"
Cohesion: 0.08
Nodes (19): Task 17: Order workspace — header, lines, totals, approvals, Task 1: Snapshots at confirm and the V10 migration, Task 7: Frontend, Cost snapshot, Data model — `V10__insights.sql`, The credited rep is the existing `sales_order.rep_id`, DiscountType, AMOUNT (+11 more)

### Community 10 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (16): Task 2: Shared kernel — errors, request id, principals, paging, Task 3: Baseline schema and database roles, Task 12: Revise confirmed orders, Task 5: Duplicate warning, org.junit.jupiter.api.Test, org.springframework.mock.env.MockEnvironment, FollowUpReminderTest, NoSpringCsrfPostProcessorTest (+8 more)

### Community 11 - "Settings"
Cohesion: 0.05
Nodes (21): com.microsoft.playwright.Browser, com.microsoft.playwright.Page, com.microsoft.playwright.Playwright, jakarta.annotation.PreDestroy, org.thymeleaf.TemplateEngine, CustomerSalesProfile, TaxTreatment, REGULAR (+13 more)

### Community 12 - "java.time.YearMonth"
Cohesion: 0.07
Nodes (30): Frontend (`crm-dashboard-ui`), Task 10: End-to-end smoke, Task 7: Insights page for sales and warehouse, routing and nav, Task 8: Owner dashboard page, Task 9: Sales targets admin page, Task 5: Insights and reports net of refunds, Task 7: Dashboard style C and "See more", API, in module `insights` (+22 more)

### Community 13 - ".lead"
Cohesion: 0.08
Nodes (5): LeadConvertIT, LeadDuplicatesIT, LeadEditIT, LeadsFixture, LeadsIT

### Community 14 - "InsightsFixture"
Cohesion: 0.10
Nodes (7): Task 4: Owner dashboard, Task 5: Warehouse dashboard, Task 3: Product report with pro-rata split, AdminInsightsIT, InsightsFixture, ReportsProductIT, WarehouseInsightsIT

### Community 15 - "DealsFixture"
Cohesion: 0.09
Nodes (6): Task 1: Table, create, list, get, summary, DealEditIT, DealLinkIT, DealReassignIT, DealsFixture, DealsIT

### Community 17 - "ReceivePurchaseOrderIT"
Cohesion: 0.05
Nodes (45): Explicitly deferred (not in this plan), Part B — Frontend (`crm-dashboard-ui`), Task 17: Branch, dependencies, structure, API client, auth state, Task 18: Component kit, Task 19: App shell, Task 20: Auth screens, Task 21: Profile & security, user and warehouse admin, Task 22: Settings, activity log, inbox, approval dialog (+37 more)

### Community 18 - "Inventory"
Cohesion: 0.08
Nodes (17): 3. Stock rules, Allocator, Reservation lifecycle (called from `OrderService`), AdjustmentSource, MANUAL, RETURN_DAMAGED, SHORT_PICK, TRANSIT_LOSS (+9 more)

### Community 19 - "PurchaseOrderService"
Cohesion: 0.08
Nodes (15): Global Constraints, CreditCheck, DraftFromSuggestionsRequest, PoReceiveLine, PoReceiveRequest, PoLineRequest, PoRequest, PoResendResponse (+7 more)

### Community 20 - ".createdOrder"
Cohesion: 0.08
Nodes (10): Part A — Backend (`crm`), Redesign #2 Sales Lifecycle — Implementation Plan, Review Focus, Task 11: Release, fulfil, cancel, Task 7: PDF rendering, quote PDF and Send quote, Task 8: Confirm and the approval checks, ConfirmIT, ReleaseCancelIT (+2 more)

### Community 21 - ".as"
Cohesion: 0.10
Nodes (3): Task 14: Missing-2307 report, customer order/invoice lists, final sweep, CustomerSelfServiceIT, ReportsIT

### Community 22 - "ProductUnit"
Cohesion: 0.05
Nodes (33): com.fasterxml.jackson.annotation.JsonInclude, ProductUnit, BOX, G, KG, L, M, ML (+25 more)

### Community 23 - "ReportRange"
Cohesion: 0.09
Nodes (24): Global Constraints, Reports (F-172) Implementation Plan, Review Focus, Task 1: Range parsing and error code, Task 4: Reports page, Task 5: End-to-end smoke, parse(), ReportBy (+16 more)

### Community 24 - "RefundService"
Cohesion: 0.05
Nodes (32): Global Constraints, Refunds Implementation Plan, Decisions, PaymentMethod, BANK_TRANSFER, CARD, CASH, CHECK (+24 more)

### Community 25 - "org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate"
Cohesion: 0.06
Nodes (19): java.sql.ResultSet, org.springframework.jdbc.core.namedparam.MapSqlParameterSource, org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate, FollowUpCounts, Due, FollowUpQueries, Overdue, AdSpendService (+11 more)

### Community 26 - "Role"
Cohesion: 0.11
Nodes (15): org.springframework.security.authentication.UsernamePasswordAuthenticationToken, org.springframework.security.core.AuthenticatedPrincipal, org.springframework.security.core.authority.SimpleGrantedAuthority, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder, InviteUserRequest, UpdateUserRequest, UserSummary, dominant() (+7 more)

### Community 27 - ".receive"
Cohesion: 0.17
Nodes (6): Task 2: Ledger, reservations and the Allocator, Task 4: Low / out of stock and order short on reservation, LineStock, AllocatorIT, Line, ReservationsIT

### Community 28 - "FollowUpService"
Cohesion: 0.07
Nodes (20): Task 1: Table, entity and the Manila day, org.junit.jupiter.api.BeforeAll, org.springframework.context.event.EventListener, FollowUp, Bucket, DONE, OVERDUE, TODAY (+12 more)

### Community 29 - "PaymentService"
Cohesion: 0.09
Nodes (17): Endpoints — `PosController`, `ADMIN` and `SALES`, 2. Events, Payment, PaymentRepository, PaymentRequest, PaymentResponse, Attachment, FORM_2307 (+9 more)

### Community 30 - "jakarta.persistence.Entity"
Cohesion: 0.08
Nodes (17): jakarta.persistence.Entity, jakarta.persistence.PreUpdate, jakarta.persistence.Table, org.hibernate.annotations.Immutable, AuditEvent, DeliveryOrderLine, RecoveryCode, StockAdjustment (+9 more)

### Community 31 - "TaxClass"
Cohesion: 0.09
Nodes (13): Task 5: Pure sales rules, TaxClass, VAT_EXEMPT, VATABLE, ZERO_RATED, Balances, Line, OrderTotals (+5 more)

### Community 32 - "RefundsIT"
Cohesion: 0.16
Nodes (6): Review Focus, Task 2: Request, approve, reject, cancel, Task 3: Payout — stock, credit memo number, notification, Task 6: Order responses, security matrix, API snapshot, Environment, RefundsIT

### Community 33 - "DeliveryOrdersIT"
Cohesion: 0.14
Nodes (7): Task 6: Delivery orders, Customer Status Emails Implementation Plan, Global Constraints, Review Focus, Task 1: Events: `PaymentRejected`, `DeliveryDispatched`, `OrderDelivered.deliveryOrderId`, Task 2: `StorageService.read` and `Fulfilment.mailView`, DeliveryOrdersIT

### Community 34 - "OrdersIT"
Cohesion: 0.08
Nodes (10): Task 6: Orders — create, edit, read, list, scope, history, Review Focus, Task 1: Backend sort infrastructure (`SortRequest`) applied to Orders and Customers, Task 2: Order search by customer name, Task 3: Sort keys on every other paged endpoint, Task 4: Frontend sorting (DataTable `sortKey`, `SortableHeader`, `useSortedRows`), Task 5: Image viewer, Task 6: Notification date and time (+2 more)

### Community 35 - "OrderStockIT"
Cohesion: 0.16
Nodes (4): Task 7: Sales integration, Task 5: Order lifecycle notifications, org.springframework.test.web.servlet.RequestBuilder, OrderStockIT

### Community 36 - "TargetService"
Cohesion: 0.10
Nodes (13): Task 6: API module and target card, CategoryTargetRequest, CategoryTargetRow, Category, SalesCategoryTarget, SalesCategoryTargetRepository, SalesTarget, SalesTargetRepository (+5 more)

### Community 37 - "org.springframework.context.annotation.Bean"
Cohesion: 0.09
Nodes (22): Task 3: REST + SSE endpoints, org.springframework.boot.web.servlet.FilterRegistrationBean, org.springframework.context.annotation.Bean, org.springframework.context.annotation.Configuration, org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity, org.springframework.security.config.annotation.web.builders.HttpSecurity, org.springframework.security.config.annotation.web.configuration.EnableWebSecurity, org.springframework.security.web.SecurityFilterChain (+14 more)

### Community 38 - "Task 2: Insights module, month parsing and sales targets"
Cohesion: 0.10
Nodes (10): Backend (`crm/crm`), Dashboards (#4) Implementation Plan, Global Constraints, Review Focus, Task 2: Insights module, month parsing and sales targets, Commission, InsightsMonth, AdCohortRow (+2 more)

### Community 39 - ".at"
Cohesion: 0.17
Nodes (6): Task 3: Sales rep dashboard, Task 1: Schema, enums and `Inventory.receiveReturn`, Review Focus, Task 2: Category progress on the rep dashboard (backend), Task 6: Category progress card on the sales dashboard (frontend), SalesInsightsIT

### Community 40 - "SupplierService"
Cohesion: 0.09
Nodes (11): Supplier edit and terms, SupplierCredit, SupplierOption, SupplierOptionController, SupplierPayment, SupplierPaymentRepository, SupplierPaymentRequest, SupplierPaymentResponse (+3 more)

### Community 41 - "UserAdminIT"
Cohesion: 0.15
Nodes (6): Task 9: Identity — tokens, mail, invites, user admin, password reset, bootstrap, AcceptInviteRequest, AppUser, ResetPasswordRequest, ResultActions, UserAdminIT

### Community 42 - "Invoice"
Cohesion: 0.06
Nodes (25): Backend (`crm`), Backend tests, Checkout flow, Components — `src/components/pos/`, Decisions, Emailed, Endpoints — new `PosController` at `/api/v1/pos`, `@PreAuthorize("hasAnyAuthority('ADMIN','SALES')")`, Frontend checks (+17 more)

### Community 43 - "org.springframework.data.jpa.repository.JpaRepository"
Cohesion: 0.10
Nodes (15): Task 2: `InventoryService.sellForPos`, org.springframework.data.jpa.repository.JpaRepository, org.springframework.data.jpa.repository.JpaSpecificationExecutor, org.springframework.data.jpa.repository.Lock, ApprovalRequestRepository, AuditEventRepository, ProductRepository, DealRepository (+7 more)

### Community 44 - "TwoFactorIT"
Cohesion: 0.19
Nodes (3): jakarta.servlet.http.Cookie, org.springframework.test.web.servlet.MvcResult, TwoFactorIT

### Community 45 - "PaymentsIT"
Cohesion: 0.17
Nodes (5): Task 10: Payments — record, verify, reject, 2307, Task 2: Upload proof after recording a payment, Task 2: Payment notifications and `PaymentVerified` event, org.springframework.mock.web.MockMultipartFile, PaymentsIT

### Community 46 - "TransferResponse"
Cohesion: 0.11
Nodes (12): ReceiveLineRequest, ReceiveRequest, TransferController, TransferLineRequest, TransferRequest, TransferLineResponse, TransferResponse, TransferStatus (+4 more)

### Community 47 - "LeadService"
Cohesion: 0.16
Nodes (7): Lead, LeadAssignRequest, LeadController, LeadRequest, LeadResponse, LeadScopes, LeadService

### Community 48 - "AttachmentsIT"
Cohesion: 0.13
Nodes (4): AttachmentAccessIT, AttachmentsAllOrNothingIT, AttachmentsFixture, AttachmentsIT

### Community 49 - "StorageService"
Cohesion: 0.09
Nodes (14): Attachments (M-08) Implementation Plan, Global Constraints, Review Focus, Task 1: StorageService — detect, put, presign for download, Task 2: Table, entity and access, Task 3: Upload, list, download, archive, Task 4: UI — FilesSection, Task 5: Place it, and e2e (+6 more)

### Community 50 - "jakarta.servlet.http.HttpServletRequest"
Cohesion: 0.11
Nodes (12): jakarta.servlet.http.HttpServletRequest, org.springframework.security.core.Authentication, org.springframework.security.web.context.HttpSessionSecurityContextRepository, org.springframework.session.web.http.CookieHttpSessionIdResolver, org.springframework.session.web.http.HttpSessionIdResolver, HeaderOrCookieSessionIdResolver, Override, Principals (+4 more)

### Community 51 - "org.springframework.web.bind.annotation.GetMapping"
Cohesion: 0.08
Nodes (8): org.springframework.web.bind.annotation.GetMapping, FileController, InsightsController, PortalOrderController, PortalProduct, FileControllerTest, Body, TestController

### Community 52 - "ServiceCallLoggingIT"
Cohesion: 0.11
Nodes (13): Task 2: Request line and business-step line, Task 3: Service calls and background IDs, org.junit.jupiter.api.extension.ExtendWith, org.springframework.boot.test.system.CapturedOutput, org.springframework.boot.test.system.OutputCaptureExtension, org.springframework.context.annotation.Import, ServiceCallLoggingIT.Probes, AuditLogLoggingIT (+5 more)

### Community 53 - ".customer"
Cohesion: 0.20
Nodes (3): Task 2: Engine (`AutoFollowUps`, `AutoRule`, `RestockRhythm`), org.springframework.cache.annotation.CacheEvict, AutoFollowUpsIT

### Community 54 - "PortalOrderService"
Cohesion: 0.12
Nodes (11): 5. API, DeclineRequest, PortalDeliveryStatus, DELIVERED, OUT_FOR_DELIVERY, PREPARING, PortalOrderResponse, PortalOrderService (+3 more)

### Community 56 - "org.springframework.http.ResponseEntity"
Cohesion: 0.15
Nodes (15): jakarta.validation.ConstraintViolationException, org.springframework.dao.OptimisticLockingFailureException, org.springframework.http.HttpHeaders, org.springframework.http.HttpStatusCode, org.springframework.http.MediaType, org.springframework.http.ProblemDetail, org.springframework.http.ResponseEntity, org.springframework.security.access.AccessDeniedException (+7 more)

### Community 57 - "ProductCategories"
Cohesion: 0.13
Nodes (7): CatalogPermissions, ProductCategories, ProductCategory, ProductCategoryController, ProductCategoryRepository, ProductCategoryRequest, ProductCategoryResponse

### Community 58 - ".toUser"
Cohesion: 0.09
Nodes (13): Task 1: Notifications core — types, self-skip, multi-user send, unread filter, 1. Notification catalogue, 2. Notifications page, bell, routing (frontend), 3. Approvals on record pages, 4. Backend changes, 5. Testing, Backend, Frontend (+5 more)

### Community 59 - "RestockRuleIT"
Cohesion: 0.16
Nodes (8): Task 3: Customer rules (RESTOCK, WIN_BACK, FIRST_ORDER) and the order-confirmed close, FirstOrderRuleIT, ApplicationEventPublisher, PlatformTransactionManager, RestockRuleIT, ApplicationEventPublisher, PlatformTransactionManager, WinBackRuleIT

### Community 60 - ".contains"
Cohesion: 0.18
Nodes (13): Review Focus, Task 2: Ad performance report, Task 3: Ad performance page (`crm-dashboard-ui`), Ad performance (spend vs acquired-customer value) — design, API (all `ADMIN` only), Data, Decisions, Frontend (`crm-dashboard-ui`) (+5 more)

### Community 61 - "CategoryTargetsIT"
Cohesion: 0.13
Nodes (4): Task 1: Category targets table and admin CRUD API, Task 4: Copy from last month includes category targets, CategoryTargetsIT, TargetsIT

### Community 62 - "Redesign #2 — Sales lifecycle"
Cohesion: 0.06
Nodes (32): 2. Data model, 3. Order lifecycle, 4. Money, invoices and payments, 5. Access and API, 6. Screens (`crm-dashboard-ui`), 7. Testing, approvals, Audit and notifications (+24 more)

### Community 63 - ".of"
Cohesion: 0.07
Nodes (22): Explicitly deferred (not in this plan), Part B — Frontend (`crm-dashboard-ui`), Task 15: Types, products screen, settings and customer fields, Task 16: Orders list and new order, Task 18: Workspace tabs — invoice, payments, revisions, history, Task 19: Customer sales tabs and the Missing 2307 report, Task 20: Portal order screens, Task 21: Sales end-to-end smoke (+14 more)

### Community 64 - "CustomerStatusMailsIT"
Cohesion: 0.21
Nodes (4): Task 3: `CustomerStatusMails`: confirmed, payment received, payment rejected, Task 4: Dispatched and delivered emails, jakarta.mail.internet.MimeMessage, CustomerStatusMailsIT

### Community 65 - ".issue"
Cohesion: 0.12
Nodes (11): jakarta.persistence.EntityManager, BootstrapAdmin, Subject, TokenPurpose, INVITE, PASSWORD_RESET, PAYMENT_PROOF, PORTAL_LOGIN (+3 more)

### Community 66 - "TotpService"
Cohesion: 0.12
Nodes (8): java.security.SecureRandom, javax.crypto.SecretKey, Base32, RecoveryCodeRepository, TotpService, TotpSetupResponse, EncryptionService, Base32Test

### Community 67 - "OrderAction"
Cohesion: 0.07
Nodes (26): org.junit.jupiter.params.provider.Arguments, org.junit.jupiter.params.provider.MethodSource, OrderAction, ACCEPT, CANCEL, CONFIRM, COVER_SHORTAGE, DECLINE (+18 more)

### Community 68 - "LoginIT"
Cohesion: 0.15
Nodes (6): Task 6: Identity — security config, sessions, login, logout, me, javax.sql.DataSource, org.springframework.session.data.redis.RedisIndexedSessionRepository, LoginRequest, LoginResponse, LoginIT

### Community 69 - ".followUp"
Cohesion: 0.17
Nodes (9): Review Focus, Task 4: Follow the customer on reassignment, Task 5: Morning bell, Task 6: UI — api, page, route, nav badge, Task 7: UI — add/edit drawer and rail sections, Task 8: Dashboard stat, bell link and e2e, Task 6: Overdue notification, FollowUpReassignIT (+1 more)

### Community 70 - ".run"
Cohesion: 0.26
Nodes (3): Task 4: Order rules (QUOTE_CHASE, QUOTE_EXPIRING, QUOTE_DECLINED, PAYMENT_OVERDUE) and their closes, PaymentOverdueRuleIT, QuoteRulesIT

### Community 71 - "org.springframework.data.jpa.repository.Query"
Cohesion: 0.13
Nodes (4): org.springframework.data.jpa.repository.Modifying, org.springframework.data.jpa.repository.Query, FollowUpRepository, AppUserRepository

### Community 72 - "LogRedactorTest"
Cohesion: 0.14
Nodes (8): Task 1: LogRedactor, LogRedactor, Render, Create, Customer, Login, LogRedactorTest, Node

### Community 73 - ".staff"
Cohesion: 0.13
Nodes (4): Product, ProductController, ProductRequest, ProductResponse

### Community 74 - "Sheets"
Cohesion: 0.13
Nodes (5): ImportResult, RowError, Sheets, Req, SheetsTest

### Community 75 - "CustomerAddresses"
Cohesion: 0.16
Nodes (6): AddressRequest, AddressResponse, CustomerAddress, CustomerAddresses, CustomerAddressRepository, PortalProfileController

### Community 76 - "PortalAuthIT"
Cohesion: 0.16
Nodes (4): Task 14: Portal identity (`portal` module), PortalLinkRequest, PortalRedeemRequest, PortalAuthIT

### Community 77 - "PortalOrdersIT"
Cohesion: 0.21
Nodes (3): Task 13: Portal orders, accept/decline, portal payments, auto-confirm, AutoConfirmIT, PortalOrdersIT

### Community 78 - "SettingKey"
Cohesion: 0.07
Nodes (29): SettingKey, APPROVAL_DISCOUNT_PERCENT_MAX, APPROVAL_WRITE_OFF_VALUE_MAX, COMPANY_ADDRESS, COMPANY_NAME, COMPANY_TIN, FOLLOW_UPS_AUTO_DEAL_STALLED_ENABLED, FOLLOW_UPS_AUTO_FIRST_ORDER_ENABLED (+21 more)

### Community 79 - "SecurityMatrixTest"
Cohesion: 0.09
Nodes (20): Task 15: Rate limits, idempotency, OpenAPI snapshot, security matrix, Automatic Follow-ups Implementation Plan, Global Constraints, API — `/api/follow-ups`, Data — Flyway `V11__follow_ups.sql`, Decisions (from the user), Follow-ups (F-141) — design, Goal (+12 more)

### Community 80 - "SendPurchaseOrderIT"
Cohesion: 0.23
Nodes (3): Task 5: Send with credit check and approval, Task 2: Send requires the downpayment, SendPurchaseOrderIT

### Community 81 - "jakarta.servlet.http.HttpServletResponse"
Cohesion: 0.13
Nodes (11): jakarta.servlet.FilterChain, jakarta.servlet.http.HttpServletResponse, org.springframework.beans.factory.annotation.Autowired, org.springframework.util.AntPathMatcher, org.springframework.web.util.ContentCachingResponseWrapper, AbsoluteSessionTimeoutFilter, Override, IdempotencyFilter (+3 more)

### Community 82 - "AttachmentService"
Cohesion: 0.16
Nodes (9): Attachment, AttachmentRepository, AttachmentResponse, AttachmentService, Checked, SubjectType, CUSTOMER, INVOICE (+1 more)

### Community 84 - "V5__inventory_fulfilment.sql"
Cohesion: 0.12
Nodes (25): user_warehouse, warehouse, warehouse_code_uq, warehouse_one_default, delivery_order_line_delivery_order_idx, stock_transfer_line_transfer_idx, stock_receipt_po_idx, delivery_order (+17 more)

### Community 85 - "TargetMilestonesIT"
Cohesion: 0.24
Nodes (5): Task 3: Target milestones, Task 3: Category milestone notifications, TargetMilestones, PaymentVerified, TargetMilestonesIT

### Community 86 - "org.springframework.data.redis.core.StringRedisTemplate"
Cohesion: 0.20
Nodes (13): jakarta.mail.Multipart, jakarta.mail.Session, java.lang.annotation.Retention, java.lang.annotation.Target, org.springframework.data.redis.core.StringRedisTemplate, org.springframework.mail.javamail.JavaMailSender, org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor, org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder (+5 more)

### Community 87 - "NotificationController"
Cohesion: 0.14
Nodes (7): Task 11: Notifications (carried over, re-keyed to users), org.springframework.data.domain.Page, org.springframework.data.domain.Pageable, Notification, NotificationController, NotificationRepository, NotificationResponse

### Community 88 - ".customers"
Cohesion: 0.08
Nodes (21): Global Constraints, Task 1: Migration, lead sources on customers, Ad Performance Implementation Plan, Global Constraints, 1. Backend module layout, 3. Identity & sessions, Flows, Portal identity (+13 more)

### Community 89 - "StockReadsIT"
Cohesion: 0.17
Nodes (4): Task 3: Stock reads, availability and receipts, Task 3: POS product list, ReceiptsIT, StockReadsIT

### Community 90 - "FollowUpsIT"
Cohesion: 0.20
Nodes (3): Task 2: Create, list and counts, Task 7: API — rule, closedReason, source filter, FollowUpsIT

### Community 92 - "ModularityTest"
Cohesion: 0.08
Nodes (17): Global Constraints, Part A — Backend (`crm`), Redesign #3 Inventory & Fulfilment — Implementation Plan, Review Focus, 1. Emails, 3. Components, 4. Error handling, 5. Testing (+9 more)

### Community 93 - "DeliveryService"
Cohesion: 0.20
Nodes (6): DeliveryOrderController, DeliveryLineResponse, DeliveryOrderResponse, DeliveryService, PickLineRequest, PickRequest

### Community 94 - "WarehouseResponse"
Cohesion: 0.16
Nodes (5): Warehouse, WarehouseController, WarehouseRepository, WarehouseRequest, WarehouseResponse

### Community 97 - "ServiceCallLogging"
Cohesion: 0.13
Nodes (9): java.lang.reflect.Method, org.aopalliance.intercept.MethodInvocation, org.springframework.aop.Advisor, org.springframework.aop.Pointcut, org.springframework.beans.factory.config.BeanPostProcessor, org.springframework.context.annotation.Role, org.springframework.core.ParameterNameDiscoverer, JobMdc (+1 more)

### Community 98 - "IntegrationTest.java"
Cohesion: 0.15
Nodes (16): org.springframework.boot.test.context.SpringBootTest, org.springframework.boot.test.context.TestConfiguration, org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc, org.springframework.context.ApplicationContextInitializer, org.springframework.context.ConfigurableApplicationContext, org.springframework.test.context.ActiveProfiles, org.springframework.test.context.ContextConfiguration, org.testcontainers.containers.MinIOContainer (+8 more)

### Community 99 - "Refunds — design (2026-11-16)"
Cohesion: 0.09
Nodes (20): 1. Data model, 2. Lifecycle, 3. Money and payment status, 4. Insights, reports, dashboard, 5. Notifications, 6. Credit memo, 7. Frontend (`crm-dashboard-ui`), 8. Testing (+12 more)

### Community 100 - "NotificationStreams"
Cohesion: 0.17
Nodes (9): org.springframework.data.redis.connection.Message, org.springframework.data.redis.connection.MessageListener, org.springframework.web.servlet.mvc.method.annotation.SseEmitter, Override, NotificationStreams, StreamController, OpenApiSnapshotTest, SseEventBuilder (+1 more)

### Community 101 - "RuleSettings"
Cohesion: 0.15
Nodes (6): AutoRule, Override, QuoteChaseRule, Override, QuoteExpiringRule, RuleSettings

### Community 102 - "NotificationStreamsIT"
Cohesion: 0.19
Nodes (7): Events (decided), Global Constraints, In-App Notifications Implementation Plan, Review Focus, Task 1: Live delivery — `NotificationStreams` + Redis fan-out, Task 2: Stored notifications — entity, migration, `NotificationService`, NotificationStreamsIT

### Community 103 - "LoginThrottle"
Cohesion: 0.17
Nodes (8): Task 23: Customers screens, LoginService, Outcome, LoginThrottle, Result, ALREADY_LOCKED, COUNTED, LOCKED

### Community 104 - "SupplierCreditIT"
Cohesion: 0.26
Nodes (4): Task 4: Credit math, payments, statement, Task 1: Downpayment percent and PO-linked payments, ResultActions, SupplierCreditIT

### Community 105 - "Redesign #1 — Foundation"
Cohesion: 0.09
Nodes (21): 10. Testing, 11. Deployment changes, 2. Data conventions (Postgres), 4. Authorization & scoping, 5. Approvals, 6. Audit, 7. Customers & warehouses (first vertical slice), 9. Frontend (`crm-dashboard-ui`) (+13 more)

### Community 106 - "FollowUpRule"
Cohesion: 0.11
Nodes (12): FollowUpRule, DEAL_STALLED, FIRST_ORDER, PAYMENT_OVERDUE, QUOTE_CHASE, QUOTE_DECLINED, QUOTE_EXPIRING, RESTOCK (+4 more)

### Community 107 - "CacheConfig"
Cohesion: 0.15
Nodes (14): Task 5: Dashboard caching (R-06), API — module `insights`, Caching, `GET /api/insights/admin` — role ADMIN, `GET /api/insights/sales` — role SALES, always the signed-in user (no `repId` parameter), `GET /api/insights/warehouse` — roles WAREHOUSE, ADMIN, Targets — role ADMIN, org.springframework.cache.annotation.CachingConfigurer (+6 more)

### Community 108 - "WarehousesIT"
Cohesion: 0.23
Nodes (6): Global Constraints, Part A — Backend (`crm`), Redesign #1 Foundation — Implementation Plan, Review Focus, Task 7: Warehouses module, WarehousesIT

### Community 109 - "AdSpendIT"
Cohesion: 0.20
Nodes (4): Task 1: Spend storage and API, AdSpendRequest, AdSpendRow, AdSpendIT

### Community 110 - "app_user"
Cohesion: 0.18
Nodes (20): app_setting, app_user, app_user_email_uq, approval_one_pending, approval_request, approval_subject_idx, audit_actor_idx, audit_at_idx (+12 more)

### Community 113 - "ApprovalType"
Cohesion: 0.16
Nodes (11): Task 2: Approvals — several requirements at once, system requests, decision event, ApprovalType, BELOW_COST, CREDIT_LIMIT, DISCOUNT, INVOICE_VOID, PO_OVER_CREDIT, REFUND (+3 more)

### Community 115 - "CreditMemoIT"
Cohesion: 0.17
Nodes (4): Task 4: Credit memo PDF, CreditMemoIT, Environment, PdfRendererTest

### Community 116 - "sales_order"
Cohesion: 0.16
Nodes (18): order_revision, payment_status_verified_idx, sales_order_rep_idx, sales_target, document_counter, invoice, invoice_one_active, invoice_order_idx (+10 more)

### Community 117 - "DealService"
Cohesion: 0.22
Nodes (3): DealReassignmentListener, DealService, OrderConfirmedListener

### Community 118 - "Task 13: Customers module (first scoped slice)"
Cohesion: 0.26
Nodes (3): Task 13: Customers module (first scoped slice), CustomerPermissions, CustomerScopingIT

### Community 119 - "SuggestionQuery"
Cohesion: 0.18
Nodes (7): Task 5: Admin editor for category targets (frontend), Row, SuggestionQuery, SuggestionGroup, SuggestionItem, SuggestionResponse, SuggestionMathTest

### Community 120 - "SuppliersIT"
Cohesion: 0.19
Nodes (3): Task 1: Schema, Supplier CRUD, security wiring, ResultActions, SuppliersIT

### Community 121 - "RequestIdFilter"
Cohesion: 0.12
Nodes (17): 1. Request line — `shared/AccessLogFilter`, 2. Business step line — `AuditLog.record`, 4. Redaction — `shared/LogRedactor`, 5. Background work, 6. Changing detail at runtime, 7. Files — `logback-spring.xml`, 8. UI (crm-dashboard-ui), Decisions (from the user) (+9 more)

### Community 122 - "UI polish bundle — design (2026-11-17)"
Cohesion: 0.11
Nodes (18): 1. Sorting on every table, 2. Order search by customer name, 3. Image viewer, 4. Notification date and time, 5. Dashboard style C, Backend, Component, Decisions (from the user) (+10 more)

### Community 123 - "Deal"
Cohesion: 0.18
Nodes (8): Deal, DealScopes, DealStage, DISCOVERY, LOST, NEGOTIATION, PROPOSAL, WON

### Community 124 - "DealResponse"
Cohesion: 0.18
Nodes (5): DealController, DealRequest, DealResponse, DealStageRequest, LinkRequest

### Community 126 - "RedisTestSupport"
Cohesion: 0.22
Nodes (6): AssertTrue, org.junit.jupiter.params.provider.CsvSource, org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory, org.testcontainers.containers.GenericContainer, RedisListenerConfigIT, RedisTestSupport

### Community 127 - "IdempotencyFilterIT"
Cohesion: 0.23
Nodes (7): Review Focus, Task 0: Commit the MinIO work, Task 1: Redis wiring and token revocation (R-01, R-02, R-09 part), Task 6: Idempotency-Key on creates (R-07), Task 7: Full suite, live smoke test, tracker, CountingController, IdempotencyFilterIT

### Community 128 - "FollowUpEditIT"
Cohesion: 0.28
Nodes (3): Task 3: Edit, done and reopen, FollowUpEditIT, PlatformTransactionManager

### Community 131 - "OrderBrief"
Cohesion: 0.14
Nodes (11): Deals (F-130) Implementation Plan, Global Constraints, Review Focus, Task 2: Edit and stages (except Won), Task 3: Linking orders, Task 6: UI — api, list, drawer, nav, Task 7: UI — deal page, Task 8: UI — customer rail and order link (+3 more)

### Community 132 - "SettingKey.java"
Cohesion: 0.25
Nodes (12): bankAccounts(), bool(), field(), invalid(), number(), of(), positiveIdOrNull(), text() (+4 more)

### Community 134 - ".diff"
Cohesion: 0.23
Nodes (3): Task 4: Audit module, AuditChangesTest, AuditLogIT

### Community 135 - "CustomerReassigned"
Cohesion: 0.12
Nodes (13): Follow-ups (F-141) Implementation Plan, Global Constraints, Task 5: Follow the customer on reassignment, Approach, Data — Flyway `V15__deals.sql`, Deals / opportunities (F-130) — design, Decisions (from the user), Goal (+5 more)

### Community 137 - "lombok.extern.slf4j.Slf4j"
Cohesion: 0.24
Nodes (7): lombok.extern.slf4j.Slf4j, lombok.RequiredArgsConstructor, org.springframework.data.redis.core.script.RedisScript, RateLimiter, Override, RateLimitFilter, Rule

### Community 138 - "CreateApprovalRequest"
Cohesion: 0.28
Nodes (3): ApprovalRequest, ApprovalResponse, CreateApprovalRequest

### Community 139 - "AttachmentAccess"
Cohesion: 0.27
Nodes (4): AttachmentAccess, InvoiceRef, InvoiceRow, OrderRow

### Community 140 - "DealOrder"
Cohesion: 0.18
Nodes (7): DealOrder.Key, jakarta.persistence.IdClass, ResponseEntity, DealOrder, Key, DealOrderRepository, DealRef

### Community 141 - "Backend (`crm`)"
Cohesion: 0.13
Nodes (14): Backend (`crm`), Frontend (`crm-dashboard-ui`), Global Constraints, Retail POS Implementation Plan, Review Focus, Task 10: Payment, success view and printed receipt, Task 1: Schema, enums and response fields, Task 3: `PosSaleService.checkout` (+6 more)

### Community 142 - "LeadStatus"
Cohesion: 0.14
Nodes (9): Task 7: UI — api, Lead sources page, customer form source, LeadCounts, LeadStatus, CONTACTED, CONVERTED, LOST, NEW, QUALIFIED (+1 more)

### Community 145 - "Automatic follow-ups — design (2026-11-17)"
Cohesion: 0.13
Nodes (14): 1. Data — `V24__auto_follow_ups.sql`, 2. Settings (`SettingKey`, admin-editable, validated like existing keys), 3. Daily scan — `followups/AutoFollowUps`, 4. Rules (each is one class in `followups/rules/`, implementing `AutoRule`), 5. Overdue notification, 6. API, 7. Frontend (`crm-dashboard-ui`), 8. Testing (+6 more)

### Community 146 - "Purchasing: suppliers, credit limits, purchase orders, reorder suggestions"
Cohesion: 0.13
Nodes (14): Daily reminder, Data model (`V30__purchasing.sql`), Decisions, Errors, Frontend (`crm-dashboard-ui`), Goal, Money (computed, never stored), Out of scope (+6 more)

### Community 147 - "ShippingMethod"
Cohesion: 0.14
Nodes (8): ShippingMethodRequest, ShippingMethod, AP_CARGO, CAPEX, DROP_AND_GO, LALAMOVE, MORETA_SHIPPING_LINES, SELF_PICKUP

### Community 149 - "PaymentTerms"
Cohesion: 0.14
Nodes (8): PaymentTerms, DUE_ON_RECEIPT, NET_15, NET_30, NET_60, DeliveryMethod, DELIVERY, PICKUP

### Community 152 - "DistributedLock"
Cohesion: 0.30
Nodes (6): Global Constraints, Redis Phase Implementation Plan, Task 3: Single-flight locks on customer links and staff accept (R-04), Task 4: Run the quotation expiry job on one instance (R-05), DistributedLock, DistributedLockIT

### Community 153 - "RateLimitFilterIT"
Cohesion: 0.36
Nodes (4): Task 2: Rate limiting (R-03), org.springframework.mock.web.MockFilterChain, org.springframework.mock.web.MockHttpServletResponse, RateLimitFilterIT

### Community 154 - "Task 10: Identity — TOTP 2FA and recovery codes"
Cohesion: 0.22
Nodes (4): Task 10: Identity — TOTP 2FA and recovery codes, RecoveryCodesResponse, Totp, TotpTest

### Community 157 - "DeliveryOrder"
Cohesion: 0.21
Nodes (7): DeliveryOrder, DeliveryOrderRepository, DeliveryStatus, CANCELLED, DELIVERED, DISPATCHED, PICKING

### Community 159 - "Review Focus"
Cohesion: 0.15
Nodes (11): Task 4: Fire the events, Global Constraints, Leads (F-120) Implementation Plan, Review Focus, Task 10: e2e, Task 2: Lead sources API, Task 3: Leads module — create, list, get, counts, Task 4: Edit, status, assign (+3 more)

### Community 160 - "Backend (`crm/crm`)"
Cohesion: 0.15
Nodes (12): Backend (`crm/crm`), Frontend (`crm-dashboard-ui`), Global Constraints, Notification copy (exact), Notifications Implementation Plan, Review Focus, Task 10: Remove Inbox, Task 11: Graph refresh and final check (+4 more)

### Community 161 - "ReorderReminderIT"
Cohesion: 0.38
Nodes (3): Task 8: Daily reorder reminder, ReorderReminderSchedule, ReorderReminderIT

### Community 162 - ".find"
Cohesion: 0.18
Nodes (7): LabelController, LabelKind, DO, PR, TR, WH, Label

### Community 163 - "MeController"
Cohesion: 0.36
Nodes (4): ChangePasswordRequest, MeController, UpdateMeRequest, MeResponse

### Community 164 - "Task 12: Approvals module"
Cohesion: 0.27
Nodes (3): Task 12: Approvals module, DecisionRequest, Guarded

### Community 165 - ".properties"
Cohesion: 0.17
Nodes (9): Global Constraints, Logging Across the App Implementation Plan, Review Focus, Task 4: Files, levels and the loggers endpoint, Task 5: Secrets never logged, Task 6: UI — Ref on errors, dev console, Global Constraints, Per-Category Sales Targets Implementation Plan (+1 more)

### Community 168 - "AdPerformanceService"
Cohesion: 0.29
Nodes (4): AdMonth, AdPerformance, AdRow, AdPerformanceService

### Community 169 - "V30__purchasing.sql"
Cohesion: 0.27
Nodes (10): purchase_order, purchase_order_line, purchase_order_line_po_idx, purchase_order_line_product_idx, purchase_order_supplier_status_idx, reorder_reminder_state, supplier, supplier_payment (+2 more)

### Community 170 - "Review Focus"
Cohesion: 0.35
Nodes (3): Review Focus, Task 8: Frontend, RestockRhythmTest

### Community 174 - "LeadSourceBackfillIT"
Cohesion: 0.35
Nodes (3): org.flywaydb.core.Flyway, org.springframework.jdbc.datasource.DriverManagerDataSource, LeadSourceBackfillIT

### Community 175 - "RetryingListenerContainer"
Cohesion: 0.31
Nodes (5): org.springframework.data.redis.connection.RedisConnectionFactory, org.springframework.data.redis.listener.RedisMessageListenerContainer, Override, RedisListenerConfig, RetryingListenerContainer

### Community 176 - "RedisSessionAdmin"
Cohesion: 0.36
Nodes (4): org.springframework.session.FindByIndexNameSessionRepository, org.springframework.session.Session, Override, RedisSessionAdmin

### Community 177 - "RestockRule.java"
Cohesion: 0.25
Nodes (4): RestockRhythm, Delivery, Override, RestockRule

### Community 178 - "PaymentOverdueRule"
Cohesion: 0.22
Nodes (3): Override, PaymentOverdueRule, Quotes

### Community 179 - "lead"
Cohesion: 0.31
Nodes (9): lead, lead_customer_idx, lead_email_idx, lead_phone_idx, lead_rep_status_idx, lead_source, lead_source_name_uq, lead_status_idx (+1 more)

### Community 182 - "MinioHealthIndicator"
Cohesion: 0.24
Nodes (6): Task 16: Deployment and CI, 8. Errors & observability, org.springframework.boot.health.contributor.Health, org.springframework.boot.health.contributor.HealthIndicator, Override, MinioHealthIndicator

### Community 183 - "Frontend (`crm-dashboard-ui`)"
Cohesion: 0.20
Nodes (9): Frontend (`crm-dashboard-ui`), Global Constraints, POS (#4) Implementation Plan, Review Focus, Task 5: API types and POS API module, Task 6: Cart maths, Task 7: POS page, Task 8: Proof upload, channel filter and badge (+1 more)

### Community 184 - "Attachments (M-08) — design"
Cohesion: 0.20
Nodes (9): API — `/api/attachments`, Attachments (M-08) — design, Data — Flyway `V13__attachments.sql`, Decisions (from the user), Goal, Out of scope, Rules, Screens (crm-dashboard-ui) (+1 more)

### Community 185 - "Purchasing: supplier downpayment terms, PO document, resend"
Cohesion: 0.20
Nodes (9): Data model (`V31__purchasing_terms.sql`), Decisions, Frontend (`crm-dashboard-ui`), Goal, Out of scope, PO document, Purchasing: supplier downpayment terms, PO document, resend, Send rule (+1 more)

### Community 187 - "transform.sql"
Cohesion: 0.22
Nodes (4): l, o, pg_temp.sys(), pg_temp.uid()

### Community 188 - "Task 1: Branch, dependencies, legacy removal, test harness"
Cohesion: 0.28
Nodes (5): Task 1: Branch, dependencies, legacy removal, test harness, org.junit.jupiter.params.ParameterizedTest, org.junit.jupiter.params.provider.ValueSource, IdempotencyFilterPathsTest, RedisTimeoutConfigTest

### Community 189 - "package.json"
Cohesion: 0.22
Nodes (8): tailwindcss, @tailwindcss/cli, devDependencies, tailwindcss, @tailwindcss/cli, private, scripts, build

### Community 190 - "Candidate"
Cohesion: 0.31
Nodes (3): Candidate, DealStalledRule, Override

### Community 191 - "FakeRule"
Cohesion: 0.36
Nodes (3): FakeRule, Fakes, Override

### Community 192 - "Review Focus"
Cohesion: 0.25
Nodes (7): Global Constraints, Purchasing Implementation Plan, Review Focus, Task 10 (frontend): Suppliers pages, Task 11 (frontend): Purchase order pages, Task 12 (frontend): Reorder suggestions, product fields, notification link, Task 9: API contract and module check

### Community 196 - "PoStatus"
Cohesion: 0.25
Nodes (7): PoStatus, CANCELLED, DRAFT, PARTIALLY_RECEIVED, PENDING_APPROVAL, RECEIVED, SENT

### Community 197 - "follow_up"
Cohesion: 0.36
Nodes (6): follow_up, follow_up_customer_idx, follow_up_open_idx, follow_up_order_idx, auto_follow_up_run, follow_up_open_rule_idx

### Community 198 - "migrate.py"
Cohesion: 0.43
Nodes (6): copy_legacy(), env(), main(), One-time MySQL -> Postgres migration (P5-1). See deploy/migrate/CUTOVER.md.…, Records which referenced uploads exist on disk, so proofs can become…, stat_files()

### Community 199 - "Redesign #4 — Dashboards"
Cohesion: 0.29
Nodes (6): Decisions, Figures, Frontend — `crm-dashboard-ui`, Goal, Redesign #4 — Dashboards, Testing

### Community 200 - "Portal quote requests and reorder — design (2026-11-22)"
Cohesion: 0.29
Nodes (6): API, Decisions, Goal, Out of scope, Portal quote requests and reorder — design (2026-11-22), UI

### Community 201 - "Per-category sales targets — design"
Cohesion: 0.29
Nodes (6): API (ADMIN), Notifications, Out of scope, Per-category sales targets — design, Schema, What

### Community 202 - "LogLevelController.java"
Cohesion: 0.52
Nodes (3): org.springframework.boot.logging.LoggingSystem, LogLevelBody, LogLevelController

### Community 205 - "WarehouseInsights"
Cohesion: 0.48
Nodes (4): DeliveryRef, Today, Transfers, WarehouseInsights

### Community 207 - "deal"
Cohesion: 0.52
Nodes (6): deal, deal_customer_idx, deal_order, deal_order_order_uq, deal_rep_stage_idx, deal_stage_idx

### Community 208 - ".convert"
Cohesion: 0.47
Nodes (3): com.fasterxml.jackson.annotation.JsonIgnore, jakarta.validation.constraints.AssertTrue, LeadConvertRequest

### Community 209 - "Production cutover (P5-2)"
Cohesion: 0.33
Nodes (5): Afterwards, Before the window, Production cutover (P5-2), Rollback, Steps

### Community 210 - "Reports (F-172)"
Cohesion: 0.33
Nodes (5): Decisions, Frontend, in `crm-dashboard-ui`, Goal, Reports (F-172), Testing

### Community 211 - "Customer self-service profile — design (2026-11-22)"
Cohesion: 0.33
Nodes (5): API (portal, CUSTOMER only, scoped to the contact's company), Customer self-service profile — design (2026-11-22), Decisions, Goal, Out of scope

### Community 212 - ".hasOverdue"
Cohesion: 0.33
Nodes (4): Decisions, Goal, Out of scope, Statements of account, AR aging and overdue reminders — design (2026-11-22)

### Community 213 - "org.springframework.core.env.Environment"
Cohesion: 0.53
Nodes (3): jakarta.annotation.PostConstruct, org.springframework.core.env.Environment, EncryptionSecretsCheck

### Community 214 - "CrmApplication"
Cohesion: 0.53
Nodes (4): org.springframework.boot.autoconfigure.SpringBootApplication, org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration, org.springframework.scheduling.annotation.EnableScheduling, CrmApplication

### Community 215 - "ApprovalStatus"
Cohesion: 0.33
Nodes (5): ApprovalStatus, APPROVED, CANCELLED, PENDING, REJECTED

### Community 216 - "RefundBadge"
Cohesion: 0.40
Nodes (5): of(), RefundBadge, FULL, NONE, PARTIAL

### Community 218 - "refund"
Cohesion: 0.60
Nodes (5): money_movement, refund, refund_line, refund_line_refund_idx, refund_order_idx

### Community 219 - "V26__product_category.sql"
Cohesion: 0.40
Nodes (4): product_category, product_category_id_idx, product_category_name_uq, sales_category_target

### Community 220 - "Task 4: Checkout"
Cohesion: 0.40
Nodes (4): Backend (`crm/crm`), Task 1: Sales channel and POS warehouse setting, Task 4: Checkout, Emailing

### Community 221 - "Review Focus"
Cohesion: 0.40
Nodes (4): Purchasing Terms and PO Document Implementation Plan, Review Focus, Task 5: Frontend supplier edit, downpayment field and linked payments, Task 6: Frontend PO page document actions and downpayment gate

### Community 222 - "Staff Today queue — design (2026-11-23)"
Cohesion: 0.40
Nodes (4): Decisions, Goal, Out of scope, Staff Today queue — design (2026-11-23)

### Community 226 - "gradlew"
Cohesion: 0.83
Nodes (3): gradlew script, die(), warn()

### Community 230 - "customer_address"
Cohesion: 0.83
Nodes (3): customer_address, customer_address_customer, customer_address_one_default

## Knowledge Gaps
- **626 isolated node(s):** `o`, `l`, `01-roles.sh script`, `PENDING`, `APPROVED` (+621 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 945 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **73 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Scope` connect `Scope` to `org.springframework.jdbc.core.JdbcTemplate`, `CurrentActor`, `org.springframework.transaction.annotation.Transactional`, `org.springframework.web.bind.annotation.PostMapping`, `PageQuery`, `OrderService`, `AttachmentAccess`, `DealOrder`, `Settings`, `LeadStatus`, `.as`, `ReportRange`, `RefundService`, `org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate`, `Role`, `FollowUpService`, `PaymentService`, `Invoice`, `LeadService`, `AttachmentsIT`, `org.springframework.web.bind.annotation.GetMapping`, `.csrf`, `AttachmentService`, `.customers`, `.summary`, `Redesign #1 — Foundation`, `DealService`, `Deal`, `DealResponse`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Why does `Role` connect `Role` to `org.springframework.jdbc.core.JdbcTemplate`, `CurrentActor`, `org.springframework.stereotype.Component`, `Scope`, `org.springframework.transaction.annotation.Transactional`, `org.springframework.web.bind.annotation.PostMapping`, `.diff`, `org.springframework.web.bind.annotation.RestController`, `PageQuery`, `AttachmentAccess`, `.lead`, `InsightsFixture`, `DealsFixture`, `Inventory`, `.as`, `LeadSourcesIT`, `jakarta.persistence.Entity`, `MeController`, `TargetService`, `Task 12: Approvals module`, `UserAdminIT`, `TwoFactorIT`, `AttachmentsIT`, `StorageService`, `org.springframework.web.bind.annotation.GetMapping`, `.customer`, `LogLevelIT`, `.csrf`, `.toUser`, `LoginIT`, `org.springframework.data.jpa.repository.Query`, `.product`, `org.springframework.data.redis.core.StringRedisTemplate`, `SettingsIT`, `CatalogIT`, `WarehousesIT`, `ApprovalsIT`, `SessionManagementIT`, `Task 13: Customers module (first scoped slice)`, `UserAdminService`?**
  _High betweenness centrality (0.042) - this node is a cross-community bridge._
- **Why does `AuditAction` connect `AuditAction` to `CurrentActor`, `org.springframework.stereotype.Component`, `Scope`, `org.springframework.transaction.annotation.Transactional`, `org.springframework.web.bind.annotation.RestController`, `PageQuery`, `org.junit.jupiter.api.Test`, `LogLevelController.java`, `PortalOrdersIT`, `PaymentsIT`, `.json`, `AttachmentService`, `.createdOrder`, `.as`, `PaymentService`, `.customers`, `InventorySchemaIT`, `Review Focus`?**
  _High betweenness centrality (0.038) - this node is a cross-community bridge._
- **What connects `o`, `l`, `01-roles.sh script` to the rest of the system?**
  _626 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.springframework.jdbc.core.JdbcTemplate` be split into smaller, more focused modules?**
  _Cohesion score 0.07440574903261471 - nodes in this community are weakly interconnected._
- **Should `CurrentActor` be split into smaller, more focused modules?**
  _Cohesion score 0.04627310673822302 - nodes in this community are weakly interconnected._
- **Should `org.springframework.stereotype.Component` be split into smaller, more focused modules?**
  _Cohesion score 0.036516129032258066 - nodes in this community are weakly interconnected._