# Endpoint search and pagination review

## Commit reviewed

- Commit: `a0b4ce8f4a1794de705c71615e266e37e6acd43a`
- Message: `search and paginated endpoints`
- Commit date: 3 December 2026
- Scope: five GET list endpoints, their service/repository implementations, a shared paging DTO, and a shared fuzzy-search helper.
- Follow-up (uncommitted, 11 December 2026): date-range and customer-type filters on the sales return list; category, status, manufacturer, stock-level and expiry filters on the product stock summary; new `GET /product/stock-summary/filter-options`.
- Follow-up (uncommitted, 15 December 2026): stock adjustment list paginated with search and reason filter; new paginated, filtered user list `GET /user/page` and its `GET /user/filter-options`.
- Follow-up (uncommitted, 15 December 2026): warehouse (stock) return list `GET /warehouse-return/getAll` paginated with search, stock return type, status, date-range and sending-pharmacy (`fromPharmacyId`, warehouse callers) filters.
- Follow-up (uncommitted, 16 December 2026): inter-store transfer list `GET /warehouse/distribution/warehouse/source` and stock receipt list `GET /warehouse/distribution/warehouse/destination` paginated with search, current-status and date-range filters.
- Follow-up (uncommitted, 16 December 2026): new paged, filtered supplier list `GET /supplier/page` with `GET /supplier/filter-options`, and new paged, filtered supplier payment list `GET /supplier-payments/page` with `GET /supplier-payments/filter-options`. `/supplier/allSupplier` and `/supplier-payments/allSupplierPayments` are unchanged.
- Follow-up (uncommitted, 18 December 2026): new paged, filtered purchase return list `GET /purchase-return/page` (`/purchase-return/allPurchaseReturn` is unchanged); transfer explorer list `GET /warehouse/distribution/warehouse/list` paginated with search, status, date-range and source / destination store filters, plus new `GET /warehouse/distribution/warehouse/list/filter-options`.
- Follow-up (uncommitted, 21 December 2026): new paged, searchable Goods Receipt list `GET /purchase/page` (`/purchase/allPurchase` is unchanged); `GET /product/stock-summary/organization` paginated with `search` for the Goods Receipt product dropdown, which loads 10 products at a time as it scrolls. Later the same day: `/purchase/page` gained supplier, payment type, return status and invoice date filters plus `returnedLines`, and the Add Purchase Return invoice picker moved to it.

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

### Stock adjustment list

`GET /stock-adjustment/allStockAdjustment` previously returned every adjustment at the caller's location as a bare JSON array. It now returns `PageResponse<StockAdjustmentDto>` and accepts:

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 |
| `search` | none | Adjustment number, product name, batch number (fuzzy: case, spaces and punctuation ignored) |
| `reason` | none | `stockAdjustmentReason`, exact and case-sensitive after trimming |

Ordering is unchanged: `stockAdjustmentId` descending (newest first). Scope is unchanged too: adjustments at the current warehouse (`warehouseId`) or pharmacy (`pharmacyId`), and for a pharmacy the caller must still be assigned to it. The `STOCK_ADJUSTMENT/STOCK_ADJUSTMENT/VIEW` permission still applies.

The two unpaged repository finders `findByPharmacyId` / `findByWarehouseId` were replaced by one specification, `stockAdjustmentListSpec`, which takes the location column as a parameter. Product and batch are fetch-joined for result rows (they appear on every row and are searched) and plain-joined in the count query, the same pattern as billing and sales returns.

### Warehouse return list

`GET /warehouse-return/getAll` previously returned every stock return of the caller's location as a bare JSON array, with all lines fetched. It now returns `PageResponse<WarehouseReturnDto>` and accepts:

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 |
| `search` | none | Stock return number, or product name / batch number on any of its lines (fuzzy) |
| `stockReturnType` | none | `Damaged – Inter-Store Transfer` or `Pharmacy Inventory`. Compared on letters and digits only, lower-cased, so case, spaces and the kind of dash don't matter (`damaged - inter store transfer` matches). Exact otherwise, not a substring match |
| `status` | none | `Draft`, `Pending Receipt`, `Complete`, or the constant names `DRAFT`, `PENDING_RECEIPT`, `COMPLETE` (case-insensitive). An unknown value returns `400` |
| `fromDate` | none | `yyyy-MM-dd`; `stockReturnDate >= fromDate 00:00` |
| `toDate` | none | `yyyy-MM-dd`; `stockReturnDate < toDate+1 00:00`, so the whole end day is included |
| `fromPharmacyId` | none | Pharmacy ID (e.g. `SUDOC0001`), exact match. Narrows a warehouse's incoming returns to the ones sent by that pharmacy. Ignored for a pharmacy caller, whose list is already only its own returns |

`stockReturnType` and `status` also treat `All`, `All Types` and `All Status` (any case) as no filter, so the screen can send its "All" choice as is. A malformed date fails parameter binding (`400`).

Ordering is unchanged: `warehouseReturnId` descending (newest first). Scope is unchanged too: a pharmacy sees the returns it raised (`fromPharmacyId`, and the caller must be assigned to it); a warehouse sees the returns sent to it (`toWarehouseId`). Deleted returns are excluded. Each row keeps the same shape, including `warehouseReturnDetails` and `toWarehouseName`. The `WAREHOUSE_RETURN/WAREHOUSE_RETURN/VIEW` permission still applies.

**Two-step load**, as for the user list. Lines are a collection, so they can't be fetch-joined into a paged query. `warehouseReturnListSpec` selects only the page's returns. Then `findAllByIdInWithDetails` loads their lines, products, batches and packaging in one query, and the rows are put back in page order. The product/batch search uses an `EXISTS` subquery on the lines, so a return with several matching lines is counted once. Warehouse names for the page are read with one `findAllById` instead of one lookup per row.

The unpaged finders `findByFromPharmacyId` / `findByToWarehouseId` were removed (no other callers). `getById` is unchanged.

### Inter-store transfer list (distributions sent from this store)

