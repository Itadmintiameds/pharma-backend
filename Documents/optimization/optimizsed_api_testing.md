# Postman request guide: search and paginated endpoints

These examples cover the paginated list endpoints (including the sales-return and product stock-summary filters), the stock-summary filter options, the pharmacy-scoped billing dashboard summary, the paged stock adjustment list, the paged user list with its filter options, the paged warehouse return list, the paged inter-store transfer and stock receipt lists, the paged supplier and supplier payment lists with their filter options, the paged transfer explorer list with its filter options, the paged purchase return list, the paged Goods Receipt (purchase) list, and the paged organization product dropdown. They describe requests and representative response shapes for manual Postman checks; they are not test results from a live server.

## Postman environment

Create these environment variables:

| Variable | Example / value |
| --- | --- |
| `baseUrl` | `http://localhost:8080` (replace with the host/port for the environment being tested) |
| `accessToken` | A valid JWT obtained from the application's login/auth flow |
| `pharmacyId` | Pharmacy ID that the authenticated user is authorized to access |
| `warehouseId` | Optional warehouse ID, authorized for the authenticated user; used when testing product stock summary at a warehouse |

There is no deploy-independent base URL or usable credential in the source. Use the environment's actual host and a token for a user with access to the target pharmacy/location. Do not commit real tokens or API keys into this document or a shared collection.

## Common request setup

- Method: `GET`
- Authorization tab: **Bearer Token**, value `{{accessToken}}`.
- Headers:

  | Key | Value | When |
  | --- | --- | --- |
  | `Accept` | `application/json` | All requests |
  | `X-Pharmacy-Id` | `{{pharmacyId}}` | Pharmacy context for these endpoints; needed for normal pharmacy requests |
  | `X-Warehouse-Id` | `{{warehouseId}}` | Product stock summary only when intentionally testing a warehouse location; send this instead of `X-Pharmacy-Id` |

No request body or `Content-Type` header is needed for these GET requests. The API is authenticated with JWT (`Authorization: Bearer ...`). `X-API-KEY` is for configured internal-service API-key routes; none of these five endpoints is an API-key-only route. The product stock summary has no method-level `@PreAuthorize` annotation in this controller, while the billing and sales-return list routes have the specific permissions listed below. Customer and doctor list methods rely on authentication and do not declare a method-level permission annotation.

`page` is zero-based. The default is `0`, and `size` defaults to `20` and is capped at `100`. `search` is optional. It matches a substring after lowercasing and removing spaces/punctuation from both the search term and candidate values. Omit it or send an empty value to list without a text filter.

## 1. Billing list

- Method: `GET`
- URL: `{{baseUrl}}/billing/allBilling`
- Permission: authenticated user needs `SALES/SALES/VIEW`.
- Query params:

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `9845 12` | Optional search across bill number, OP/IP number, customer name/phone/patient number, and doctor name |

- Postman URL example: `{{baseUrl}}/billing/allBilling?page=0&size=20&search=9845%2012`
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response (illustrative field values; records depend on database):

