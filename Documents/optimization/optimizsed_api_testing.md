# Postman request guide: search and paginated endpoints

These examples cover the paginated list endpoints (including the sales-return and product stock-summary filters), the stock-summary filter options, and the pharmacy-scoped billing dashboard summary. They describe requests and representative response shapes for manual Postman checks; they are not test results from a live server.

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
  | `Accept` | `application/json` | All five requests |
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

## Suggested manual checks

For each list URL, send (1) the default page, (2) a later page such as `page=1&size=2`, (3) a matching search, and (4) a search with no matches. Confirm that page metadata and row count change as expected and results remain scoped to the selected pharmacy/location. For the exact bill lookup, try an existing bill number in the selected pharmacy, an unknown number, and a number belonging to another pharmacy; only the first should return a bill. For the dashboard summary, compare today's totals and the payment/customer-type breakdowns with the selected pharmacy's bills, confirm exactly 30 date points are returned, and verify dates with no bills have zero values. For the sales return list, check a date range that includes a return made late on `toDate` (it should be included), each `customerType` against the bill's type, and an invalid value such as `customerType=FOO` or `fromDate=11-12-2026` (expect `400`). For the product stock summary, check each `status` value against the rows' `overallStatus` and stock, confirm `count`/`totalPages` shrink with filters and that a later page of a filtered result has no repeats, confirm `categoryId` and `manufacturer` values from `/stock-summary/filter-options` return only matching products, and repeat one filtered request with `X-Warehouse-Id`. Also check `size=500` on a list endpoint to confirm the effective response size is capped at 100. For billing list and sales-return routes, verify that the user has the required permission; the dashboard summary has no method-level permission check. Without a valid JWT expect an authentication error.