`GET /warehouse/distribution/warehouse/source` previously returned every distribution shipped from the caller's location as a bare JSON array of `WarehouseDistributionSummaryResponse`. It now returns `PageResponse<WarehouseDistributionSummaryResponse>` and accepts:

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 |
| `search` | none | Allocation (transfer) number, or the name of the source or destination store, warehouse or pharmacy (fuzzy) |
| `status` | none | Current status: `DISTRIBUTION_CREATED`, `PRODUCTS_DISPATCHED`, `STOCK_RECEIVED`, `STOCK_REJECTED`, or the screen labels `Ready to Dispatch`, `Pending Receipt`, `Completed`, `Rejected`. Case, spaces and punctuation are ignored. `All` / `All Status` / blank = no filter; an unknown value returns `400` |
| `fromDate` | none | `yyyy-MM-dd`; `allocationDate >= fromDate 00:00` |
| `toDate` | none | `yyyy-MM-dd`; `allocationDate < toDate+1 00:00`, so the whole end day is included |

Ordering: `allocationDate` descending (newest first), as before, with `warehouseDistributionId` descending added as a tie-breaker so pages never overlap. Scope is unchanged: distributions whose `sourceType` / `sourceId` is the acting warehouse or pharmacy (`X-Warehouse-Id` / `X-Pharmacy-Id`), still served by the `idx_wd_source` index. Each row keeps the same shape. The `INTER_STORE_TRANSFER/INTER_STORE_TRANSFER/VIEW` permission still applies. The KPI route `/warehouse/source/kpi` is unchanged and still counts the whole location, not the filtered list.

**Status is the latest status row.** A distribution's status is a history table, so `status` matches distributions whose highest-id `WarehouseDistributionStatus` row has that value: the same rule as `findLatestStatuses` and the KPI counts. It is an `EXISTS` subquery with a correlated `MAX(id)`, so filtering and `totalElements` happen in the database.

**Store-name search.** Store names live on `Warehouse` / `PharmacyDetails`, not on the distribution, so the search uses `EXISTS` subqueries keyed on the row's type and id (`storeNameMatches`) instead of joins.

The summary mapping (`toSummaries`) is unchanged: line totals, latest status and store names are still fetched in one bulk query each, now for the page's distributions only. The unpaged finder `findBySourceTypeAndSourceId` was removed (no other callers). `/warehouse/list` was paged later; see "Transfer explorer list" below.

### Stock receipt list (distributions sent to this store)

`GET /warehouse/distribution/warehouse/destination` previously returned every distribution shipped to the caller's location as a bare JSON array. It now returns `PageResponse<WarehouseDistributionSummaryResponse>` and takes exactly the same params as `/warehouse/source` above (`page`, `size`, `search`, `status`, `fromDate`, `toDate`), with the same meanings, ordering and `400` on an unknown `status`.

Scope is unchanged: distributions whose `destinationType` / `destinationId` is the acting warehouse or pharmacy, served by the `idx_wd_destination` index. Each row keeps the same shape. The `WAREHOUSE_RECEIPT/WAREHOUSE_RECEIPT/VIEW` permission still applies. `/warehouse/destination/kpi` is unchanged.

Both lists share one implementation: `distributionPage` builds the page with `distributionListSpec`, which takes the scope as a `Specification` parameter (`locationEndScope("sourceType", "sourceId", …)` or `locationEndScope("destinationType", "destinationId", …)`). The unpaged finder `findByDestinationTypeAndDestinationId` was removed (no other callers).

### Transfer explorer list (distributions this warehouse requested or receives)

`GET /warehouse/distribution/warehouse/list` previously returned every distribution the acting warehouse is involved in as a bare JSON array of `WarehouseDistributionSummaryResponse`, and the Transfer Explorer screen filtered and paged it in the browser. It now returns `PageResponse<WarehouseDistributionSummaryResponse>` and binds its filters to `WarehouseDistributionListFilter` (`@ModelAttribute`):

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 |
| `search` | none | Allocation (transfer) number, or the name of the source or destination store (fuzzy). Same as `/warehouse/source` |
| `status` | none | Current status, constant or screen label, exactly as for `/warehouse/source`. `All` / blank = no filter; unknown = `400` |
| `fromDate` | none | `yyyy-MM-dd`; `allocationDate >= fromDate 00:00` |
| `toDate` | none | `yyyy-MM-dd`; `allocationDate < toDate+1 00:00`, so the whole end day is included |
| `sourceId` | none | Source store ID (warehouse or pharmacy), exact, as listed by `/warehouse/list/filter-options`. `All` / blank = no filter |
| `destinationId` | none | Destination store ID, exact, same rules as `sourceId` |

Scope is unchanged: distributions whose `allocationRequestedBy` is the acting warehouse (OUTGOING), plus distributions whose `destinationType` / `destinationId` is that warehouse (INCOMING). This is the rule the removed `findForWarehouse` query used. It is now `forWarehouseScope`, still served by `idx_wd_requested_by` / `idx_wd_destination`. Each row keeps the same shape, including `direction`. Ordering is `allocationDate` descending, as before, with `warehouseDistributionId` descending added as a tie-breaker so pages never overlap. The `WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/VIEW` permission still applies. `/warehouse/requested-by/kpi` is unchanged and still counts the whole location, not the filtered list.

It runs through the same `distributionPage` / `distributionListSpec` as `/warehouse/source` and `/warehouse/destination`, with `forWarehouseScope` as the scope and the two store IDs as extra exact predicates (the source and destination lists pass `null` for both). The screen used to match stores by display name; the server matches by ID, so two stores with the same name are no longer merged.

### Transfer explorer filter options

`GET /warehouse/distribution/warehouse/list/filter-options` returns the store dropdowns for `/warehouse/list`. The screen used to build them from the full list it had downloaded, which it no longer has once the list is paged.

```json
{
  "sourceStores": [ { "type": "WAREHOUSE", "id": "WH0001", "name": "Central Warehouse" } ],
  "destinationStores": [ { "type": "PHARMACY", "id": "SUDOC0001", "name": "City Pharmacy" } ]
}
```

Two `SELECT DISTINCT type, id` queries over the list's scope (`findSourceStoresForWarehouse` / `findDestinationStoresForWarehouse`). Names come from one warehouse lookup and one pharmacy lookup. Options are sorted by name (ID when the store no longer exists, in which case `name` is `null`), case-insensitively. Same permission as `/warehouse/list`. Returned directly, not wrapped in `message` / `data`.