```json
{
  "content": [
    {
      "billingId": 581,
      "billNo": "BILL-2026-00581",
      "pharmacyId": "{{pharmacyId}}",
      "customerName": "Sam Visitor",
      "customerPhoneNo": "9845123456",
      "patientNumber": "P-103",
      "doctorName": "Dr. Rao",
      "totalNetAmount": 125.50,
      "billingDetails": [],
      "billingPayments": [],
      "salesReturns": [],
      "receivedAmount": 125.50,
      "returnedAmount": 0,
      "outstandingAmount": 0
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## 2. Exact bill lookup by bill number

Use this endpoint when the client already has an exact bill number and needs that bill, without relying on which page of `/billing/allBilling` contains it.

- Method: `GET`
- URL: `{{baseUrl}}/billing/byBillNo`
- Permission: authenticated user needs `SALES/SALES/VIEW`.
- Query params:

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `billNo` | `BILL-2026-00581` | Exact bill number to look up |

- Postman URL example: `{{baseUrl}}/billing/byBillNo?billNo=BILL-2026-00581`
- Headers: common JWT and `X-Pharmacy-Id` headers above. The bill is only returned if it belongs to the selected pharmacy.
- Example `200 OK` response (illustrative field values; records depend on database):

```json
{
  "billingId": 581,
  "billNo": "BILL-2026-00581",
  "pharmacyId": "{{pharmacyId}}",
  "customerName": "Sam Visitor",
  "customerPhoneNo": "9845123456",
  "patientNumber": "P-103",
  "doctorName": "Dr. Rao",
  "totalNetAmount": 125.50,
  "billingDetails": [],
  "billingPayments": [],
  "salesReturns": [],
  "receivedAmount": 125.50,
  "returnedAmount": 0,
  "outstandingAmount": 0
}
```

An empty or missing `billNo` is invalid. If the bill number does not exist in the selected pharmacy, expect `404 Not Found`.

## 3. Customer list

- Method: `GET`
- URL: `{{baseUrl}}/customer/allCustomer`
- Query params: `page=0`, `size=20`, optional `search` across customer name, phone, and patient number.
- Postman URL example: `{{baseUrl}}/customer/allCustomer?page=0&size=20&search=9845%2012`
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "customerId": 42,
      "pharmacyId": "{{pharmacyId}}",
      "customerName": "Sam Visitor",
      "customerPhoneNo": "9845123456",
      "customerAddress": "Example Road",
      "patientNumber": "P-103"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## 4. Doctor list

- Method: `GET`
- URL: `{{baseUrl}}/doctor/allDoctor`
- Query params: `page=0`, `size=20`, optional `search` across doctor name.
- Postman URL example: `{{baseUrl}}/doctor/allDoctor?page=0&size=20&search=rao`
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "doctorId": 7,
      "pharmacyId": "{{pharmacyId}}",
      "doctorName": "Dr. Rao"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## 5. Sales return list

- Method: `GET`
- URL: `{{baseUrl}}/sales-return/allSalesReturn`
- Permission: authenticated user needs `SALES_RETURN/SALES_RETURN/VIEW`.
- Query params:

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `bill-00581` | Optional search across return number, bill number, customer name, and customer phone |
  | `fromDate` | `2026-12-01` | Optional, `yyyy-MM-dd`; returns dated on or after this day |
  | `toDate` | `2026-12-11` | Optional, `yyyy-MM-dd`; returns dated on or before this day (whole day included) |
  | `customerType` | `WALK_IN` | Optional; the bill's customer type: `WALK_IN`, `REGISTERED`, `OP_PATIENT`, `IP_PATIENT`, `DAYCARE`, `CORPORATE`, `BUSINESS`, `INSURANCE` |

- Postman URL examples:
  - `{{baseUrl}}/sales-return/allSalesReturn?page=0&size=20&search=bill-00581`
  - `{{baseUrl}}/sales-return/allSalesReturn?page=0&size=20&fromDate=2026-12-01&toDate=2026-12-11&customerType=WALK_IN`
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "salesReturnId": 18,
      "billingId": 581,
      "billNo": "BILL-2026-00581",
      "customerName": "Sam Visitor",
      "customerPhoneNo": "9845123456",
      "pharmacyId": "{{pharmacyId}}",
      "salesReturnNo": "SR-2026-00018",
      "salesReturnStatus": "COMPLETED",
      "itemCount": 1,
      "salesReturnDetails": []
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

All filters combine with AND. A malformed date or unknown `customerType` should return `400 Bad Request`; `fromDate` later than `toDate` returns an empty page.

## 6. Product stock summary

- Method: `GET`
- URL: `{{baseUrl}}/product/stock-summary`
- Query params (all optional except paging defaults):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `para` | Product name or brand name |
  | `categoryId` | `3` | Category master ID (IDs from the filter-options request below) |
  | `status` | `NEAR_EXPIRY` | `ACTIVE`, `NEAR_EXPIRY`, `EXPIRED`, `OUT_OF_STOCK` (matches `overallStatus`), `LOW_STOCK` (1–10 units), or `SLOW_MOVING` (in stock, at most 5 net units sold in the last 30 days) |
  | `manufacturer` | `Example Pharma` | Exact manufacturer name from the filter-options request |
  | `stockLevel` | `low` | `low` (1–10 units) or `out` (no stock) |
  | `expiryWithinDays` | `60` | Nearest in-stock expiry within N days from today (already expired included) |
  | `hasExpired` | `true` | Only products with at least one in-stock expired batch |
  | `hasNearExpiry` | `true` | Only products with at least one in-stock near-expiry batch |

- Postman URL examples:
  - `{{baseUrl}}/product/stock-summary?page=0&size=20&search=para`
  - `{{baseUrl}}/product/stock-summary?page=0&size=20&categoryId=3&status=LOW_STOCK`
  - `{{baseUrl}}/product/stock-summary?page=0&size=20&manufacturer=Example%20Pharma&expiryWithinDays=60`
  - `{{baseUrl}}/product/stock-summary?page=0&size=20&status=SLOW_MOVING`
- Headers: common JWT plus `X-Pharmacy-Id` for a pharmacy, or `X-Warehouse-Id` instead for a warehouse. The authenticated user must be permitted to use that location.
- Example `200 OK` response:

```json
{
  "message": "Product stock summaries retrieved successfully",
  "count": 1,
  "data": [
    {
      "productId": "PROD-001",
      "productName": "Paracetamol 500 mg",
      "brandName": "Example Brand",
      "productCategoryId": 3,
      "productCategoryName": "Tablet",
      "manufacturerName": "Example Pharma",
      "totalStock": 240,
      "activeBatches": 2,
      "nearExpiryBatches": 0,
      "expiredBatches": 0,
      "overallStatus": "ACTIVE",
      "nearestExpiryDate": "2027-06-30"
    }
  ],
  "page": 0,
  "size": 20,
  "totalPages": 1
}
```

For this route, `count` is the total matching record count across all pages, after every filter; `data` contains only the current page. The JSON property order is not guaranteed. Response values above are examples, not seeded database data.

`search` and `categoryId` are applied in the database. Any of `status`, `manufacturer`, `stockLevel`, `expiryWithinDays`, `hasExpired=true`, or `hasNearExpiry=true` switches to in-memory filtering over all of the location's products, so expect these requests to be slower on large catalogues. `SLOW_MOVING` additionally reads the inventory sales report and is the slowest option.

## 6a. Product stock summary filter options

Returns the values to populate the category and manufacturer dropdowns for request 6.

- Method: `GET`
- URL: `{{baseUrl}}/product/stock-summary/filter-options`
- Query params: none.
- Headers: same as request 6 (`X-Pharmacy-Id`, or `X-Warehouse-Id` for a warehouse). No method-level `@PreAuthorize`.
- Example `200 OK` response:

```json
{
  "message": "Stock summary filter options retrieved successfully",
  "data": {
    "categories": [
      { "productCategoryId": 3, "productCategoryName": "Tablet" },
      { "productCategoryId": 5, "productCategoryName": "Syrup" }
    ],
    "manufacturers": [ "Example Pharma", "Sample Labs" ]
  }
}
```

Only categories and manufacturers of products assorted to the selected location are listed, each once, sorted by name.

## 7. Billing dashboard summary

This endpoint returns server-side aggregates for the dashboard cards and charts, so dashboard calculations do not depend on the current page of `/billing/allBilling`.

- Method: `GET`
- URL: `{{baseUrl}}/billing/dashboardSummary`
- Authentication: a valid JWT/session is still required. This endpoint has no method-level `@PreAuthorize` permission check.
- Query params: none. `salesByDay` always covers the rolling 30 calendar days ending today.
- Headers: common JWT and `X-Pharmacy-Id` headers above.
- Example `200 OK` response (illustrative excerpt; the actual `salesByDay` array contains 30 entries, including zero-sales dates):

```json
{
  "today": {
    "billCount": 12,
    "revenue": 18450.50,
    "pendingPayments": 8
  },
  "salesOverview": {
    "salesByDay": [
      {
        "date": "2026-12-10",
        "sales": 18450.50,
        "billCount": 12
      }
    ],
    "paymentStatus": [
      { "status": "PAID", "label": "Paid", "count": 70 },
      { "status": "PARTIAL", "label": "Partial", "count": 7 },
      { "status": "UNPAID", "label": "Unpaid", "count": 5 }
    ],
    "patientVisits": [
      { "customerType": "WALK_IN", "label": "Walk-in", "count": 42 },
      { "customerType": "REGISTERED", "label": "Registered", "count": 40 }
    ]
  }
}
```

`today.billCount` and `today.revenue` include bills created today. `today.pendingPayments` is a count of all bills still marked `PARTIAL` or `UNPAID`, regardless of age. Revenue uses `totalNetAmountAfterRoundOff` when present, otherwise `totalNetAmount`. `paymentStatus` and `patientVisits` cover all bills for the selected pharmacy; bills without a customer type are omitted from `patientVisits`.

## 8. Stock adjustment list

- Method: `GET`
- URL: `{{baseUrl}}/stock-adjustment/allStockAdjustment`
- Permission: authenticated user needs `STOCK_ADJUSTMENT/STOCK_ADJUSTMENT/VIEW`.
- Query params:

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `para` | Optional search across adjustment number, product name, and batch number |
  | `reason` | `Damaged` | Optional; exact, case-sensitive `stockAdjustmentReason` |

- Postman URL examples:
  - `{{baseUrl}}/stock-adjustment/allStockAdjustment?page=0&size=20`
  - `{{baseUrl}}/stock-adjustment/allStockAdjustment?page=0&size=20&search=SA-2026&reason=Damaged`
- Headers: common JWT plus `X-Pharmacy-Id`, or `X-Warehouse-Id` for a warehouse. For a pharmacy, the user must be assigned to it.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "stockAdjustmentId": 31,
      "pharmacyId": "{{pharmacyId}}",
      "warehouseId": null,
      "productId": "PROD-001",
      "productName": "Paracetamol 500 mg",
      "batchId": "BATCH-77",
      "batchNumber": "PCM2611",
      "stockAdjustmentNo": "SA-2026-00031",
      "stockAdjustmentDate": "2026-12-14T16:20:00",
      "actualStockQty": 120,
      "adjustmentQty": 5,
      "adjustmentType": "DECREASE",
      "adjustmentValue": 60,
      "stockAdjustmentReason": "Damaged",
      "stockAdjustmentRemarks": "Strip torn",
      "createdBy": "12",
      "createdAt": "2026-12-14T16:20:00",
      "modifiedBy": null,
      "modifiedAt": null
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

This used to return a bare JSON array of every adjustment. It is now a page envelope, newest first.

## 9. User list (paged)

- Method: `GET`
- URL: `{{baseUrl}}/user/page`
- Permission: authenticated user needs `USER_MANAGEMENT/USER_MANAGEMENT/VIEW`.
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `ravi` | Full name, email, or employee ID |
  | `role` | `PHARMACIST` | Exact role name from `/user/filter-options` |
  | `location` | `Bengaluru` | Exact pharmacy city from `/user/filter-options` |
  | `status` | `Active` | `Active` or `Inactive` (exact case); `Inactive` also returns users with no status |
  | `sort` | `asc` | `asc` / `desc` by full name; omitted = by user ID |

- Postman URL examples:
  - `{{baseUrl}}/user/page?page=0&size=20`
  - `{{baseUrl}}/user/page?page=0&size=20&role=PHARMACIST&location=Bengaluru&status=Active&sort=asc`
  - `{{baseUrl}}/user/page?search=ravi`
- Headers: `Authorization: Bearer {{accessToken}}`, `Accept: application/json`. Scope comes from the caller's organization, so no pharmacy header is needed.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "userId": "USR-0042",
      "fullName": "Ravi Kumar",
      "userEmail": "ravi@example.com",
      "employeeId": "EMP-104",
      "roleId": 3,
      "roleName": "PHARMACIST",
      "pharmacyCities": ["Bengaluru"],
      "userStatus": "Active",
      "warehouses": []
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Super Admin users appear only when the caller is a Super Admin. `GET /user/all` still returns the full unpaged list.

## 10. User filter options

- Method: `GET`
- URL: `{{baseUrl}}/user/filter-options`
- Permission: `USER_MANAGEMENT/USER_MANAGEMENT/VIEW`.
- Query params: none. Headers: same as request 9.
- Example `200 OK` response (returned directly, not wrapped in `message` / `data`):

```json
{
  "roles": ["ADMIN", "PHARMACIST"],
  "locations": ["Bengaluru", "Mysuru"]
}
```

Use these exact strings for `role` and `location` in request 9.

## 11. Warehouse (stock) return list

- Method: `GET`
- URL: `{{baseUrl}}/warehouse-return/getAll`
- Permission: authenticated user needs `WAREHOUSE_RETURN/WAREHOUSE_RETURN/VIEW`.
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `SR-2026` | Stock return number, or a product name / batch number on any line |
  | `stockReturnType` | `Pharmacy Inventory` | `Damaged – Inter-Store Transfer` or `Pharmacy Inventory`; case, spaces and dash type ignored. `All` = no filter |
  | `status` | `Pending Receipt` | `Draft`, `Pending Receipt`, `Complete` (or `DRAFT`, `PENDING_RECEIPT`, `COMPLETE`). `All` = no filter |
  | `fromDate` | `2026-12-01` | Returns dated on or after this day |
  | `toDate` | `2026-12-15` | Returns dated on or before this day (whole day included) |
  | `fromPharmacyId` | `{{pharmacyId}}` | Warehouse callers only: returns sent by this pharmacy. Ignored with `X-Pharmacy-Id` |

- Postman URL examples:
  - `{{baseUrl}}/warehouse-return/getAll?page=0&size=20`
  - `{{baseUrl}}/warehouse-return/getAll?fromPharmacyId={{pharmacyId}}&status=Pending%20Receipt` (with `X-Warehouse-Id`)
  - `{{baseUrl}}/warehouse-return/getAll?stockReturnType=Damaged%20-%20Inter-Store%20Transfer&status=PENDING_RECEIPT`
  - `{{baseUrl}}/warehouse-return/getAll?stockReturnType=Pharmacy%20Inventory&status=Complete&fromDate=2026-12-01&toDate=2026-12-15`
  - `{{baseUrl}}/warehouse-return/getAll?search=para&stockReturnType=All&status=All`
- Headers: common JWT plus `X-Pharmacy-Id` (returns this pharmacy raised; the user must be assigned to it), or `X-Warehouse-Id` (returns sent to this warehouse).
- Example `200 OK` response:

```json
{
  "content": [
    {
      "warehouseReturnId": 12,
      "fromPharmacyId": "{{pharmacyId}}",
      "toWarehouseId": "WH-001",
      "toWarehouseName": "Central Warehouse",
      "stockReturnNo": "SR-2026-00012",
      "stockReturnDate": "2026-12-14T11:05:00",
      "stockReturnType": "Pharmacy Inventory",
      "stockReturnStatus": "Pending Receipt",
      "totalReturnProducts": 2,
      "totalReturnQuantity": 40,
      "totalReceivedQuantity": null,
      "totalNotReceivedQuantity": null,
      "warehouseReturnDetails": [ { "...": "same line shape as before" } ]
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

This used to return a bare JSON array of every return. It is now a page envelope, newest first; each row's shape is unchanged.

## 12. Inter-store transfer list (distributions sent from this store)

- Method: `GET`
- URL: `{{baseUrl}}/warehouse/distribution/warehouse/source`
- Permission: authenticated user needs `INTER_STORE_TRANSFER/INTER_STORE_TRANSFER/VIEW`.
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `ALC-2026` | Allocation (transfer) number, or the source / destination store name |
  | `status` | `Pending Receipt` | Current status: `Ready to Dispatch`, `Pending Receipt`, `Completed`, `Rejected` (or `DISTRIBUTION_CREATED`, `PRODUCTS_DISPATCHED`, `STOCK_RECEIVED`, `STOCK_REJECTED`). `All` = no filter |
  | `fromDate` | `2026-12-01` | Allocated on or after this day |
  | `toDate` | `2026-12-15` | Allocated on or before this day (whole day included) |

- Postman URL examples:
  - `{{baseUrl}}/warehouse/distribution/warehouse/source?page=0&size=20`
  - `{{baseUrl}}/warehouse/distribution/warehouse/source?status=DISTRIBUTION_CREATED`
  - `{{baseUrl}}/warehouse/distribution/warehouse/source?status=Completed&fromDate=2026-12-01&toDate=2026-12-15`
  - `{{baseUrl}}/warehouse/distribution/warehouse/source?search=ALC-2026-0001&status=All`
- Headers: common JWT plus `X-Warehouse-Id` (distributions shipped from this warehouse) or `X-Pharmacy-Id` (transfers shipped from this pharmacy).
- Example `200 OK` response:

```json
{
  "content": [
    {
      "warehouseDistributionId": 41,
      "allocationNo": "ALC-2026-00041",
      "direction": "OUTGOING",
      "fromType": "WAREHOUSE",
      "fromId": "{{warehouseId}}",
      "fromStore": "Central Warehouse",
      "toType": "PHARMACY",
      "toId": "{{pharmacyId}}",
      "toStore": "City Pharmacy",
      "productsCount": 3,
      "totalIssueQuantity": 120,
      "totalDispatchedQuantity": 0,
      "totalReceivedQuantity": 0,
      "currentStatus": "DISTRIBUTION_CREATED",
      "allocationDate": "2026-12-16T10:20:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

This used to return a bare JSON array of every distribution sent from the location. It is now a page envelope, newest first; each row's shape is unchanged. `/warehouse/distribution/warehouse/source/kpi` is unchanged and still counts the whole location.

## 13. Stock receipt list (distributions sent to this store)

- Method: `GET`
- URL: `{{baseUrl}}/warehouse/distribution/warehouse/destination`
- Permission: authenticated user needs `WAREHOUSE_RECEIPT/WAREHOUSE_RECEIPT/VIEW`.
- Query params: the same as request 12 (`page`, `size`, `search`, `status`, `fromDate`, `toDate`), all optional and with the same meanings. Here `search` usually targets the sending store's name.
- Postman URL examples:
  - `{{baseUrl}}/warehouse/distribution/warehouse/destination?page=0&size=20`
  - `{{baseUrl}}/warehouse/distribution/warehouse/destination?status=Pending%20Receipt`
  - `{{baseUrl}}/warehouse/distribution/warehouse/destination?search=central&status=Completed&fromDate=2026-12-01&toDate=2026-12-15`
- Headers: common JWT plus `X-Pharmacy-Id` (distributions shipped to this pharmacy) or `X-Warehouse-Id` (shipped to this warehouse).
- Response: the same page envelope and row shape as request 12, with `toType` / `toId` being the caller's location.

This used to return a bare JSON array of every distribution sent to the location. It is now a page envelope, newest first; each row's shape is unchanged. `/warehouse/distribution/warehouse/destination/kpi` is unchanged and still counts the whole location.

## 14. Supplier list (paged)

- Method: `GET`
- URL: `{{baseUrl}}/supplier/page`
- Permission: authenticated user needs `SUPPLIER_MASTER/SUPPLIER_MASTER/VIEW`.
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `abc pharma` | Supplier name, GSTIN or contact person |
  | `status` | `Active` | `Active` (anything not `INACTIVE`), `Inactive` or `Blocked`. `All` = no filter |
  | `state` | `Karnataka` | Exact state, as listed by request 15 |

- Postman URL examples:
  - `{{baseUrl}}/supplier/page?page=0&size=10`
  - `{{baseUrl}}/supplier/page?search=29ABCDE&status=Active`
  - `{{baseUrl}}/supplier/page?status=Inactive&state=Karnataka`
- Headers: common JWT plus `X-Pharmacy-Id` (the user must be assigned to it) or `X-Warehouse-Id`.
- Response: `PageResponse` envelope (`content`, `page`, `size`, `totalElements`, `totalPages`); each `content` row has the same shape as `/supplier/allSupplier`. Ordered by supplier ID.

`/supplier/allSupplier` still returns the full array for dropdowns and reports.

## 15. Supplier filter options

- Method: `GET`
- URL: `{{baseUrl}}/supplier/filter-options`
- Permission and headers: as request 14.
- Example `200 OK` response:

```json
{ "states": ["Karnataka", "Kerala"] }
```

## 16. Supplier payment list (paged)

- Method: `GET`
- URL: `{{baseUrl}}/supplier-payments/page`
- Permission: authenticated user needs `SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/VIEW`.
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `10` | Page size (maximum 100) |
  | `search` | `SP-2026` | Payment number, invoice number, GRN number or supplier name |
  | `fromDate` | `2026-12-01` | Paid on or after this day |
  | `toDate` | `2026-12-15` | Paid on or before this day |
  | `supplierId` | `7` | Supplier, as listed by request 17 |
  | `paymentMode` | `Cheque` | `Cash`, `UPI`, `Cheque`, `Bank Transfer` (any case). `All` = no filter |

- Postman URL examples:
  - `{{baseUrl}}/supplier-payments/page?page=0&size=10`
  - `{{baseUrl}}/supplier-payments/page?search=INV-1024`
  - `{{baseUrl}}/supplier-payments/page?supplierId=7&paymentMode=Cheque&fromDate=2026-12-01&toDate=2026-12-15`
- Headers: common JWT plus `X-Pharmacy-Id` (the user must be assigned to it) or `X-Warehouse-Id`.
- Example `200 OK` response:

```json
{
  "content": [
    {
      "supplierPaymentId": 31,
      "supplierId": 7,
      "purchaseId": 118,
      "supplierPaymentNo": "SP-2026-00031",
      "supplierPaymentDate": "2026-12-14",
      "paymentMode": "Cheque",
      "paymentAmount": 12500.0,
      "transactionNo": "CHQ-004512",
      "remarks": "",
      "createdBy": "42",
      "createdAt": "2026-12-14T11:20:05.123",
      "modifiedBy": null,
      "modifiedAt": null,
      "supplierName": "ABC Pharma",
      "invoiceNo": "INV-1024",
      "grnNo": "GRN-2026-00118",
      "invoiceDate": "2026-11-20T00:00:00",
      "paymentType": "CREDIT",
      "creditDays": 30,
      "invoiceAmount": 12500.00,
      "totalPaidBefore": 0.0
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

Newest payment first. The first 13 fields are the same as a `/allSupplierPayments` row; the rest come from the purchase, so the client doesn't need `/purchase/allPurchase`.

## 17. Supplier payment filter options

- Method: `GET`
- URL: `{{baseUrl}}/supplier-payments/filter-options`
- Permission and headers: as request 16.
- Example `200 OK` response (suppliers with at least one payment at this location, sorted by name):

```json
{ "suppliers": [ { "supplierId": 7, "supplierName": "ABC Pharma" } ] }
```

## 18. Transfer explorer list (distributions this warehouse requested or receives)

- Method: `GET`
- URL: `{{baseUrl}}/warehouse/distribution/warehouse/list`
- Permission: authenticated user needs `WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/VIEW`.
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `20` | Page size (maximum 100) |
  | `search` | `ALC-2026` | Allocation (transfer) number, or the source / destination store name |
  | `status` | `Pending Receipt` | Current status, the same values as request 12. `All` = no filter |
  | `fromDate` | `2026-12-01` | Allocated on or after this day |
  | `toDate` | `2026-12-15` | Allocated on or before this day (whole day included) |
  | `sourceId` | `{{warehouseId}}` | Exact source store ID, as listed by request 19 |
  | `destinationId` | `{{pharmacyId}}` | Exact destination store ID, as listed by request 19 |

- Postman URL examples:
  - `{{baseUrl}}/warehouse/distribution/warehouse/list?page=0&size=5`
  - `{{baseUrl}}/warehouse/distribution/warehouse/list?status=DISTRIBUTION_CREATED`
  - `{{baseUrl}}/warehouse/distribution/warehouse/list?sourceId={{warehouseId}}&destinationId={{pharmacyId}}`
  - `{{baseUrl}}/warehouse/distribution/warehouse/list?search=ALC-2026-0004&status=Completed&fromDate=2026-12-01&toDate=2026-12-15`
- Headers: common JWT plus `X-Warehouse-Id`. The list holds the distributions this warehouse requested (`direction: "OUTGOING"`) plus the ones shipped to it (`direction: "INCOMING"`).
- Response: the same page envelope and row shape as request 12.

This used to return a bare JSON array of every distribution. It is now a page envelope, newest first; each row's shape is unchanged. `/warehouse/distribution/warehouse/requested-by/kpi` is unchanged and still counts the whole warehouse.

## 19. Transfer explorer filter options

- Method: `GET`
- URL: `{{baseUrl}}/warehouse/distribution/warehouse/list/filter-options`
- Permission and headers: as request 18.
- Example `200 OK` response (every store at either end of request 18's list, sorted by name):

```json
{
  "sourceStores": [
    { "type": "WAREHOUSE", "id": "WH0001", "name": "Central Warehouse" }
  ],
  "destinationStores": [
    { "type": "PHARMACY", "id": "SUDOC0001", "name": "City Pharmacy" },
    { "type": "WAREHOUSE", "id": "WH0001", "name": "Central Warehouse" }
  ]
}
```

Send an option's `id` as `sourceId` / `destinationId` in request 18. `name` is `null` if the store no longer exists.

## 20. Purchase return list (paged)

- Method: `GET`
- URL: `{{baseUrl}}/purchase-return/page`
- Permission: authenticated user needs `PURCHASE_RETURN/PURCHASE_RETURN/VIEW`.
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `10` | Page size (maximum 100) |
  | `search` | `INV-1024` | Return number, invoice number or supplier name |
  | `supplierId` | `7` | Supplier of the return's purchase |
  | `state` | `Karnataka` | Supplier's state, exact (as listed by request 15). `All` = no filter |
  | `status` | `Confirmed` | `Draft`, `Confirmed` or `Cancelled` (any case). `Confirmed` also returns rows with no status. `All` = no filter |
  | `fromDate` | `2026-12-01` | Returned on or after this day |
  | `toDate` | `2026-12-15` | Returned on or before this day (whole day included) |

- Postman URL examples:
  - `{{baseUrl}}/purchase-return/page?page=0&size=10`
  - `{{baseUrl}}/purchase-return/page?search=PR-2026`
  - `{{baseUrl}}/purchase-return/page?supplierId=7&state=Karnataka&fromDate=2026-12-01&toDate=2026-12-15`
  - `{{baseUrl}}/purchase-return/page?status=Draft`
- Headers: common JWT plus `X-Pharmacy-Id` (the user must be assigned to it) or `X-Warehouse-Id`.
- Example `200 OK` response (line fields abbreviated):

```json
{
  "content": [
    {
      "purchaseReturnId": 24,
      "purchaseId": 118,
      "returnNo": "PR-2026-00024",
      "purchaseReturnDate": "2026-12-14T15:10:00",
      "grnNo": "GRN-2026-00118",
      "invoiceNo": "INV-1024",
      "invoiceDate": "2026-11-20T00:00:00",
      "supplierId": 7,
      "supplierName": "ABC Pharma",
      "pharmacyId": "{{pharmacyId}}",
      "warehouseId": null,
      "status": "CONFIRMED",
      "isDraftDeleted": false,
      "totalGrossAmount": 1200.00,
      "totalDiscountAmount": 0.00,
      "totalGstAmount": 144.00,
      "totalNetAmount": 1344.00,
      "itemCount": 1,
      "purchaseReturnDetails": [ { "...": "same line shape as /allPurchaseReturn" } ]
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

Rows have the same shape as `/purchase-return/allPurchaseReturn`, including the outstanding figures. Newest return first. Deleted drafts are left out. `/allPurchaseReturn` itself is unchanged and still returns the full array, because the add / edit / view return screens need every return.

## 21. Purchase list (paged): Goods Receipt list and purchase return picker

- Method: `GET`
- URL: `{{baseUrl}}/purchase/page`
- Permission: authenticated user needs `PURCHASE/PURCHASE/VIEW`.
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page |
  | `size` | `10` | Page size (maximum 100) |
  | `search` | `INV-1024` | Supplier name, invoice number, GRN number, payment type, invoice date (`dd-mm-yyyy`), or a product name / batch number on any line |
  | `supplierId` | `7` | Supplier of the purchase |
  | `paymentType` | `Credit` | `Cash` or `Credit`. Cash is every purchase that is not CREDIT |
  | `returnStatus` | `Partially Returned` | `Not Returned`, `Partially Returned` or `Fully Returned` |
  | `fromDate` | `2026-08-01` | Invoice date on or after (`yyyy-MM-dd`) |
  | `toDate` | `2026-08-31` | Invoice date on or before (`yyyy-MM-dd`) |

- Postman URL examples:
  - `{{baseUrl}}/purchase/page?page=0&size=10`
  - `{{baseUrl}}/purchase/page?search=GRN-2026`
  - `{{baseUrl}}/purchase/page?search=03-08-2026` (invoice date)
  - `{{baseUrl}}/purchase/page?search=paracetamol` (a product on one of the lines)
  - `{{baseUrl}}/purchase/page?page=0&size=5&supplierId=7&paymentType=Credit` (what the return picker sends)
  - `{{baseUrl}}/purchase/page?returnStatus=Partially%20Returned`
  - `{{baseUrl}}/purchase/page?returnStatus=FULLY_RETURNED&fromDate=2026-08-01&toDate=2026-08-31`
  - `{{baseUrl}}/purchase/page?paymentType=Bank` (expect an error: unknown payment type)
- Headers: common JWT plus `X-Pharmacy-Id` (the user must be assigned to it) or `X-Warehouse-Id`.
- Example `200 OK` response (line fields abbreviated):

```json
{
  "content": [
    {
      "purchaseId": 118,
      "pharmacyId": "{{pharmacyId}}",
      "supplierId": 7,
      "supplierName": "ABC Pharma",
      "grnNo": "GRN-2026-00118",
      "invoiceNo": "INV-1024",
      "invoiceDate": "2026-08-03T00:00:00",
      "invoiceAmount": 12500.00,
      "paymentType": "CREDIT",
      "creditDays": 30,
      "totalGrossAmount": 11160.71,
      "totalDiscount": 0.00,
      "totalGst": 1339.29,
      "totalNetAmount": 12500.00,
      "returnStatus": "NOT_RETURNED",
      "paidAmount": 0,
      "returnedAmount": 0,
      "outstandingAmount": 12500.00,
      "purchaseDetails": [ { "...": "same line shape as /allPurchase, with availableStock" } ],
      "returnedLines": [
        {
          "productId": "PROD-001",
          "batchId": "BATCH-01",
          "returnedQuantity": 4,
          "returnedFreeQuantity": 0
        }
      ]
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

Newest purchase first. Rows have the same shape as `/purchase/allPurchase`, plus `returnedLines`. That field lists what has already been returned per product and batch, and is `[]` when nothing has. Every return counts except a deleted draft, whatever its status, and only the current revision of each line.

The `returnStatus` filter uses that same count. It does not use the stored `returnStatus` field in the row, which counts confirmed returns only. So a purchase with only a draft return shows `"returnStatus": "NOT_RETURNED"` in the row, but is listed under `returnStatus=Partially Returned`. That is how the picker has always shown it.

`/allPurchase` itself is unchanged and still returns the full array for the dashboards, supplier payment and stock adjustment screens.

## 22. Organization product dropdown (paged)

- Method: `GET`
- URL: `{{baseUrl}}/product/stock-summary/organization`
- Permission: any authenticated user; there is no method-level `@PreAuthorize` (same as request 6).
- Query params (all optional):

  | Key | Example | Meaning |
  | --- | --- | --- |
  | `page` | `0` | First page; the dropdown asks for `1`, `2`, … as the user scrolls |
  | `size` | `10` | Page size (maximum 100); the dropdown sends `10` |
  | `search` | `para` | Product name, brand name or product ID |

- Postman URL examples:
  - `{{baseUrl}}/product/stock-summary/organization?page=0&size=10`
  - `{{baseUrl}}/product/stock-summary/organization?page=1&size=10` (the second set, as loaded on scroll)
  - `{{baseUrl}}/product/stock-summary/organization?page=0&size=10&search=para`
- Headers: common JWT plus `X-Pharmacy-Id`, or `X-Warehouse-Id` for a warehouse. The header picks where stock is read from; the products are always the whole organization's.
- Example `200 OK` response:

```json
{
  "message": "Product stock summaries retrieved successfully",
  "count": 134,
  "data": [
    {
      "productId": "PROD-001",
      "productName": "Paracetamol 500 mg",
      "brandName": "Example Brand",
      "productCategoryId": 3,
      "productCategoryName": "Tablet",
      "manufacturerName": null,
      "totalStock": 240,
      "activeBatches": 2,
      "nearExpiryBatches": 0,
      "expiredBatches": 0,
      "overallStatus": "ACTIVE",
      "nearestExpiryDate": "2027-06-30"
    }
  ],
  "page": 0,
  "size": 10,
  "totalPages": 14
}
```

Ordered by stock at the current location, highest first (products with none come last, at `0`), then by name. `count` is the total across all pages; `data` holds only this page. This used to return every product in one response.

## Suggested manual checks

For each list URL, send (1) the default page, (2) a later page such as `page=1&size=2`, (3) a matching search, and (4) a search with no matches. Confirm that page metadata and row count change as expected and results remain scoped to the selected pharmacy/location. For the exact bill lookup, try an existing bill number in the selected pharmacy, an unknown number, and a number belonging to another pharmacy; only the first should return a bill. For the dashboard summary, compare today's totals and the payment/customer-type breakdowns with the selected pharmacy's bills, confirm exactly 30 date points are returned, and verify dates with no bills have zero values. For the sales return list, check a date range that includes a return made late on `toDate` (it should be included), each `customerType` against the bill's type, and an invalid value such as `customerType=FOO` or `fromDate=11-12-2026` (expect `400`). For the product stock summary, check each `status` value against the rows' `overallStatus` and stock, confirm `count`/`totalPages` shrink with filters and that a later page of a filtered result has no repeats, confirm `categoryId` and `manufacturer` values from `/stock-summary/filter-options` return only matching products, and repeat one filtered request with `X-Warehouse-Id`. For the stock adjustment list, confirm the response is now an envelope, that newest adjustments come first, that `reason` with different casing returns nothing, and that a pharmacy the user isn't assigned to is refused. For the warehouse return list, check each `stockReturnType` (also with a hyphen instead of the en dash, and in lower case) and each `status`. Check that `All` returns the same as omitting the param, that `status=FOO` returns `400`, and that a return dated late on `toDate` is included. Search by a product name that appears on two lines of one return; the return should be listed once. Repeat with `X-Warehouse-Id` to see the returns sent to that warehouse. For the inter-store transfer list, check that each `status` value matches the row's `currentStatus` (a dispatched-then-received transfer should appear only under `Completed`), and that the counts for `Ready to Dispatch`, `Pending Receipt` and `Completed` equal the `/source/kpi` figures when no other filter is set. Check that `status=FOO` returns `400`, and that searching by part of a destination pharmacy's name finds its transfers. For the stock receipt list, confirm that `status=Pending%20Receipt` with no other filter returns `totalElements` equal to `pendingReceipts` from `/destination/kpi`. Also confirm that a transfer appears in the sender's request 12 and in the receiver's request 13, and in no other store's list. For the supplier list, compare `totalElements` (no filters) with the length of `/supplier/allSupplier`. Check that `status=Active` plus `status=Inactive` add up to the same total. Check that every state from `/supplier/filter-options` returns at least one supplier, and that `status=FOO` returns `400`. For the supplier payment list, compare `totalElements` with the length of `/supplier-payments/allSupplierPayments`. For a purchase with two payments, check that the newer row's `totalPaidBefore` equals the older one's `paymentAmount`. Check that `paymentMode=cheque` matches `Cheque` and that a payment dated on `toDate` is included. Every supplier from `/supplier-payments/filter-options` should return at least one payment. For the user list, compare `totalElements` (no filters) with the length of `/user/all`. Then check, with a non–Super Admin caller and again with a Super Admin caller, that Super Admins and their role are hidden or shown in both `/user/page` and `/user/filter-options`. Also confirm that a user at two pharmacies in the same city appears once under that `location`, that `status=Inactive` includes users with no status, and that paging with `sort=asc` has no repeats across pages. For the transfer explorer list, compare `totalElements` (no filters) with `totalTransfers` from `/requested-by/kpi`. They are equal only when nothing has been shipped to the warehouse, because the list also holds incoming rows. Check that every `sourceId` / `destinationId` from `/warehouse/list/filter-options` returns at least one row, and that `status=FOO` returns `400`. Check that consecutive pages (`page=0&size=5`, `page=1&size=5`) have no repeats. For the purchase return list, compare `totalElements` (no filters) with the number of rows in `/purchase-return/allPurchaseReturn` that have `isDraftDeleted: false`. Check that `Draft` plus `Confirmed` plus `Cancelled` add up to the same total, and that each `supplierId` and `state` only returns that supplier's or state's returns. Check that a return dated on `toDate` is included, that `status=FOO` returns `400`, and that a pharmacy the user isn't assigned to is refused. Pick one row and check that its `purchaseReturnDetails` and outstanding figures match the same return in `/allPurchaseReturn`. For the Goods Receipt list, compare `totalElements` (no search) with the length of `/purchase/allPurchase`. Check that the newest purchase is first and that `page=0` and `page=1` have no repeats. Search by an invoice date in `dd-mm-yyyy` form and by a product that appears on two lines of one purchase; that purchase should be listed once. Pick one row and check that its `availableStock` and outstanding figures match the same purchase in `/allPurchase`. For the return picker filters:
- Take a purchase with one return line of 4 units on a line bought as 10. Its `returnedLines` should show `returnedQuantity: 4`, and it should appear under `returnStatus=Partially Returned` but not under `Not Returned` or `Fully Returned`.
- Return the rest of every line, quantity and free quantity both. It should move to `Fully Returned`.
- Delete a draft return. Its quantities should drop out of `returnedLines`.
- The three `returnStatus` totals should add up to the unfiltered `totalElements`.
- `paymentType=Cash` plus `paymentType=Credit` should add up to the unfiltered total.
- A purchase invoiced on `toDate` itself should be included. For the organization product dropdown, request `page=0&size=10`, then `page=1&size=10`, and so on. Check that `totalStock` never increases from one row to the next across pages, that no product appears twice, and that the rows of every page together add up to `count`. Search by part of a brand name and by a product ID. Repeat one request with `X-Warehouse-Id` and check that the stock figures change while the product set stays the same. Also check `size=500` on a list endpoint to confirm the effective response size is capped at 100. For billing list and sales-return routes, verify that the user has the required permission; the dashboard summary has no method-level permission check. Without a valid JWT expect an authentication error.
