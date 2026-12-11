# Endpoint search and pagination review

## Commit reviewed

- Commit: `a0b4ce8f4a1794de705c71615e266e37e6acd43a`
- Message: `search and paginated endpoints`
- Commit date: 3 December 2026
- Scope: five GET list endpoints, their service/repository implementations, a shared paging DTO, and a shared fuzzy-search helper.
- Follow-up (uncommitted, 11 December 2026): date-range and customer-type filters on the sales return list; category, status, manufacturer, stock-level and expiry filters on the product stock summary; new `GET /product/stock-summary/filter-options`.

## Endpoints changed

All five endpoints accept optional query parameters `page`, `size`, and `search`. `page` is zero-based (default `0`); `size` defaults to `20` and is capped at `100`. If a supplied size is less than one, the service uses the default. A negative page is treated as page zero. An absent or punctuation-only search term means no text filter. The underlying page query also returns total row count and page count.

| Endpoint | Search fields | Default ordering |
| --- | --- | --- |
| `GET /allBilling` | Bill number, OP/IP number, customer name, phone, patient number, doctor name | Billing ID descending (newest first) |
| `GET /allCustomer` | Customer name, phone, patient number | Customer name, then customer ID |
| `GET /doctor/allDoctor` | Doctor name | Doctor name, then doctor ID |
| `GET /sales-return/allSalesReturn` | Sales return number, bill number, customer name, phone | Sales return ID descending (newest first) |
| `GET /product/stock-summary` | Product name, brand name | Product name, then product ID |

### Exact bill lookup

`GET /billing/byBillNo?billNo=BILL-2026-00581` returns the complete matching bill for the pharmacy selected by the request's `X-Pharmacy-Id` context. It requires the existing `SALES/SALES/VIEW` permission. Use this when a client has an exact bill number and needs that bill's full details; `/billing/allBilling` remains a paginated list, so its search result can be on a different page. The lookup returns a single `BillingDto` (including returned quantities and sales-return/payment summary); if the number is missing or not found in the selected pharmacy, the request returns an error.

### Billing dashboard summary

`GET /billing/dashboardSummary` returns pharmacy-scoped aggregates for the dashboard without loading a page of bill DTOs. `today.billCount` and `today.revenue` cover bills created today; revenue uses `totalNetAmountAfterRoundOff` when present and otherwise `totalNetAmount`. `today.pendingPayments` is a count of all bills in `PARTIAL` or `UNPAID` status, regardless of bill date. `salesOverview.salesByDay` contains every date in the rolling 30 calendar days through today, with payable sales and bill count (zero-filled days included). `paymentStatus` and `patientVisits` are grouped across all bills for the selected pharmacy, matching the current dashboard charts. The route has no method-level `@PreAuthorize` permission check; it still requires an authenticated user and the normal `X-Pharmacy-Id` context.

### Sales return list filters

`GET /sales-return/allSalesReturn` also accepts three optional filters, each skipped when absent and ANDed with the pharmacy scope and `search`:

| Param | Format | Meaning |
| --- | --- | --- |
| `fromDate` | `yyyy-MM-dd` | Returns dated on or after this day (`salesReturnDate >= fromDate 00:00`) |
| `toDate` | `yyyy-MM-dd` | Returns dated on or before this day (`salesReturnDate < toDate+1 00:00`, so the whole end day is included) |
| `customerType` | `CustomerType` enum: `WALK_IN`, `REGISTERED`, `OP_PATIENT`, `IP_PATIENT`, `DAYCARE`, `CORPORATE`, `BUSINESS`, `INSURANCE` | The customer type of the bill the return belongs to |

All three are applied in the database query, so paging and `totalElements` reflect the filtered set. A malformed date or an unknown `customerType` fails parameter binding (`400 Bad Request`). A `fromDate` later than `toDate` returns an empty page.

### Product stock summary filters

`GET /product/stock-summary` now binds its query params to `ProductStockSummaryFilter` (`@ModelAttribute`). `search` works as before; the new params are all optional:

| Param | Values | Applied |
| --- | --- | --- |
| `categoryId` | Category master ID | In the database query |
| `status` | `ACTIVE`, `NEAR_EXPIRY`, `EXPIRED`, `OUT_OF_STOCK` (matches the row's `overallStatus`), or `LOW_STOCK` (1–10 units in stock) / `SLOW_MOVING` (in stock and at most 5 net units sold in the last 30 days, including no sales) | In memory |
| `manufacturer` | Exact manufacturer name, as returned by `/stock-summary/filter-options` | In memory |
| `stockLevel` | `low` (1–10 units) or `out` (no stock) | In memory |
| `expiryWithinDays` | Integer; nearest in-stock expiry no later than today + N days (already expired included) | In memory |
| `hasExpired` | `true` = at least one in-stock expired batch | In memory |
| `hasNearExpiry` | `true` = at least one in-stock near-expiry batch | In memory |

`status` and `stockLevel` are case-insensitive; `manufacturer` must match exactly. `false` for `hasExpired` / `hasNearExpiry` means no restriction.

**Two execution paths.** When only `search` and/or `categoryId` are set, the endpoint keeps the database-paged path: one page of products is queried and stock is loaded only for that page. When any computed filter is set (`ProductStockSummaryFilter.needsComputedFilter()`), status, stock level, expiry and manufacturer cannot be expressed as stored columns, so the service loads every product matching the database spec, all stock rows for the location, builds each summary, filters, then slices the requested page with `PageImpl`. `count`, `page`, `size`, and `totalPages` remain correct for the filtered set. These filters replace equivalent filtering that the inventory screen previously did in the browser.

`SLOW_MOVING` additionally reads net units sold through `AuditReportsService.getInventorySalesReport` for the last 30 days (today included), paging through the report 100 rows at a time. A pharmacy reads its own sales; a warehouse, which has no sales of its own, reads every pharmacy the user can access. Report rows carry only product names, so sales are matched to products by trimmed, lower-cased product name.

Thresholds are constants in `ProductServiceImpl`: `LOW_STOCK_MAX = 10`, `SLOW_MOVING_DAYS = 30`, `SLOW_MOVING_MAX_UNITS = 5`.

### Stock summary filter options

`GET /product/stock-summary/filter-options` returns the choices for the category and manufacturer filters, derived from the products assorted to the current location (pharmacy or warehouse):

```json
{
  "message": "Stock summary filter options retrieved successfully",
  "data": {
    "categories": [ { "productCategoryId": 3, "productCategoryName": "Tablet" } ],
    "manufacturers": [ "Example Pharma" ]
  }
}
```

Categories are de-duplicated by ID and sorted by name (case-insensitive, nulls last); manufacturers are de-duplicated and sorted case-insensitively, blanks skipped. Like `/stock-summary`, the route has no method-level `@PreAuthorize`.

The billing, customer, doctor, and sales-return routes retain their existing authentication/authorization checks. The product stock summary response retains `message` and `data`, changes `count` to the total matching records across all pages, and adds `page`, `size`, and `totalPages`. Its `data` contains only the requested page. The other four return `PageResponse<T>` with `content`, `page`, `size`, `totalElements`, and `totalPages`.

Example: `GET /allCustomer?page=1&size=20&search=9845%2012` asks for the second page and searches normalized customer name, phone, and patient number fields.

## Why paging and search were added

- Paging bounds the amount of list data returned and processed in one request. It avoids loading and serializing every matching bill, customer, doctor, return, or stock summary at once, making list screens more manageable as records grow.
- Search lets clients narrow a list to useful records without downloading and filtering the full list on the client.
- Stable sort keys make page ordering predictable, including a unique ID tie-breaker for customer, doctor, and product name sorts.
- Product stock summary now retrieves inventory rows only for products on the current page, reducing unrelated stock reads.
- Bill list return totals/documents are now fetched for the current page's billing IDs, rather than the entire pharmacy's bills, while still grouping them in batched queries instead of one query per bill.

## How the implementation works

### Shared pagination response

`dto/common/PageResponse.java` wraps a page's content and metadata. `PageResponse.request(page, size, sort)` clamps the page and size and creates Spring Data's `Pageable` using `PageRequest`. `PageResponse.of(page, content)` transfers the database page metadata alongside mapped DTOs.

Each changed service calls repository `findAll(Specification, Pageable)`, maps only that page's entities into the existing DTOs, then wraps the mapped content with `PageResponse.of`. Product stock summary additionally loads the current page's inventory rows and aggregates them into stock summaries.

### Search normalization and criteria

`repository/support/FuzzySearch.java` normalizes a query in Java by lowercasing it and removing non-letter/non-digit characters. For each searchable column it creates a Criteria API `LIKE` predicate against a PostgreSQL `regexp_replace(lower(column), '[^[:alnum:]]', '', 'g')` expression. The normalized term is wrapped in `%...%`; predicates across fields are ORed, then combined with the pharmacy/location restriction. Thus searches ignore case, spaces, and punctuation and match substrings.

The service specifications keep every result scoped to the caller's pharmacy or current location. Billing and sales-return specifications use joins for count queries and fetch joins for result queries so related customer/doctor/bill data needed for search or DTO mapping can be obtained efficiently. Product stock summary fetches product category for result rows and skips that fetch in the count query.

## Changed classes and methods

### Controllers

- `BillingController.getAllBillings`: accepts `page`, `size`, and `search` and forwards them to the service.
- `BillingController.getDashboardSummary`: returns pharmacy-scoped dashboard aggregates without paginating or serializing bill DTOs.
- `CustomerController.getAllCustomers`: accepts and forwards the same parameters.
- `DoctorDetailsController.getAllDoctors`: accepts and forwards the same parameters.
- `SalesReturnController.getAllSalesReturns`: accepts and forwards the same parameters plus optional `fromDate`, `toDate` (ISO dates) and `customerType`.
- `ProductController.getProductStockSummaries`: binds `search` and the new filters into `ProductStockSummaryFilter` via `@ModelAttribute`, forwards them, and constructs the product endpoint's paged JSON response.
- `ProductController.getProductStockFilterOptions`: new `GET /product/stock-summary/filter-options`, wraps `ProductStockFilterOptionsDto` in `message` / `data`.

### Service contracts and implementations

- `BillingService.getAllBillings` / `BillingServiceImpl.getAllBillings`: now return `PageResponse<BillingDto>`; new private `billingListSpec` applies pharmacy scope, related-field search, and fetch behavior. `toDtosWithReturns` now takes only the current bill page and batches return-detail sums and return document lookups using those billing IDs.
- `BillingService.getDashboardSummary` / `BillingServiceImpl.getDashboardSummary`: aggregate a 30-day daily sales series plus all-time payment status, patient type, and outstanding bill counts with pharmacy-scoped repository queries.
- `CustomerService.getAllCustomers` / `CustomerServiceImpl.getAllCustomers`: now return `PageResponse<CustomerManagementDto>` with pharmacy-scoped search and sorting.
- `DoctorDetailsService.getAllDoctors` / `DoctorDetailsServiceImpl.getAllDoctors`: now return `PageResponse<DoctorDetailsDto>` with pharmacy-scoped doctor-name search and sorting.
- `SalesReturnService.getAllSalesReturns` / `SalesReturnServiceImpl.getAllSalesReturns`: now return `PageResponse<SalesReturnDto>` and take `fromDate`, `toDate`, `customerType`; private `salesReturnListSpec` builds a predicate list (pharmacy scope, optional search over return, bill, and customer fields, optional date range on `salesReturnDate`, optional bill `customerType`) and handles joins for count versus result queries.
- `ProductService.getProductStockSummaries` / `ProductServiceImpl.getProductStockSummaries`: now return `PageResponse<ProductStockSummaryDto>` and take a `ProductStockSummaryFilter`; private `stockSummarySpec(loc, term, categoryId)` scopes product selection, search and category to the active pharmacy/warehouse. `stockRowsForProducts` fetches inventory only for the current page's product IDs on the database-paged path.
- `ProductServiceImpl.filteredStockSummaryPage` (new, private): computed-filter path; summarises all spec matches, applies `matchesStockFilter`, and slices the page.
- `ProductServiceImpl.matchesStockFilter` (new, private static): applies `status`, `manufacturer`, `stockLevel`, `expiryWithinDays`, `hasExpired`, `hasNearExpiry` to a built summary.
- `ProductServiceImpl.netUnitsSoldByProductName` (new, private): pages through the inventory sales report for the `SLOW_MOVING` status; only called when that status is requested.
- `ProductService.getProductStockFilterOptions` / `ProductServiceImpl.getProductStockFilterOptions` (new): distinct categories and manufacturers of the location's products.

### Repositories and shared helpers

- `BillingRepository`, `CustomerManagementRepository`, `DoctorDetailsRepository`, `SalesReturnRepository`, and `ProductDetailsRepository` now extend Spring Data JPA `JpaSpecificationExecutor` to support criteria-based paginated queries. The old unpaged finder methods used by these list routes were removed.
- `BillingRepository` dashboard aggregate queries: return daily payable totals, payment-status counts, customer-type counts, and the count of `PARTIAL` / `UNPAID` bills without loading full bill entities.
- `InventoryRepository.findStockForProducts` and `WarehouseInventoryRepository.findStockForProducts`: retrieve batch-bearing stock rows for selected product IDs at one pharmacy or warehouse.
- `SalesReturnDetailsRepository.sumReturnedQuantityByBillingIds`: replaces the pharmacy-wide aggregate with an aggregate restricted to the current bill IDs.
- `SalesReturnRepository.findAllByBilling_BillingIdInOrderBySalesReturnIdAsc`: supports the current bill page's return-document enrichment; the old pharmacy-wide list finder was removed.
- `PageResponse` and `FuzzySearch`: new shared DTO/helper classes described above.

### New DTOs

- `dto/product/ProductStockSummaryFilter`: Lombok `@Data` query-param holder for `/product/stock-summary`; `needsComputedFilter()` decides between the database-paged and in-memory paths.
- `dto/product/ProductStockFilterOptionsDto`: record of `categories` (`CategoryOption(productCategoryId, productCategoryName)`) and `manufacturers` (strings).

## Known trade-offs

- The stock-summary computed-filter path loads every product and stock row for the location per request, so its cost grows with catalogue size rather than page size. If it becomes slow, candidates for moving into SQL are `stockLevel`/`LOW_STOCK` (aggregate stock per product) and `hasExpired`/`hasNearExpiry`/`expiryWithinDays` (batch expiry dates).
- `SLOW_MOVING` adds the inventory sales report query, one call per 100 report rows, and matches sales to products by name, so two products with the same name share their sales count.
- `getProductStockFilterOptions` loads all of the location's products to collect distinct values; a `SELECT DISTINCT` query would be cheaper if the catalogue grows large.

## Imports and dependencies

The commit adds no Maven dependency and does not change `pom.xml`. It uses libraries already present through the existing Spring Boot Data JPA and JPA dependencies:

- Spring Data `Page`, `Sort`, `PageRequest`, `Pageable`, and `JpaSpecificationExecutor` for database paging and dynamic specifications.
- JPA Criteria API `Specification`, `CriteriaBuilder`, `Predicate`, `Expression`, `Join`, and `JoinType` for dynamic field search, location constraints, and conditional joins/fetches.
- Java `Locale` for locale-stable case normalization and existing Java collections/streams for page mapping.

PostgreSQL's built-in `regexp_replace` function is invoked through the JPA Criteria API; this is a database function requirement, not a newly imported Java package or Maven dependency. Lombok annotations on `PageResponse` use the project's existing Lombok dependency.

## Notes for API clients

- Requests that omit all three parameters still work, but now return the first 20 rows in a page envelope instead of the prior unbounded list. Clients that consumed a bare array should update to read `content` (or `data` for `/product/stock-summary`).
- Product `count` changes meaning from the size of the returned list to the total number of matching products; use `size` and `totalPages` for page metadata.
- Search is substring matching after punctuation and whitespace removal. A query consisting only of punctuation/spacing normalizes to empty and returns an unfiltered page.
- `page` is zero-based. `size` is limited to 100, including when a larger value is requested.
  