### Purchase return list (paged)

`GET /purchase-return/page` is a new, server-side paged and filtered version of the purchase return list screen. `GET /purchase-return/allPurchaseReturn` is untouched. The Add, Edit, Edit Draft and View Purchase Return screens still need every return, because they add up what has already been returned on each purchase line (`buildReturnedByPurchase` / `buildReturnedAmountByPurchase` on the client). Paging that endpoint would under-count returned quantities.

The filters are bound to `PurchaseReturnListFilter` (`@ModelAttribute`):

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 |
| `search` | none | Return number, invoice number, supplier name (fuzzy). The same three fields the screen searched |
| `supplierId` | none | Supplier ID of the return's purchase, exact |
| `state` | none | The supplier's state, exact against the trimmed stored value (as `/supplier/filter-options` lists it). `All` / `All States` / blank = no filter |
| `status` | none | `Draft`, `Confirmed`, `Cancelled` (case-insensitive) or the constant names. `Confirmed` also matches rows with no status, which the screen shows as Confirmed. `All` / `All Status` / blank = no filter; unknown = `400` |
| `fromDate` | none | `yyyy-MM-dd`; `purchaseReturnDate >= fromDate 00:00` |
| `toDate` | none | `yyyy-MM-dd`; `purchaseReturnDate < toDate+1 00:00`, so the whole end day is included |

As on the screen, a return with no `purchaseReturnDate` is not removed by the date range.

The response is `PageResponse<PurchaseReturnDto>`. Each row has the same shape as `/allPurchaseReturn`, including `purchaseReturnDetails`, `itemCount` and the outstanding figures from `PurchaseOutstandingCalculator.applyToReturns`, now computed for the page's purchases only. Deleted drafts (`isDraftDeleted = true`) are excluded on the server; the client used to drop them after download. Ordering is `purchaseReturnId` descending (newest first), the same as the unpaged list. Scope and access are the same as `/allPurchaseReturn`: the current warehouse's returns, or the current pharmacy's if the caller is assigned to it. Requires `PURCHASE_RETURN/PURCHASE_RETURN/VIEW`.

**Two-step load.** Purchase and supplier are fetch-joined in the page query (one of each per return, so paging stays in the database) and plain-joined in the count query. Lines are a collection, so `findAllByIdInWithDetails` then loads the page's lines, products and batches in one query. Before, each row loaded its own lines lazily. The rows are mapped in page order.

### Goods Receipt (purchase) list (paged)

`GET /purchase/page` is a new, server-side paged and filtered list of purchases. Two screens use it: the Goods Receipt list and the invoice picker on Add Purchase Return (step 1). `GET /purchase/allPurchase` is untouched, because several screens still need every purchase at once:

- the purchase overview and warehouse manager dashboards, which aggregate over all purchases;
- Create Supplier Payment;
- the stock adjustment limit check.

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 (Goods Receipt sends 10, the return picker 5) |
| `search` | none | Supplier name, invoice number, GRN number, payment type, invoice date as `dd-mm-yyyy`, or the product name / batch number on any line (fuzzy). These are the fields the Goods Receipt screen searched in the browser |
| `supplierId` | none | Supplier of the purchase, exact |
| `paymentType` | none | `Cash` or `Credit`, case-insensitive. Credit means `payment_type` is `CREDIT` in any case. Cash means every other purchase, including one with no payment type, which is how the picker badged them |
| `returnStatus` | none | `Not Returned`, `Partially Returned` or `Fully Returned` (or the constant names), case-insensitive. See **Return status** below |
| `fromDate` / `toDate` | none | `yyyy-MM-dd` on the invoice date, both days included. A purchase with no invoice date is kept, as the picker did |

`All`, `All Payment Types`, `All Return Statuses` or a blank value means no filter. An unknown value is rejected with `IllegalArgumentException`.

The response is `PageResponse<PurchaseDto>`. Each row has the same shape as `/allPurchase`, including `supplierName`, `purchaseDetails` with `availableStock`, and the outstanding figures from `PurchaseOutstandingCalculator.applyToPurchases`. Stock and outstanding figures are now computed for the page's purchases only. Scope and access are the same as `/allPurchase`: the current warehouse's purchases, or the current pharmacy's if the caller is assigned to it. Requires `PURCHASE/PURCHASE/VIEW`.

Each row also carries `returnedLines`, a new `PurchaseDto` field that only this endpoint sets (it is left out of every other response). It lists `{ productId, batchId, returnedQuantity, returnedFreeQuantity }` for each product and batch of the purchase that has something returned, and is an empty list when nothing is. All rows come from one grouped query per page (`PurchaseReturnDetailsRepository.sumReturnedByPurchaseProductAndBatch`). The picker builds its RETURN STATUS column and step 2's "previously returned" and "eligible" figures from it. These are the same numbers it used to work out in the browser by downloading every purchase and every return.

**Return status.** The filter and `returnedLines` follow the rule the picker used in the browser (`deriveReturnStatus` in `utils/purchaseReturnTotals.ts`). They do not use the stored `purchase.return_status`.

- Every return at the caller's location counts, except a deleted draft, whatever its status. That means drafts and cancelled returns count too.
- Only the current revision of each line counts (`is_active` null or true).
- Return lines are matched to purchase lines on product and batch.
- **Not Returned:** nothing is returned on any line.
- **Fully Returned:** something is returned, and every line has its quantity and its free quantity returned in full.
- **Partially Returned:** something is returned, and some line still has quantity or free quantity left.

The stored column is written by `PurchaseReturnServiceImpl.recalculateReturnStatus`, which counts confirmed returns only, so the two can differ for a purchase with a draft or cancelled return. The client counted cancelled returns because it checked an `isCancel` field that `PurchaseReturnDto` has never had. Keeping the screen's behaviour was the requirement, so the server copies that rule. See the known trade-offs.

In SQL this is two `EXISTS` subqueries on the purchase (`PurchaseServiceImpl.returnStatusPredicate`):

- "some line has a positive return line with the same product and batch";
- "some line where the summed returned quantity, or free quantity, is below what was purchased". The sums are correlated subqueries nested inside it.

**Ordering.** `purchaseId` descending (newest first). `/allPurchase` has no `ORDER BY` (it comes back in whatever order the database returns), so the screen's order was not guaranteed before; a fixed order is needed so pages don't overlap.

**Date search.** The invoice date is matched through `to_char(invoice_date, 'DD-MM-YYYY')`, the format the screen displays, reduced to digits like every fuzzy search. So `03-08-2026`, `03/08/2026` and `0308` all find a purchase invoiced on 3 August 2026.

**Two-step load**, as for the purchase return list. Supplier is fetch-joined in the page query and plain-joined in the count query. The product / batch search is an `EXISTS` subquery on the lines, so a purchase with several matching lines is counted once. Then `findAllByIdInWithDetails` loads the page's lines, products and batches in one query.

### Organization product dropdown (paged)

`GET /product/stock-summary/organization` backs the product search dropdown on Goods Receipt → Add Products. It previously returned every product of the organization in one response (`count` = list size). It now returns one page and accepts:

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100. The dropdown sends `10` and asks for the next page as the user scrolls to the bottom |
| `search` | none | Product name, brand name or product ID (fuzzy). The dropdown used to match name or ID in the browser; brand name is new |

The response keeps the same envelope as `/product/stock-summary`: `message`, `count` (now the total across all pages), `data` (this page's rows), `page`, `size` and `totalPages`. Each row keeps the same shape. Scope is unchanged: every product of the caller's organization, with stock taken from the current location (`X-Pharmacy-Id` / `X-Warehouse-Id`). Products with no stock there still appear, with stock `0`. Like the other stock-summary routes it has no method-level `@PreAuthorize`.

**Ordering is unchanged: stock at the current location, highest first.** Stock is not a column on the product, so the service used to load every product and every inventory row of the location, then sort them in Java. The new `orgStockSummarySpec` sorts in the database instead. It orders by a correlated subquery, `COALESCE((SELECT SUM(totalStock) FROM Inventory | WarehouseInventory WHERE product = p AND location = current), 0) DESC`, then product name and product ID as tie-breakers so pages never overlap. The order and the category fetch are set only on the row query, not the count query. The page request is unsorted so Spring Data keeps the spec's order. Stock rows are then loaded for the page's products only (`stockRowsForProducts`), as on `/product/stock-summary`.

`GET /supplier/page` is a new, server-side paged and filtered version of the supplier list screen. `GET /supplier/allSupplier` is untouched: the Goods Receipt and Purchase Return supplier dropdowns and several reports still need every supplier at once.

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 |
| `search` | none | Supplier name, GSTIN, contact person (fuzzy) |
| `status` | none | `Active`, `Inactive` or `Blocked` (case-insensitive). `Active` matches every supplier that is not `INACTIVE` (so `BLOCKED` too), the way the list screen labels them. `All` / blank = no filter; an unknown value returns `400` |
| `state` | none | State, exact match against the trimmed stored value (as listed by `/supplier/filter-options`). `All` / `All States` = no filter |

The response is `PageResponse<SupplierMasterDto>`; each row has the same shape as `/allSupplier`. Ordering is `supplierId` ascending, the order the unpaged list came back in. Scope and access are the same as `/allSupplier`: the current warehouse's suppliers, or the current pharmacy's if the caller is assigned to it. Requires `SUPPLIER_MASTER/SUPPLIER_MASTER/VIEW`.

### Supplier filter options

`GET /supplier/filter-options` returns `{ "states": ["Karnataka", "Kerala"] }`: the distinct states of the location's suppliers, from one `SELECT DISTINCT state` query (`findDistinctStatesByPharmacyId` / `ByWarehouseId`), trimmed, blanks skipped, sorted case-insensitively. Same scope and permission as `/supplier/page`. Returned directly, not wrapped in `message` / `data`.

### Supplier payment list (paged)

`GET /supplier-payments/page` is a new, server-side paged and filtered version of the supplier payment list screen. `GET /supplier-payments/allSupplierPayments` is untouched (the Record Supplier Payment form still uses it).

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 |
| `search` | none | Payment number, invoice number, GRN number, supplier name (fuzzy) |
| `fromDate` | none | `yyyy-MM-dd`; `supplierPaymentDate >= fromDate` |
| `toDate` | none | `yyyy-MM-dd`; `supplierPaymentDate <= toDate` (the column is a date, so the whole day is included) |
| `supplierId` | none | Supplier ID, exact (as listed by `/supplier-payments/filter-options`) |
| `paymentMode` | none | `Cash`, `UPI`, `Cheque`, `Bank Transfer`; compared trimmed and case-insensitive. `All` / blank = no filter |

Ordering: `supplierPaymentId` descending (newest first), the order the screen sorted them in. Scope and access are the same as `/allSupplierPayments`: payments on the current warehouse's or pharmacy's purchases; for a pharmacy the caller must be assigned to it. Requires `SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/VIEW`.

**Why each row carries purchase details.** The payment record has only `supplierId` / `purchaseId`, so the screen used to download every payment and every purchase (`/purchase/allPurchase`) and join them in the browser to show supplier, invoice and GRN, and to work out what had been paid on the purchase before each payment. The rows are now `SupplierPaymentListItemDto`, which extends `SupplierPaymentDto` (same fields as before) with:

| Field | From |
| --- | --- |
| `supplierName` | The payment's supplier |
| `invoiceNo`, `grnNo`, `invoiceDate`, `paymentType`, `creditDays` | The purchase |
| `invoiceAmount` | The purchase's `totalNetAmount`, the same figure the KPIs and screens use |
| `totalPaidBefore` | Sum of earlier payments (lower `supplierPaymentId`) on the same purchase |

Purchase and supplier are fetch-joined in the page query (each payment has one of each, so paging stays in the database) and plain-joined in the count query. `totalPaidBefore` comes from one query for the page's purchase IDs (`findPaymentAmountsByPurchaseIds`), not one per row.

### Supplier payment filter options

`GET /supplier-payments/filter-options` returns the suppliers that have at least one payment at the current location, sorted by name: `{ "suppliers": [ { "supplierId": 7, "supplierName": "ABC Pharma" } ] }`. One `SELECT DISTINCT` over payments joined to suppliers (`findPaidSuppliersByPharmacyId` / `ByWarehouseId`). Same scope and permission as `/supplier-payments/page`.

### User list (paged)

`GET /user/page` is a new, server-side paged and filtered version of the user management list. `GET /user/all` is untouched for screens that still need every user at once.

| Param | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page |
| `size` | `20` | Page size, capped at 100 |
| `search` | none | Full name, email, employee ID (fuzzy) |
| `role` | none | Role name, exact match (as listed by `/user/filter-options`) |
| `location` | none | Pharmacy city, exact match; the user must work at at least one pharmacy in that city |
| `status` | none | `Active` or `Inactive`, exact match on `userStatus`; `Inactive` also matches users whose status is null (the list shows them as Inactive) |
| `sort` | by user ID | `asc` / `desc` sort by full name, case-insensitive; user ID is always the last sort key so pages never overlap |

The response is `PageResponse<UserSummaryDto>` (`content`, `page`, `size`, `totalElements`, `totalPages`); each row has the same shape as `/user/all`, including `pharmacyCities` and `warehouses`. Requires `USER_MANAGEMENT/USER_MANAGEMENT/VIEW`.

Rules carried over from the user list screen, now on the server:

- Only users of the caller's organization are listed.
- Super Admins are hidden unless the caller is a Super Admin. The role name is compared with only its letters, lower-cased (`regexp_replace(lower(roleName), '[^a-z]', '', 'g') = 'superadmin'`), so `SUPER ADMIN`, `Super_Admin` and `superadmin` are all treated as Super Admin.

**Two-step load.** Pharmacies and warehouses are collections, and Hibernate cannot fetch-join a collection into a paged query without paging in memory. So the paged query selects only the users for the page (with the role joined for filtering), then `findAllByUserIdInWithPharmacies` loads those users' pharmacies and warehouses in one more query and the rows are put back in page order. The location filter uses an `EXISTS` subquery instead of a join, so a user at two pharmacies in the same city is counted once.

### User filter options

`GET /user/filter-options` returns the dropdown values for `/user/page`:

```json
{ "roles": ["ADMIN", "PHARMACIST"], "locations": ["Bengaluru", "Mysuru"] }
```

They come from one `SELECT DISTINCT roleName, pharmacyCity` projection (`findRoleCitiesByOrganizationId`) over the organization's users, so no user entities are loaded. The same Super Admin rule applies: a non–Super Admin caller is not offered the Super Admin role or cities that only Super Admins are in. Values are de-duplicated and sorted case-insensitively; blanks are skipped. Requires `USER_MANAGEMENT/USER_MANAGEMENT/VIEW`. Unlike the product filter options, this response is returned directly, not wrapped in `message` / `data`.

## Why the new filter and options DTOs were added

Each filtered list in this follow-up comes with two small new DTOs:

| List | Filter class (request) | Options DTO (response) |
| --- | --- | --- |
| `/product/stock-summary` | `ProductStockSummaryFilter` | `ProductStockFilterOptionsDto` |
| `/user/page` | `UserListFilter` | `UserFilterOptionsDto` |
| `/supplier/page` | `SupplierListFilter` | `SupplierFilterOptionsDto` |
| `/supplier-payments/page` | `SupplierPaymentListFilter` | `SupplierPaymentFilterOptionsDto` |
| `/warehouse/distribution/warehouse/list` | `WarehouseDistributionListFilter` | `WarehouseDistributionFilterOptionsDto` |
| `/purchase-return/page` | `PurchaseReturnListFilter` | none (the screen's supplier and state dropdowns already come from `/supplier/allSupplier`) |

**Filter class.** A list with five or more optional query params would otherwise need that many `@RequestParam` arguments on the controller method, repeated through the service interface and implementation. Binding them into one class with `@ModelAttribute` keeps the signatures short (`page, size, filter`). New filters can be added without touching every layer. Each field can also be documented in one place. Spring fills it from query params of the same name, so the URL format is unchanged: `?role=ADMIN&status=Active`. The product filter also has a method, `needsComputedFilter()`, that decides which execution path to use. Stock adjustment and sales return have only one or three extra params, so they keep plain `@RequestParam`s.

**Options DTO.** Dropdown choices used to be derived on the client from the full list it had downloaded. Once the list is paged, the client only has one page, so it can no longer see every role, city, category or manufacturer. The `filter-options` endpoints return the full set of distinct values for the caller's scope, and the options DTO is the response shape for that. They are Java `record`s because they are read-only response values.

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
- `StockAdjustmentController.getAllStockAdjustments`: accepts `page`, `size`, `search`, `reason`; returns `PageResponse<StockAdjustmentDto>` instead of a list.
- `WarehouseReturnController.getAllWarehouseReturns`: accepts `page`, `size`, `search`, `stockReturnType`, `status`, `fromDate`, `toDate` (ISO dates); returns `PageResponse<WarehouseReturnDto>` instead of a list.
- `WarehouseDistributionController.getBySource` / `getByDestination`: accept `page`, `size`, `search`, `status`, `fromDate`, `toDate` (ISO dates); return `PageResponse<WarehouseDistributionSummaryResponse>` instead of a list.
- `SupplierMasterController.getSupplierPage` / `getSupplierFilterOptions` (new): `GET /supplier/page` (binds `SupplierListFilter` via `@ModelAttribute`) and `GET /supplier/filter-options`.
- `SupplierPaymentController.getPaymentPage` / `getPaymentFilterOptions` (new): `GET /supplier-payments/page` (binds `SupplierPaymentListFilter`) and `GET /supplier-payments/filter-options`.
- `WarehouseDistributionController.getAll`: accepts `page`, `size` and binds `WarehouseDistributionListFilter` via `@ModelAttribute`; returns `PageResponse<WarehouseDistributionSummaryResponse>` instead of a list.
- `WarehouseDistributionController.getListFilterOptions` (new): `GET /warehouse/distribution/warehouse/list/filter-options`.
- `PurchaseController.getPurchasePage` (new): `GET /purchase/page`, accepts `page`, `size` and a `PurchaseListFilter` (`search`, `supplierId`, `paymentType`, `returnStatus`, `fromDate`, `toDate`). `getAllPurchases` is unchanged.
- `ProductController.getProductStockSummariesByOrganization`: accepts `page`, `size`, `search`; the response gains `page`, `size`, `totalPages`, and `count` becomes the total across all pages.
- `PurchaseReturnController.getPurchaseReturnPage` (new): `GET /purchase-return/page`, binds `PurchaseReturnListFilter` via `@ModelAttribute`. `getAllPurchaseReturns` is unchanged.
- `UserDetailsController.getUserPage` (new): `GET /user/page`, binds `UserListFilter` via `@ModelAttribute`.
- `UserDetailsController.getUserFilterOptions` (new): `GET /user/filter-options`.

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
- `StockAdjustmentService.getAllStockAdjustments` / `StockAdjustmentServiceImpl.getAllStockAdjustments`: now take `page, size, search, reason` and return `PageResponse<StockAdjustmentDto>`. The pharmacy access check is kept; new private `stockAdjustmentListSpec(locationColumn, locationId, term, reason)` does scope, search, reason, and fetch-versus-join for count queries.
- `WarehouseReturnService.getAllWarehouseReturns` / `WarehouseReturnServiceImpl.getAllWarehouseReturns`: now take `page, size, search, stockReturnType, status, fromDate, toDate` and return `PageResponse<WarehouseReturnDto>`. The pharmacy access check is kept. New private `warehouseReturnListSpec` (location scope, not deleted, search with `EXISTS` over line product/batch, normalized type equality, status, date range) and `isAllOrBlank` (`All` / `All Types` / `All Status` / blank = no filter). Lines are loaded for the page's IDs in a second query; warehouse names in one batch lookup.
- `WarehouseDistributionService.getBySource` / `getByDestination` and their `WarehouseDistributionServiceImpl` implementations: now take `page, size, search, status, fromDate, toDate` and return `PageResponse<WarehouseDistributionSummaryResponse>`. Both call the new private `distributionPage`, which runs `distributionListSpec` (scope on the given end, search over allocation no. and store names, latest-status `EXISTS`, date range on `allocationDate`). Other new private helpers: `storeNameMatches` (warehouse / pharmacy name `EXISTS` subqueries) and `parseStatusFilter` (constant or screen label; `All` / blank = no filter; unknown = `IllegalArgumentException`, `400`).
- `SupplierMasterService.getSupplierPage` / `getSupplierFilterOptions` and their `SupplierMasterServiceImpl` implementations (new). Private helpers: `supplierListSpec` (location scope, search, status, trimmed state), `parseStatusFilter` (`Active` = not `INACTIVE`), `isAll`, `resolveListLocation` (the same pharmacy-assignment check as `getAllSuppliers`).
- `SupplierPaymentService.getPaymentPage` / `getPaymentFilterOptions` and their `SupplierPaymentServiceImpl` implementations (new). Private helpers: `paymentListSpec` (purchase location scope, search over payment / invoice / GRN number and supplier name, payment-date range, supplier, payment mode; fetch versus join for the count query), `toListItem` (copies the `SupplierPaymentDto` fields and adds the purchase fields and `totalPaidBefore`), `isAll`.
- `WarehouseDistributionService.getAll` / `WarehouseDistributionServiceImpl.getAll`: now take `page, size, WarehouseDistributionListFilter` and return `PageResponse<WarehouseDistributionSummaryResponse>`. They call `distributionPage` with the new private `forWarehouseScope`. `distributionPage` / `distributionListSpec` now take the scope as a `Specification` plus optional exact `sourceId` / `destinationId`; the new private `locationEndScope` gives `getBySource` / `getByDestination` the same scope as before. Other new private helpers: `blankToNull`, `toStoreOptions`. The unused `byAllocationDateDesc` was removed.
- `WarehouseDistributionService.getListFilterOptions` / `WarehouseDistributionServiceImpl.getListFilterOptions` (new): distinct source and destination stores of the list's scope, names resolved in bulk.
- `PurchaseService.getPurchasePage` / `PurchaseServiceImpl.getPurchasePage` (new): same access check as `getAllPurchases`. Paged query via the new private `purchaseListSpec`: location scope, plus search over supplier, invoice / GRN number, payment type, `to_char` invoice date, and line product / batch through `EXISTS`; fetch versus join for the count query. The spec also handles supplier, payment type, return status (`returnStatusPredicate`, with the helpers `returnedSum` and `countableReturnLine`) and the invoice date range; the filter values are parsed by `parsePaymentTypeFilter` / `parseReturnStatusFilter`. A second query loads the page's lines, then `applyAvailableStock`, `applyToPurchases` and the new `applyReturnedLines` run on the page. `getAllPurchases` is unchanged.
- `ProductService.getProductStockSummariesByOrganization` / `ProductServiceImpl.getProductStockSummariesByOrganization`: now take `page, size, search` and return `PageResponse<ProductStockSummaryDto>` instead of the full list. The new private `orgStockSummarySpec` does organization scope, search over name / brand / ID, and the stock-descending order (a correlated `SUM` subquery on `Inventory` or `WarehouseInventory`). Stock rows come from `stockRowsForProducts` for the page only, instead of `stockRowsForLocation` for the whole location.
- `PurchaseReturnService.getPurchaseReturnPage` / `PurchaseReturnServiceImpl.getPurchaseReturnPage` (new): same access check as `getAllPurchaseReturns`, paged query via `purchaseReturnListSpec` (location scope, deleted drafts excluded, search, supplier, supplier state, status with null-as-Confirmed, return-date range with undated rows kept; fetch versus join for the count query), second query for the page's lines, then `applyToReturns` on the page. Private helpers: `parseStatusFilter`, `isAll`. `getAllPurchaseReturns` is unchanged.
- `UserDetailsService.getUserPage` / `UserDetailsServiceImpl.getUserPage` (new): paged query via `userListSpec`, then a second query to load pharmacies and warehouses for the page's user IDs.
- `UserDetailsService.getUserFilterOptions` / `UserDetailsServiceImpl.getUserFilterOptions` (new): distinct roles and pharmacy cities, Super Admin rows skipped for non–Super Admin callers.
- `UserDetailsServiceImpl` private helpers (new): `userListSpec` (org scope, Super Admin exclusion, search, role, `EXISTS` city subquery, status with null-as-Inactive), `userListSort`, `lettersOnly` (SQL `regexp_replace` for role-name comparison), `isSuperAdmin` / `isSuperAdminRoleName`, `trimToEmpty`. `getOrganizationIdOfUser` now delegates to the new `getUserWithOrganization`.

### Repositories and shared helpers

- `BillingRepository`, `CustomerManagementRepository`, `DoctorDetailsRepository`, `SalesReturnRepository`, and `ProductDetailsRepository` now extend Spring Data JPA `JpaSpecificationExecutor` to support criteria-based paginated queries. The old unpaged finder methods used by these list routes were removed.
- `BillingRepository` dashboard aggregate queries: return daily payable totals, payment-status counts, customer-type counts, and the count of `PARTIAL` / `UNPAID` bills without loading full bill entities.
- `InventoryRepository.findStockForProducts` and `WarehouseInventoryRepository.findStockForProducts`: retrieve batch-bearing stock rows for selected product IDs at one pharmacy or warehouse.
- `SalesReturnDetailsRepository.sumReturnedQuantityByBillingIds`: replaces the pharmacy-wide aggregate with an aggregate restricted to the current bill IDs.
- `SalesReturnRepository.findAllByBilling_BillingIdInOrderBySalesReturnIdAsc`: supports the current bill page's return-document enrichment; the old pharmacy-wide list finder was removed.
- `PageResponse` and `FuzzySearch`: new shared DTO/helper classes described above. `FuzzySearch.equalsNormalized` (new) compares a column with a value after the same letters-and-digits reduction, used for the free-text `stockReturnType`.
- `WarehouseReturnRepository`: now extends `JpaSpecificationExecutor`; the unpaged `findByFromPharmacyId` / `findByToWarehouseId` were replaced by `findAllByIdInWithDetails(ids)`, which fetch-joins lines, products, batches and packaging for one page's IDs.
- `WarehouseDistributionRepository`: now extends `JpaSpecificationExecutor`; the unpaged `findBySourceTypeAndSourceId`, `findByDestinationTypeAndDestinationId` and `findForWarehouse` were removed (no other callers). New `findSourceStoresForWarehouse` / `findDestinationStoresForWarehouse` (`[type, id]` rows for the filter options).
- `PurchaseRepository`: now extends `JpaSpecificationExecutor`; new `findAllByIdInWithDetails(ids)`, which fetch-joins lines, products and batches for one page's IDs. `findByPharmacyId` / `findByWarehouseId` are unchanged (still used by `/allPurchase`).
- `PurchaseReturnDetailsRepository`: new `sumReturnedByPurchaseProductAndBatch(purchaseIds, warehouse, locationId)`, which returns the summed returned and free quantities per purchase, product and batch for `returnedLines`. `findCountableLines` (confirmed only, for the stored status) is unchanged.
- `ProductDetailsRepository`: no change; `/stock-summary/organization` now uses its existing `JpaSpecificationExecutor` instead of `findByOrganization_OrganizationId`. That finder is still used by `getAllProducts`.
- `PurchaseReturnRepository`: now extends `JpaSpecificationExecutor`; new `findAllByIdInWithDetails(ids)`, which fetch-joins lines, products and batches for one page's IDs. `findByPharmacyId` / `findByWarehouseId` are unchanged (still used by `/allPurchaseReturn`).
- `StockAdjustmentRepository`: now extends `JpaSpecificationExecutor`; the unpaged `findByPharmacyId` / `findByWarehouseId` fetch queries were removed (no other callers).
- `SupplierMasterRepository`: now extends `JpaSpecificationExecutor`; new `findDistinctStatesByPharmacyId` / `findDistinctStatesByWarehouseId`. Existing finders are unchanged (still used by `/allSupplier` and the duplicate check).
- `SupplierPaymentRepository`: now extends `JpaSpecificationExecutor`; new `findPaymentAmountsByPurchaseIds` (`[purchaseId, supplierPaymentId, paymentAmount]` for one page's purchases) and `findPaidSuppliersByPharmacyId` / `findPaidSuppliersByWarehouseId` (`[supplierId, supplierName]`). Existing finders are unchanged.
- `UserDetailsRepository`: now extends `JpaSpecificationExecutor`; new `findAllByUserIdInWithPharmacies` (fetch-joins pharmacies and warehouses for a list of IDs) and `findRoleCitiesByOrganizationId` (distinct role / city projection `UserRoleCityRow`).

### New DTOs

- `dto/product/ProductStockSummaryFilter`: Lombok `@Data` query-param holder for `/product/stock-summary`; `needsComputedFilter()` decides between the database-paged and in-memory paths.
- `dto/product/ProductStockFilterOptionsDto`: record of `categories` (`CategoryOption(productCategoryId, productCategoryName)`) and `manufacturers` (strings).
- `dto/UserListFilter`: Lombok `@Data` query-param holder for `/user/page` (`search`, `role`, `location`, `status`, `sort`).
- `dto/UserFilterOptionsDto`: record of `roles` and `locations` (strings) for `/user/filter-options`.
- `dto/supplier/SupplierListFilter`: Lombok `@Data` query-param holder for `/supplier/page` (`search`, `status`, `state`).
- `dto/supplier/SupplierFilterOptionsDto`: record of `states` for `/supplier/filter-options`.
- `dto/supplier/SupplierPaymentListFilter`: Lombok `@Data` query-param holder for `/supplier-payments/page` (`search`, `fromDate`, `toDate` with `@DateTimeFormat(iso = DATE)`, `supplierId`, `paymentMode`).
- `dto/supplier/SupplierPaymentFilterOptionsDto`: record of `suppliers` (`SupplierOption(supplierId, supplierName)`).
- `dto/warehouse/WarehouseDistributionListFilter`: Lombok `@Data` query-param holder for `/warehouse/distribution/warehouse/list` (`search`, `status`, `fromDate`, `toDate` with `@DateTimeFormat(iso = DATE)`, `sourceId`, `destinationId`).
- `dto/warehouse/WarehouseDistributionFilterOptionsDto`: record of `sourceStores` and `destinationStores` (`StoreOption(type, id, name)`).
- `dto/purchase/PurchaseReturnListFilter`: Lombok `@Data` query-param holder for `/purchase-return/page` (`search`, `supplierId`, `state`, `status`, `fromDate`, `toDate`).
- `dto/supplier/SupplierPaymentListItemDto`: one `/supplier-payments/page` row; extends `SupplierPaymentDto` with the purchase fields and `totalPaidBefore` described above.

See "Why the new filter and options DTOs were added" above for the reasoning.

## Known trade-offs

- The stock-summary computed-filter path loads every product and stock row for the location per request, so its cost grows with catalogue size rather than page size. If it becomes slow, candidates for moving into SQL are `stockLevel`/`LOW_STOCK` (aggregate stock per product) and `hasExpired`/`hasNearExpiry`/`expiryWithinDays` (batch expiry dates).
- `SLOW_MOVING` adds the inventory sales report query, one call per 100 report rows, and matches sales to products by name, so two products with the same name share their sales count.
- `getProductStockFilterOptions` loads all of the location's products to collect distinct values; a `SELECT DISTINCT` query would be cheaper if the catalogue grows large.
- User and stock-adjustment search runs `regexp_replace` on each searched column, so it can't use a plain B-tree index. That is fine at current sizes; an expression or trigram index would be needed for large tables, the same as the other fuzzy-searched lists.
- `stockReturnType` is stored as free text, not an enum. The filter ignores case, spacing and dashes, but a type saved with a different spelling (for example `Damage – Inter Store`) won't match. The type comparison and the return-number / product / batch search also run `regexp_replace` per row, so they can't use a plain index.
- The inter-store transfer and stock receipt searches match store names through two `EXISTS` subqueries per end (warehouse and pharmacy), each running `regexp_replace` on the name. Cheap while the store tables are small; the allocation-number match has the same no-plain-index limitation as the other fuzzy searches.
- The supplier payment search reaches the purchase and supplier tables through joins, and runs `regexp_replace` on four columns per row; like the other fuzzy searches it can't use a plain index.
- Supplier `status=Active` includes `BLOCKED` suppliers, because the list screen shows anything not `INACTIVE` as Active. Send `Blocked` to see only blocked suppliers.
- The purchase return search runs `regexp_replace` on return number, invoice number and supplier name per row, so, like the other fuzzy searches, it can't use a plain index. The `state` filter is an exact match on the trimmed value, case-sensitive.
- `/purchase-return/allPurchaseReturn` still returns every return with its lines, because the add / edit / view return screens total returned quantities on the client. Moving that total to the server (a "returned so far per purchase line" endpoint) would let those screens stop downloading the whole list.
- `/stock-summary/organization` orders every page by a correlated `SUM` subquery over the location's inventory rows, evaluated per product of the organization. This replaces loading every product and every stock row into Java, but the database still computes a stock total for each catalog product on each request (the sort can't stop early). An index on the inventory table's `(pharmacy_id, product_id)` / `(warehouse_id, product_id)` keeps that cheap. Search adds `regexp_replace` on three columns, so, like the other fuzzy searches, it can't use a plain index.
- `/purchase/page` search matches the invoice date through `to_char` and lines through an `EXISTS` with two joins. Both run per row and can't use a plain index.
- `/purchase/allPurchase` still returns every purchase with its lines. The dashboards aggregate over it on the client; moving those totals to the server would let them stop downloading the whole list.
- The `/purchase/page` return status follows the picker's rule: every return that is not a deleted draft counts, cancelled ones included. The stored `purchase.return_status` counts confirmed returns only. Counting cancelled returns is very likely a client bug (it checked a field the API never sends), and it means a cancelled return still uses up returnable quantity. It is kept here because the screen's behaviour was not to change. To fix it, add `pr.status <> CANCELLED` to `countableReturnLine` and to `sumReturnedByPurchaseProductAndBatch`.
- The return status filter evaluates nested correlated subqueries per purchase. That is fine at one location's purchase volume, but it does not use an index on status. If it gets slow, the alternative is a stored status written by the same rule.
- `role`, `location`, `status` (user list) and `reason` (stock adjustment) are exact, case-sensitive matches. Clients should send the values exactly as `/user/filter-options` or the stored data spell them (for example `Active`, not `active`).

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
- **Breaking:** `GET /stock-adjustment/allStockAdjustment` now returns a page envelope instead of a bare array, and only the first 20 rows by default. Clients must read `content` and page with `page` / `size`.
- **Breaking:** `GET /warehouse-return/getAll` now returns a page envelope instead of a bare array, and only the first 20 rows by default. Clients must read `content` and page with `page` / `size`.
- **Breaking:** `GET /warehouse/distribution/warehouse/source` and `GET /warehouse/distribution/warehouse/destination` now return a page envelope instead of a bare array, and only the first 20 rows by default. Clients must read `content` and page with `page` / `size`.
- `GET /supplier/allSupplier` and `GET /supplier-payments/allSupplierPayments` are unchanged; the supplier and supplier payment list screens now use `/supplier/page` and `/supplier-payments/page` with their `filter-options`.
- `GET /user/all` is unchanged; move the user management screen to `/user/page` + `/user/filter-options` to get server-side paging.
- **Breaking:** `GET /warehouse/distribution/warehouse/list` now returns a page envelope instead of a bare array, and only the first 20 rows by default. The Transfer Explorer must read `content`, page with `page` / `size`, send its filters as query params, and take the store dropdowns from `/warehouse/list/filter-options` (filtering by store `id`, not name).
- `GET /purchase-return/allPurchaseReturn` is unchanged. Move only the purchase return list screen to `/purchase-return/page`; keep the add / edit / view return screens on `/allPurchaseReturn`.
- `GET /purchase/allPurchase` is unchanged. The Goods Receipt list screen and the Add Purchase Return invoice picker move to `/purchase/page`. The picker sends its filters to the server and reads `returnedLines` instead of downloading every return. The Edit, Edit Draft and View Purchase Return screens still use `/purchase-return/allPurchaseReturn`.
- `/purchase/page` search is wider than the picker's old browser search (invoice number, GRN number, supplier). It also matches payment type, invoice date and line product or batch, and it ignores punctuation.
- **Breaking:** `GET /product/stock-summary/organization` now returns only the first 20 products by default (`data` is one page; `count` is the total across all pages). Clients must page with `page` / `size` and send `search` to the server; the Goods Receipt product dropdown loads `size=10` and requests the next page on scroll.
  